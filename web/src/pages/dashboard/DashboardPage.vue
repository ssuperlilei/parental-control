<template>
  <div class="dashboard">
    <!-- Row 1: Stat cards -->
    <div class="stat-grid">
      <StatCard
        title="设备状态"
        :loading="loading"
        :icon="Cellphone"
        icon-color="#00D4AA"
        icon-bg="rgba(0,212,170,0.1)"
      >
        <template #value>
          <span :class="['status-badge', deviceDetail?.isOnline ? 'online' : 'offline']">
            {{ deviceDetail?.isOnline ? '在线' : '离线' }}
          </span>
        </template>
        <template #sub>
          {{ deviceDetail?.lastSeenAt ? `最后活跃 ${formatRelative(deviceDetail.lastSeenAt)}` : '从未上线' }}
        </template>
      </StatCard>

      <StatCard
        title="今日屏幕时间"
        :loading="loading"
        :icon="Timer"
        icon-color="#60a5fa"
        icon-bg="rgba(96,165,250,0.1)"
      >
        <template #value>{{ formatDuration(totalScreenSeconds) }}</template>
        <template #sub>{{ deviceDetail ? `设备：${deviceDetail.deviceName}` : '—' }}</template>
      </StatCard>

      <StatCard
        title="应用使用数"
        :loading="loading"
        :icon="Grid"
        icon-color="#f59e0b"
        icon-bg="rgba(245,158,11,0.1)"
      >
        <template #value>{{ appCount }} <small>款</small></template>
        <template #sub>今日已使用的应用</template>
      </StatCard>

      <StatCard
        title="当前位置"
        :loading="loading"
        :icon="Location"
        icon-color="#a78bfa"
        icon-bg="rgba(167,139,250,0.1)"
      >
        <template #value>
          <span class="location-text">{{ locationCity }}</span>
        </template>
        <template #sub>
          {{ location ? formatRelative(location.recordedAt) + ' 更新' : '暂无位置数据' }}
        </template>
      </StatCard>
    </div>

    <!-- Row 2: Chart + Event stream -->
    <div class="row-two">
      <div class="col-left">
        <AppUsageChart :data="appStats" :loading="loading" />
      </div>
      <div class="col-right">
        <EventStreamList :events="realtimeEvents" :connected="connected" />
      </div>
    </div>

    <!-- Row 3: Screen time chart + Quick actions -->
    <div class="row-three">
      <div class="col-left">
        <ScreenTimeChart :data="hourlyUsage" :loading="loading" />
      </div>
      <div class="col-right">
        <QuickActions />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import dayjs from 'dayjs'
import relativeTime from 'dayjs/plugin/relativeTime'
import 'dayjs/locale/zh-cn'
import { Cellphone, Timer, Grid, Location } from '@element-plus/icons-vue'
import { useDashboard } from '@/composables/useDashboard'
import StatCard from '@/components/dashboard/StatCard.vue'
import AppUsageChart from '@/components/dashboard/AppUsageChart.vue'
import ScreenTimeChart from '@/components/dashboard/ScreenTimeChart.vue'
import EventStreamList from '@/components/dashboard/EventStreamList.vue'
import QuickActions from '@/components/dashboard/QuickActions.vue'

dayjs.extend(relativeTime)
dayjs.locale('zh-cn')

const {
  loading,
  connected,
  deviceDetail,
  appStats,
  location,
  hourlyUsage,
  realtimeEvents,
  totalScreenSeconds,
  appCount,
} = useDashboard()

const locationCity = computed(() => {
  if (!location.value) return '—'
  const addr = location.value.address ?? ''
  const parts = addr.split(/[省市区县]/u)
  return (parts.find((p) => p.length >= 2) ?? addr.slice(0, 6)) || '未知'
})

function formatDuration(seconds: number): string {
  if (seconds < 60) return `${seconds}s`
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  return h > 0 ? `${h}h ${m}m` : `${m}m`
}

function formatRelative(time: string): string {
  return dayjs(time).fromNow()
}
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 1400px;
}

/* ── Row 1: Stat cards ── */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

/* ── Row 2 & 3 ── */
.row-two,
.row-three {
  display: grid;
  gap: 16px;
}

.row-two {
  grid-template-columns: 7fr 5fr;
  min-height: 340px;
}

.row-three {
  grid-template-columns: 5fr 7fr;
  min-height: 280px;
}

.col-left,
.col-right {
  min-height: 0;
}

/* ── Inline styles ── */
.status-badge {
  display: inline-block;
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 14px;
  font-weight: 600;
}

.status-badge.online {
  background: rgba(0, 212, 170, 0.15);
  color: #00D4AA;
}

.status-badge.offline {
  background: rgba(74, 85, 104, 0.3);
  color: #7a8ba0;
}

.location-text {
  font-size: 22px;
  font-weight: 700;
  color: #e0e8f0;
}

@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .row-two, .row-three { grid-template-columns: 1fr; }
}

@media (max-width: 600px) {
  .stat-grid { grid-template-columns: 1fr; }
}
</style>
