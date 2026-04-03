import { Server as HttpServer, IncomingMessage } from 'http'
import { WebSocketServer, WebSocket } from 'ws'
import jwt from 'jsonwebtoken'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { getPool } from '../database/db'
import { JwtPayload } from '../types'

// ─── Socket metadata ────────────────────────────────────────────────────────

interface ParentSocket extends WebSocket {
  kind: 'parent'
  userId: number
  subscribedDevices: Set<number>
  isAlive: boolean
}

interface DeviceSocket extends WebSocket {
  kind: 'device'
  deviceId: number
  userId: number   // owner
  isAlive: boolean
}

type AppSocket = ParentSocket | DeviceSocket

// ─── Registry ───────────────────────────────────────────────────────────────

/** userId → parent sockets (multiple tabs allowed) */
const parentSockets = new Map<number, Set<ParentSocket>>()

/** deviceId → single Android device socket */
const deviceSockets = new Map<number, DeviceSocket>()

// ─── Initialise ──────────────────────────────────────────────────────────────

export function initWebSocket(server: HttpServer): void {
  const wss = new WebSocketServer({ server, path: '/ws' })

  wss.on('connection', (ws: WebSocket, req: IncomingMessage) => {
    const params = parseParams(req.url)

    if (params.get('type') === 'device') {
      handleDeviceConnection(ws, params)
    } else {
      handleParentConnection(ws, params)
    }
  })

  // heartbeat — terminate stale connections every 30 s
  const heartbeat = setInterval(() => {
    wss.clients.forEach((raw) => {
      const ws = raw as AppSocket
      if (!ws.isAlive) { ws.terminate(); return }
      ws.isAlive = false
      ws.ping()
    })
  }, 30_000)

  wss.on('close', () => clearInterval(heartbeat))
  console.log('[WS] WebSocket server ready')
}

// ─── Parent connection ───────────────────────────────────────────────────────

function handleParentConnection(ws: WebSocket, params: URLSearchParams): void {
  const token = params.get('token')
  if (!token) { ws.close(4001, 'Missing token'); return }

  let payload: JwtPayload
  try {
    payload = jwt.verify(token, process.env.JWT_SECRET!) as JwtPayload
  } catch {
    ws.close(4001, 'Invalid token')
    return
  }

  const socket = ws as ParentSocket
  socket.kind = 'parent'
  socket.userId = payload.userId
  socket.subscribedDevices = new Set()
  socket.isAlive = true

  if (!parentSockets.has(payload.userId)) parentSockets.set(payload.userId, new Set())
  parentSockets.get(payload.userId)!.add(socket)

  console.log(`[WS] Parent ${payload.userId} connected`)
  send(socket, { type: 'connected', userId: payload.userId })

  socket.on('pong', () => { socket.isAlive = true })
  socket.on('message', (raw) => onParentMessage(socket, raw.toString()))
  socket.on('close', () => {
    parentSockets.get(socket.userId)?.delete(socket)
    console.log(`[WS] Parent ${socket.userId} disconnected`)
  })
}

function onParentMessage(ws: ParentSocket, raw: string): void {
  try {
    const msg = JSON.parse(raw) as { type: string; deviceId?: number }

    switch (msg.type) {
      case 'ping':
        send(ws, { type: 'pong' })
        break

      // Parent subscribes to a device feed
      case 'subscribe':
        if (msg.deviceId) {
          ws.subscribedDevices.add(msg.deviceId)
          send(ws, { type: 'subscribed', deviceId: msg.deviceId })
        }
        break

      // Parent unsubscribes
      case 'unsubscribe':
        if (msg.deviceId) ws.subscribedDevices.delete(msg.deviceId)
        break

      default:
        console.warn(`[WS] Unknown parent message: ${msg.type}`)
    }
  } catch {
    send(ws, { type: 'error', message: 'Invalid JSON' })
  }
}

// ─── Device connection ───────────────────────────────────────────────────────

function handleDeviceConnection(ws: WebSocket, params: URLSearchParams): void {
  const token = params.get('deviceToken')
  if (!token) { ws.close(4001, 'Missing deviceToken'); return }

  const repo = new DeviceRepository(getPool())
  repo.findByToken(token).then((device) => {
    if (!device) { ws.close(4001, 'Unknown device token'); return }

    const socket = ws as DeviceSocket
    socket.kind = 'device'
    socket.deviceId = device.id
    socket.userId = device.user_id
    socket.isAlive = true

    // replace stale connection if device reconnects
    deviceSockets.get(device.id)?.terminate()
    deviceSockets.set(device.id, socket)

    void repo.setOnlineStatus(device.id, true)

    console.log(`[WS] Device ${device.id} (${device.device_name}) connected`)
    send(socket, { type: 'connected', deviceId: device.id })

    // notify parent that device came online
    broadcastToParent(device.user_id, { type: 'device_status_change', deviceId: device.id, isOnline: true })

    socket.on('pong', () => { socket.isAlive = true })
    socket.on('message', (raw) => onDeviceMessage(socket, raw.toString()))
    socket.on('close', () => {
      deviceSockets.delete(socket.deviceId)
      void repo.setOnlineStatus(device.id, false)
      broadcastToParent(device.user_id, { type: 'device_status_change', deviceId: device.id, isOnline: false })
      console.log(`[WS] Device ${device.id} disconnected`)
    })
  }).catch((err: Error) => {
    console.error('[WS] Device auth error', err.message)
    ws.close(4500, 'Internal error')
  })
}

function onDeviceMessage(ws: DeviceSocket, raw: string): void {
  try {
    const msg = JSON.parse(raw) as { type: string; payload?: unknown }

    switch (msg.type) {
      case 'ping':
        send(ws, { type: 'pong' })
        break

      // Android forwards real-time events (screenshot taken, location change…)
      case 'new_screenshot':
      case 'location_update':
      case 'new_events':
        broadcastToParent(ws.userId, { ...msg, deviceId: ws.deviceId })
        break

      default:
        console.warn(`[WS] Unknown device message: ${msg.type}`)
    }
  } catch {
    send(ws, { type: 'error', message: 'Invalid JSON' })
  }
}

// ─── Public broadcast helpers ────────────────────────────────────────────────

export interface WsMessage {
  type: string
  deviceId?: number
  [key: string]: unknown
}

/**
 * Push a message to all parent sockets for a given user
 * that have subscribed to the target deviceId (or all if deviceId omitted).
 */
export function broadcastToParent(userId: number, data: WsMessage): void {
  const sockets = parentSockets.get(userId)
  if (!sockets?.size) return

  const payload = JSON.stringify(data)
  sockets.forEach((ws) => {
    if (ws.readyState !== WebSocket.OPEN) return
    if (data.deviceId === undefined || ws.subscribedDevices.has(data.deviceId) || ws.subscribedDevices.size === 0) {
      ws.send(payload)
    }
  })
}

/**
 * Push a command / message directly to an Android device socket.
 * Returns true if the device was reachable.
 */
export function broadcastToDevice(deviceId: number, data: object): boolean {
  const ws = deviceSockets.get(deviceId)
  if (!ws || ws.readyState !== WebSocket.OPEN) return false
  ws.send(JSON.stringify(data))
  return true
}

// ─── Helpers ─────────────────────────────────────────────────────────────────

function parseParams(url: string | undefined): URLSearchParams {
  try {
    return new URLSearchParams((url ?? '').split('?')[1] ?? '')
  } catch {
    return new URLSearchParams()
  }
}

function send(ws: WebSocket, data: object): void {
  if (ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(data))
}
