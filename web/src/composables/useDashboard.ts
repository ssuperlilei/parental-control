import { ref, computed, watch, onUnmounted } from 'vue'
import dayjs from 'dayjs'
import { useDeviceStore } from '@/stores/device'
import { useWebSocket } from './useWebSocket'
import { getDeviceDetail } from '@/api/devices'
import { getAppStats, getEvents } from '@/api/events'
import { getLatestLocation } from '@/api/location'
import type {
  DeviceDetail,
  AppUsageSummary,
  Location,
  HourlyUsage,
  RealtimeEvent,
  WsMessage,
  AppEvent,
} from '@/types'

const REFRESH_INTERVAL = 30_000

export function useDashboard() {
  const deviceStore = useDeviceStore()

  const loading = ref(true)
  const deviceDetail = ref<DeviceDetail | null>(null)
  const appStats = ref<AppUsageSummary[]>([])
  const location = ref<Location | null>(null)
  const hourlyUsage = ref<HourlyUsage[]>(buildEmptyHourly())
  const realtimeEvents = ref<RealtimeEvent[]>([])

  const totalScreenSeconds = computed(() =>
    appStats.value.reduce((sum, s) => sum + s.totalSeconds, 0),
  )

  const appCount = computed(() => appStats.value.length)

  // ── WebSocket ────────────────────────────────────────────────────────────

  function handleWsMessage(msg: WsMessage): void {
    if (msg.type === 'device_status_change' && msg.deviceId != null) {
      deviceStore.patchOnlineStatus(msg.deviceId, !!msg.isOnline)
      if (msg.deviceId === deviceStore.currentDevice?.id && deviceDetail.value) {
        deviceDetail.value = { ...deviceDetail.value, isOnline: !!msg.isOnline }
      }
    }

    const event = wsMessageToEvent(msg)
    if (event) {
      realtimeEvents.value.unshift(event)
      if (realtimeEvents.value.length > 20) {
        realtimeEvents.value = realtimeEvents.value.slice(0, 20)
      }
      if (msg.type === 'new_events') {
        void refreshAppStats()
      }
      if (msg.type === 'location_update') {
        const raw = msg.location as Location | undefined
        if (raw) location.value = raw
      }
    }
  }

  const { connected, connect, subscribe, disconnect } = useWebSocket(handleWsMessage)

  // ── Data loading ─────────────────────────────────────────────────────────

  async function refreshAppStats(): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return
    const today = dayjs().format('YYYY-MM-DD')
    try {
      const [detailRes, statsRes, eventsRes] = await Promise.all([
        getDeviceDetail(device.id),
        getAppStats(device.id, today),
        getEvents({ deviceId: device.id, startDate: today, endDate: today, limit: 200 }),
      ])
      deviceDetail.value = detailRes.data
      appStats.value = statsRes.data
      hourlyUsage.value = aggregateHourly(eventsRes.data)
    } catch {
      // retain stale data
    }
  }

  async function loadAll(): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) { loading.value = false; return }

    loading.value = true
    try {
      const today = dayjs().format('YYYY-MM-DD')
      const [detailRes, statsRes, locRes, eventsRes] = await Promise.allSettled([
        getDeviceDetail(device.id),
        getAppStats(device.id, today),
        getLatestLocation(device.id),
        getEvents({ deviceId: device.id, startDate: today, endDate: today, limit: 200 }),
      ])

      if (detailRes.status === 'fulfilled') deviceDetail.value = detailRes.value.data
      if (statsRes.status === 'fulfilled') appStats.value = statsRes.value.data
      if (locRes.status === 'fulfilled') location.value = locRes.value.data
      if (eventsRes.status === 'fulfilled') hourlyUsage.value = aggregateHourly(eventsRes.value.data)
    } finally {
      loading.value = false
    }
  }

  // ── Auto-refresh ─────────────────────────────────────────────────────────

  let refreshTimer: ReturnType<typeof setInterval> | null = null

  function startRefresh(): void {
    stopRefresh()
    refreshTimer = setInterval(() => { void refreshAppStats() }, REFRESH_INTERVAL)
  }

  function stopRefresh(): void {
    if (refreshTimer) { clearInterval(refreshTimer); refreshTimer = null }
  }

  // ── Lifecycle ────────────────────────────────────────────────────────────

  watch(
    () => deviceStore.currentDevice,
    async (device) => {
      if (!device) return
      realtimeEvents.value = []
      await loadAll()
      subscribe(device.id)
      startRefresh()
    },
    { immediate: true },
  )

  connect()

  onUnmounted(() => {
    stopRefresh()
    disconnect()
  })

  return {
    loading,
    connected,
    deviceDetail,
    appStats,
    location,
    hourlyUsage,
    realtimeEvents,
    totalScreenSeconds,
    appCount,
    refresh: loadAll,
  }
}

// ── Helpers ───────────────────────────────────────────────────────────────

function buildEmptyHourly(): HourlyUsage[] {
  return Array.from({ length: 24 }, (_, hour) => ({ hour, minutes: 0 }))
}

function aggregateHourly(events: AppEvent[]): HourlyUsage[] {
  const map = buildEmptyHourly()
  for (const ev of events) {
    const hour = dayjs(ev.occurredAt).hour()
    if (hour >= 0 && hour < 24) {
      map[hour].minutes += Math.round(ev.durationSeconds / 60)
    }
  }
  return map
}

function wsMessageToEvent(msg: WsMessage): RealtimeEvent | null {
  const deviceId = msg.deviceId as number | undefined
  if (!deviceId) return null

  const time = dayjs().format('HH:mm:ss')
  const id = `${Date.now()}-${Math.random().toString(36).slice(2)}`

  switch (msg.type) {
    case 'new_events':
      return { id, wsType: msg.type, deviceId, summary: `上报 ${msg.count as number} 条应用使用记录`, time, icon: '📊' }
    case 'new_browse_history':
      return {
        id,
        wsType: msg.type,
        deviceId,
        summary: `上报 ${msg.count as number} 条浏览记录`,
        time,
        icon: '🌐',
      }
    case 'new_screenshot':
      return { id, wsType: msg.type, deviceId, summary: '设备截取了一张屏幕截图', time, icon: '📷' }
    case 'location_update': {
      const loc = msg.location as { address?: string } | undefined
      const addr = loc?.address ? `位置更新：${loc.address}` : '位置已更新'
      return { id, wsType: msg.type, deviceId, summary: addr, time, icon: '📍' }
    }
    case 'device_status_change':
      return {
        id,
        wsType: msg.type,
        deviceId,
        summary: msg.isOnline ? '设备已上线' : '设备已离线',
        time,
        icon: msg.isOnline ? '🟢' : '🔴',
      }
    default:
      return null
  }
}
