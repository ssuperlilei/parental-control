<template>
  <div class="page-container">
    <div class="page-header">
      <h2 class="page-title">应用使用</h2>
      <p class="page-desc">按应用汇总使用时长，并查看当日会话明细</p>
    </div>

    <el-empty
      v-if="!deviceStore.currentDevice"
      description="请先在顶部选择设备"
      class="empty-state"
    />

    <template v-else>
      <div class="toolbar">
        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="选择日期"
          size="default"
          :clearable="false"
          class="date-picker"
        />
        <el-button :icon="Refresh" circle :loading="loading" @click="load" />
      </div>

      <div class="chart-section">
        <AppUsageChart :data="stats" :loading="loading" />
      </div>

      <section class="panel">
        <h3 class="panel-title">应用时长排行</h3>
        <el-table
          v-loading="loading"
          :data="sortedStats"
          stripe
          class="data-table"
          empty-text="当日暂无数据"
        >
          <el-table-column type="index" label="#" width="50" />
          <el-table-column prop="appName" label="应用" min-width="160">
            <template #default="{ row }">
              <span class="app-label">{{ row.appName || row.packageName }}</span>
              <span v-if="row.appName" class="pkg-muted">{{ row.packageName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="使用时长" width="140" align="right">
            <template #default="{ row }">
              {{ formatDuration(row.totalSeconds) }}
            </template>
          </el-table-column>
          <el-table-column label="占比" min-width="180">
            <template #default="{ row }">
              <el-progress
                :percentage="percentOf(row.totalSeconds)"
                :stroke-width="10"
                :show-text="false"
                color="#00D4AA"
              />
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section class="panel">
        <h3 class="panel-title">会话明细</h3>
        <p class="panel-hint">由设备端无障碍服务在切换应用时上报的前台时长片段</p>
        <el-table
          v-loading="loading"
          :data="events"
          stripe
          class="data-table"
          empty-text="暂无会话记录"
        >
          <el-table-column prop="occurredAt" label="时间" width="180" />
          <el-table-column label="应用" min-width="160">
            <template #default="{ row }">
              {{ row.appName || row.packageName }}
            </template>
          </el-table-column>
          <el-table-column prop="eventType" label="类型" width="110" />
          <el-table-column label="时长" width="100" align="right">
            <template #default="{ row }">
              {{ formatDuration(row.durationSeconds) }}
            </template>
          </el-table-column>
        </el-table>
      </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import dayjs from 'dayjs'
import { Refresh } from '@element-plus/icons-vue'
import { useDeviceStore } from '@/stores/device'
import { getAppStats, getEvents } from '@/api/events'
import AppUsageChart from '@/components/dashboard/AppUsageChart.vue'
import type { AppEvent, AppUsageSummary } from '@/types'

const deviceStore = useDeviceStore()
const loading = ref(false)
const selectedDate = ref(dayjs().format('YYYY-MM-DD'))
const stats = ref<AppUsageSummary[]>([])
const events = ref<AppEvent[]>([])

const sortedStats = computed(() =>
  [...stats.value].sort((a, b) => b.totalSeconds - a.totalSeconds),
)

const totalDaySeconds = computed(() =>
  sortedStats.value.reduce((s, r) => s + r.totalSeconds, 0),
)

function percentOf(seconds: number): number {
  const t = totalDaySeconds.value
  if (t <= 0) return 0
  return Math.min(100, Math.round((seconds / t) * 100))
}

function formatDuration(seconds: number): string {
  if (seconds < 60) return `${seconds}s`
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  return h > 0 ? `${h}h ${m}m` : `${m}m`
}

async function load(): Promise<void> {
  const device = deviceStore.currentDevice
  if (!device) return
  loading.value = true
  try {
    const date = selectedDate.value
    const [statsRes, evRes] = await Promise.all([
      getAppStats(device.id, date),
      getEvents({ deviceId: device.id, startDate: date, endDate: date, limit: 200 }),
    ])
    stats.value = statsRes.data
    events.value = evRes.data
  } finally {
    loading.value = false
  }
}

watch(
  () => [deviceStore.currentDevice?.id, selectedDate.value] as const,
  () => {
    void load()
  },
  { immediate: true },
)
</script>

<style scoped>
.page-container {
  padding: 0;
  max-width: 1200px;
}
.page-header {
  margin-bottom: 20px;
}
.page-title {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 700;
  color: #e0e8f0;
}
.page-desc {
  margin: 0;
  font-size: 14px;
  color: #7a8ba0;
}
.empty-state {
  padding: 48px 0;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.date-picker {
  width: 160px;
}
.chart-section {
  margin-bottom: 20px;
  min-height: 320px;
}
.panel {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 12px;
  padding: 16px 20px;
  margin-bottom: 16px;
}
.panel-title {
  margin: 0 0 8px;
  font-size: 15px;
  font-weight: 600;
  color: #c8d0da;
}
.panel-hint {
  margin: 0 0 12px;
  font-size: 12px;
  color: #4a5568;
}
.data-table {
  background: transparent;
}
.app-label {
  display: block;
  color: #e0e8f0;
}
.pkg-muted {
  display: block;
  font-size: 11px;
  color: #4a5568;
  margin-top: 2px;
}
</style>
