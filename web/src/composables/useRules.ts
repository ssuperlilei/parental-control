import { ref, computed, watch, onMounted } from 'vue'
import dayjs from 'dayjs'
import { ElMessage } from 'element-plus'
import { useDeviceStore } from '@/stores/device'
import { getRules, createRule, deleteRule, toggleRule } from '@/api/rules'
import { getAppStats } from '@/api/events'
import type { BlockRule, AppUsageSummary } from '@/types'

// ── Encoding conventions ─────────────────────────────────────────────────
//  domain rule : { ruleType:'domain', target:'example.com', scheduleStart:null, scheduleEnd:null }
//  app block   : { ruleType:'app',    target:packageName,   scheduleStart:'22:00', scheduleEnd:'07:00' }
//  app limit   : { ruleType:'app',    target:packageName,   scheduleStart:'limit', scheduleEnd:'${minutes}' }
//  schedule    : { ruleType:'time',   target:'${d}:${h}',   scheduleStart:null, scheduleEnd:null }
//                 d = 0(Mon)..6(Sun), h = 0..23

export const DAYS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const COLS = 24

export function useRules() {
  const deviceStore = useDeviceStore()

  const allRules = ref<BlockRule[]>([])
  const knownApps = ref<AppUsageSummary[]>([])
  const loading = ref(false)
  const saving = ref(false)
  const scheduleIsDirty = ref(false)

  // ── Derived rule lists ────────────────────────────────────────────────

  const domainRules = computed(() =>
    allRules.value.filter((r) => r.ruleType === 'domain'),
  )

  const appRules = computed(() =>
    allRules.value.filter((r) => r.ruleType === 'app'),
  )

  // ── Week schedule matrix: 7 days × 24 hours ───────────────────────────

  const scheduleMatrix = ref<boolean[][]>(
    Array.from({ length: 7 }, () => Array(COLS).fill(false)),
  )

  function matrixFromRules(rules: BlockRule[]): boolean[][] {
    const mat = Array.from({ length: 7 }, () => Array<boolean>(COLS).fill(false))
    for (const r of rules) {
      if (r.ruleType !== 'time') continue
      const parts = r.target.split(':')
      const d = Number(parts[0])
      const h = Number(parts[1])
      if (d >= 0 && d < 7 && h >= 0 && h < 24) mat[d][h] = true
    }
    return mat
  }

  // ── Load ───────────────────────────────────────────────────────────────

  async function load(): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return

    loading.value = true
    try {
      const today = dayjs().format('YYYY-MM-DD')
      const [rulesRes, statsRes] = await Promise.allSettled([
        getRules(device.id),
        getAppStats(device.id, today),
      ])

      if (rulesRes.status === 'fulfilled') {
        allRules.value = rulesRes.value.data
        scheduleMatrix.value = matrixFromRules(rulesRes.value.data)
        scheduleIsDirty.value = false
      }
      if (statsRes.status === 'fulfilled') {
        knownApps.value = statsRes.value.data
      }
    } finally {
      loading.value = false
    }
  }

  // ── Domain CRUD ────────────────────────────────────────────────────────

  async function addDomain(domain: string): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return
    const res = await createRule({ deviceId: device.id, ruleType: 'domain', target: domain })
    allRules.value.push(res.data)
  }

  async function removeDomain(id: number): Promise<void> {
    await deleteRule(id)
    allRules.value = allRules.value.filter((r) => r.id !== id)
  }

  async function toggleDomain(id: number, isActive: boolean): Promise<void> {
    await toggleRule(id, isActive)
    const rule = allRules.value.find((r) => r.id === id)
    if (rule) rule.isActive = isActive
  }

  // ── App rules CRUD ────────────────────────────────────────────────────

  function getAppBlockRule(pkg: string): BlockRule | undefined {
    return appRules.value.find(
      (r) => r.target === pkg && r.scheduleStart !== 'limit',
    )
  }

  function getAppLimitRule(pkg: string): BlockRule | undefined {
    return appRules.value.find(
      (r) => r.target === pkg && r.scheduleStart === 'limit',
    )
  }

  async function setAppSleepBlock(
    pkg: string,
    startTime: string | null,
    endTime: string | null,
  ): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return

    const existing = getAppBlockRule(pkg)
    if (existing) {
      await deleteRule(existing.id)
      allRules.value = allRules.value.filter((r) => r.id !== existing.id)
    }
    if (startTime && endTime) {
      const res = await createRule({
        deviceId: device.id,
        ruleType: 'app',
        target: pkg,
        scheduleStart: startTime,
        scheduleEnd: endTime,
      })
      allRules.value.push(res.data)
    }
  }

  async function setAppDailyLimit(pkg: string, minutes: number): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return

    const existing = getAppLimitRule(pkg)
    if (existing) {
      await deleteRule(existing.id)
      allRules.value = allRules.value.filter((r) => r.id !== existing.id)
    }
    if (minutes > 0) {
      const res = await createRule({
        deviceId: device.id,
        ruleType: 'app',
        target: pkg,
        scheduleStart: 'limit',
        scheduleEnd: String(minutes),
      })
      allRules.value.push(res.data)
    }
  }

  // ── Week schedule save ─────────────────────────────────────────────────

  async function saveSchedule(): Promise<void> {
    const device = deviceStore.currentDevice
    if (!device) return

    saving.value = true
    try {
      const oldTimeRules = allRules.value.filter((r) => r.ruleType === 'time')
      await Promise.all(oldTimeRules.map((r) => deleteRule(r.id)))

      const newPayloads = scheduleMatrix.value.flatMap((dayArr, d) =>
        dayArr
          .map((blocked, h) => (blocked ? { d, h } : null))
          .filter(Boolean)
          .map((cell) =>
            createRule({
              deviceId: device.id,
              ruleType: 'time',
              target: `${cell!.d}:${cell!.h}`,
            }),
          ),
      )
      const created = await Promise.all(newPayloads)
      allRules.value = [
        ...allRules.value.filter((r) => r.ruleType !== 'time'),
        ...created.map((r) => r.data),
      ]
      scheduleIsDirty.value = false
      ElMessage.success('时间表已保存')
    } catch {
      ElMessage.error('保存失败，请重试')
    } finally {
      saving.value = false
    }
  }

  // ── Watchers ────────────────────────────────────────────────────────────

  watch(() => deviceStore.currentDevice?.id, () => { void load() })
  onMounted(() => { void load() })

  return {
    allRules,
    domainRules,
    appRules,
    knownApps,
    scheduleMatrix,
    scheduleIsDirty,
    loading,
    saving,
    load,
    addDomain,
    removeDomain,
    toggleDomain,
    getAppBlockRule,
    getAppLimitRule,
    setAppSleepBlock,
    setAppDailyLimit,
    saveSchedule,
  }
}
