import { Router, Response } from 'express'
import { getPool } from '../database/db'
import { DeviceRepository } from '../repositories/DeviceRepository'
import { EventRepository } from '../repositories/EventRepository'
import { authenticate, AuthRequest } from '../middleware/auth'
import { authenticateDevice, DeviceRequest } from '../middleware/deviceAuth'
import { broadcastToDevice, broadcastToParent } from '../ws'
import { DeviceRow } from '../types'

const router = Router()

/** JSON shape expected by the Vue console (camelCase). */
function deviceToApi(row: DeviceRow) {
  return {
    id: row.id,
    userId: row.user_id,
    deviceName: row.device_name,
    deviceModel: row.device_model,
    androidVersion: row.android_version,
    deviceToken: row.device_token,
    isOnline: row.is_online === 1,
    lastSeenAt: row.last_seen_at,
    createdAt: row.created_at,
  }
}

// POST /api/devices/bind — Android device registers itself
router.post('/bind', async (req: AuthRequest, res: Response): Promise<void> => {
  const { userId, deviceName, deviceModel, androidVersion, deviceToken } = req.body as {
    userId?: number
    deviceName?: string
    deviceModel?: string
    androidVersion?: string
    deviceToken?: string
  }

  if (!userId || !deviceName || !deviceToken) {
    res.status(400).json({ code: 400, message: 'userId, deviceName and deviceToken are required' })
    return
  }

  const repo = new DeviceRepository(getPool())
  const existing = await repo.findByToken(deviceToken)

  if (existing) {
    await repo.setOnlineStatus(existing.id, true)
    res.json({ code: 200, message: 'Device already bound, status updated', data: { deviceId: existing.id } })
    return
  }

  const id = await repo.create(
    userId,
    deviceName,
    deviceModel ?? '',
    androidVersion ?? '',
    deviceToken,
  )

  res.status(201).json({ code: 201, message: 'Device bound successfully', data: { deviceId: id } })
})

// POST /api/devices/heartbeat — lightweight presence ping (Device auth, no JWT)
router.post('/heartbeat', authenticateDevice, (req: DeviceRequest, res: Response): void => {
  const device = req.device!
  broadcastToParent(device.user_id, {
    type: 'device_status_change',
    deviceId: device.id,
    isOnline: true,
  })
  res.json({ code: 200, message: 'ok' })
})

// All endpoints below require JWT auth
router.use(authenticate)

// GET /api/devices
router.get('/', async (req: AuthRequest, res: Response): Promise<void> => {
  const repo = new DeviceRepository(getPool())
  const devices = await repo.findByUserId(req.user!.userId)
  res.json({ code: 200, data: devices.map(deviceToApi) })
})

// GET /api/devices/:id
router.get('/:id', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)
  const repo = new DeviceRepository(getPool())
  const device = await repo.findById(id)

  if (!device || device.user_id !== req.user!.userId) {
    res.status(404).json({ code: 404, message: 'Device not found' })
    return
  }

  const eventRepo = new EventRepository(getPool())
  const todaySeconds = await eventRepo.todayTotalSeconds(id)

  res.json({
    code: 200,
    data: { ...deviceToApi(device), todayUsageSeconds: todaySeconds },
  })
})

// DELETE /api/devices/:id
router.delete('/:id', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)
  const repo = new DeviceRepository(getPool())
  const deleted = await repo.delete(id, req.user!.userId)

  if (!deleted) {
    res.status(404).json({ code: 404, message: 'Device not found or not yours' })
    return
  }
  res.json({ code: 200, message: 'Device unbound successfully' })
})

// POST /api/devices/:id/lock
router.post('/:id/lock', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)
  const repo = new DeviceRepository(getPool())

  if (!(await repo.belongsToUser(id, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const sent = broadcastToDevice(id, { type: 'command', action: 'lock' })
  res.json({ code: 200, message: sent ? 'Lock command sent' : 'Device offline — command queued', data: { delivered: sent } })
})

// POST /api/devices/:id/unlock
router.post('/:id/unlock', async (req: AuthRequest, res: Response): Promise<void> => {
  const id = Number(req.params.id)
  const repo = new DeviceRepository(getPool())

  if (!(await repo.belongsToUser(id, req.user!.userId))) {
    res.status(403).json({ code: 403, message: 'Access denied' })
    return
  }

  const sent = broadcastToDevice(id, { type: 'command', action: 'unlock' })
  res.json({ code: 200, message: sent ? 'Unlock command sent' : 'Device offline — command queued', data: { delivered: sent } })
})

export default router
