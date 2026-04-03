import { ref, onUnmounted } from 'vue'
import type { WsMessage } from '@/types'
import { useAuthStore } from '@/stores/auth'

type MessageHandler = (msg: WsMessage) => void

const RECONNECT_DELAYS = [1000, 2000, 4000, 8000, 16000, 30000]
const MAX_EVENTS_BUFFER = 20

export function useWebSocket(onMessage?: MessageHandler) {
  const authStore = useAuthStore()

  const connected = ref(false)
  const subscribedDeviceId = ref<number | null>(null)

  let ws: WebSocket | null = null
  let reconnectAttempt = 0
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let intentionallyClosed = false

  function buildUrl(): string {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws'
    const token = authStore.token ?? ''
    return `${proto}://${location.host}/ws?token=${encodeURIComponent(token)}`
  }

  function connect(): void {
    if (!authStore.token) return
    intentionallyClosed = false

    ws = new WebSocket(buildUrl())

    ws.onopen = () => {
      connected.value = true
      reconnectAttempt = 0
      if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null }

      if (subscribedDeviceId.value !== null) {
        sendRaw({ type: 'subscribe', deviceId: subscribedDeviceId.value })
      }
    }

    ws.onmessage = (ev: MessageEvent<string>) => {
      try {
        const msg = JSON.parse(ev.data) as WsMessage
        onMessage?.(msg)
      } catch {
        // ignore malformed messages
      }
    }

    ws.onerror = () => {
      // handled in onclose
    }

    ws.onclose = () => {
      connected.value = false
      ws = null
      if (!intentionallyClosed) scheduleReconnect()
    }
  }

  function scheduleReconnect(): void {
    const delay = RECONNECT_DELAYS[Math.min(reconnectAttempt, RECONNECT_DELAYS.length - 1)]
    reconnectAttempt++
    reconnectTimer = setTimeout(connect, delay)
  }

  function sendRaw(data: object): void {
    if (ws?.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(data))
    }
  }

  function subscribe(deviceId: number): void {
    subscribedDeviceId.value = deviceId
    sendRaw({ type: 'subscribe', deviceId })
  }

  function unsubscribe(deviceId: number): void {
    subscribedDeviceId.value = null
    sendRaw({ type: 'unsubscribe', deviceId })
  }

  function disconnect(): void {
    intentionallyClosed = true
    if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null }
    ws?.close()
    ws = null
    connected.value = false
  }

  onUnmounted(disconnect)

  return {
    connected,
    connect,
    disconnect,
    subscribe,
    unsubscribe,
    MAX_EVENTS_BUFFER,
  }
}
