import { ref, computed, watch, onMounted } from 'vue'
import dayjs from 'dayjs'
import { useDeviceStore } from '@/stores/device'
import { getScreenshots } from '@/api/screenshots'
import type { Screenshot } from '@/types'

export type TimePeriod = 'all' | 'morning' | 'afternoon' | 'evening'
export type ViewMode = 'grid' | 'timeline'

export interface HourGroup {
  hour: number
  label: string
  items: Screenshot[]
}

const COLS = 3
const BATCH_LIMIT = 100

const PERIOD_RANGES: Record<TimePeriod, [number, number] | null> = {
  all: null,
  morning: [6, 12],
  afternoon: [12, 18],
  evening: [18, 24],
}

export function useScreenshots() {
  const deviceStore = useDeviceStore()

  const screenshots = ref<Screenshot[]>([])
  const loading = ref(false)
  const loadingMore = ref(false)
  const total = ref(0)

  const today = dayjs().format('YYYY-MM-DD')
  const dateRange = ref<[string, string]>([today, today])
  const timePeriod = ref<TimePeriod>('all')
  const viewMode = ref<ViewMode>('grid')

  // ── Filtered ─────────────────────────────────────────────────────────────

  const filtered = computed<Screenshot[]>(() => {
    const range = PERIOD_RANGES[timePeriod.value]
    if (!range) return screenshots.value
    const [start, end] = range
    return screenshots.value.filter((s) => {
      const h = dayjs(s.takenAt).hour()
      return h >= start && h < end
    })
  })

  // ── Grid rows ─────────────────────────────────────────────────────────────
  // Each row: up to COLS screenshots

  const gridRows = computed<Screenshot[][]>(() => {
    const rows: Screenshot[][] = []
    for (let i = 0; i < filtered.value.length; i += COLS) {
      rows.push(filtered.value.slice(i, i + COLS))
    }
    return rows
  })

  // ── Hour groups ───────────────────────────────────────────────────────────

  const hourGroups = computed<HourGroup[]>(() => {
    const map = new Map<number, Screenshot[]>()
    for (const s of filtered.value) {
      const h = dayjs(s.takenAt).hour()
      if (!map.has(h)) map.set(h, [])
      map.get(h)!.push(s)
    }
    return Array.from(map.entries())
      .sort(([a], [b]) => a - b)
      .map(([hour, items]) => ({
        hour,
        label: `${String(hour).padStart(2, '0')}:00 — ${String(hour + 1).padStart(2, '0')}:00`,
        items,
      }))
  })

  const hasMore = computed(() => screenshots.value.length < total.value)

  // ── Load ──────────────────────────────────────────────────────────────────

  async function load(reset = false): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) { loading.value = false; return }

    if (reset) {
      screenshots.value = []
      loading.value = true
    } else {
      loadingMore.value = true
    }

    try {
      const res = await getScreenshots({
        deviceId: device.id,
        startDate: dateRange.value[0],
        endDate: dateRange.value[1],
        limit: BATCH_LIMIT,
        offset: reset ? 0 : screenshots.value.length,
      })
      if (reset) {
        screenshots.value = res.data
      } else {
        screenshots.value.push(...res.data)
      }
      total.value = res.meta.total
    } catch {
      // retain stale data
    } finally {
      loading.value = false
      loadingMore.value = false
    }
  }

  // ── Watchers ──────────────────────────────────────────────────────────────

  watch(
    [dateRange, () => deviceStore.currentDevice?.id],
    () => { void load(true) },
    { deep: true },
  )

  onMounted(() => { void load(true) })

  return {
    screenshots,
    filtered,
    gridRows,
    hourGroups,
    loading,
    loadingMore,
    total,
    hasMore,
    dateRange,
    timePeriod,
    viewMode,
    COLS,
    load,
    loadMore: () => load(false),
  }
}
