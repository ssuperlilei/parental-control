<template>
  <div class="page-container">
    <div class="page-header">
      <h2 class="page-title">位置追踪</h2>
      <p class="page-desc">查看最新定位与历史轨迹（设备需授予定位权限并保持监护服务运行）</p>
    </div>

    <el-empty
      v-if="!deviceStore.currentDevice"
      description="请先在顶部选择设备"
      class="empty-state"
    />

    <template v-else>
      <div class="toolbar">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始"
          end-placeholder="结束"
          value-format="YYYY-MM-DD"
          size="default"
          :clearable="false"
          class="range-picker"
        />
        <el-button :icon="Refresh" circle :loading="loading" @click="load" />
      </div>

      <section v-loading="loading" class="latest-card">
        <h3 class="panel-title">最新位置</h3>
        <template v-if="latest">
          <div class="coords">
            <span>{{ latest.latitude.toFixed(6) }}, {{ latest.longitude.toFixed(6) }}</span>
          </div>
          <p class="meta">
            精度约 {{ Math.round(latest.accuracy) }} m ·
            {{ formatTime(latest.recordedAt) }}
          </p>
          <p v-if="latest.address" class="address">{{ latest.address }}</p>
          <div class="actions">
            <el-link
              type="primary"
              :href="mapHref(latest.latitude, latest.longitude)"
              target="_blank"
              rel="noopener noreferrer"
            >
              在 OpenStreetMap 中打开
            </el-link>
            <el-link
              type="info"
              :href="googleMapHref(latest.latitude, latest.longitude)"
              target="_blank"
              rel="noopener noreferrer"
            >
              Google 地图
            </el-link>
          </div>
        </template>
        <el-empty v-else description="暂无位置数据" :image-size="80" />
      </section>

      <section class="panel">
        <h3 class="panel-title">历史记录</h3>
        <el-table
          v-loading="loading"
          :data="historyRows"
          stripe
          class="data-table"
          empty-text="所选范围内暂无记录"
        >
          <el-table-column prop="recordedAt" label="时间" width="180" />
          <el-table-column label="坐标" min-width="200">
            <template #default="{ row }">
              {{ row.latitude.toFixed(5) }}, {{ row.longitude.toFixed(5) }}
            </template>
          </el-table-column>
          <el-table-column label="精度 (m)" width="100" align="right">
            <template #default="{ row }">
              {{ Math.round(row.accuracy) }}
            </template>
          </el-table-column>
          <el-table-column prop="address" label="地址" min-width="160" show-overflow-tooltip />
          <el-table-column label="地图" width="100" align="center">
            <template #default="{ row }">
              <el-link
                type="primary"
                :href="mapHref(row.latitude, row.longitude)"
                target="_blank"
                rel="noopener noreferrer"
              >
                查看
              </el-link>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import dayjs from 'dayjs'
import { Refresh } from '@element-plus/icons-vue'
import { useDeviceStore } from '@/stores/device'
import { getLatestLocation, getLocationHistory } from '@/api/location'
import type { Location } from '@/types'

const deviceStore = useDeviceStore()
const loading = ref(false)
const latest = ref<Location | null>(null)
const historyRows = ref<Location[]>([])

const dateRange = ref<[string, string]>([
  dayjs().subtract(6, 'day').format('YYYY-MM-DD'),
  dayjs().format('YYYY-MM-DD'),
])

function formatTime(iso: string): string {
  return dayjs(iso).format('YYYY-MM-DD HH:mm:ss')
}

function mapHref(lat: number, lng: number): string {
  return `https://www.openstreetmap.org/?mlat=${lat}&mlon=${lng}#map=16/${lat}/${lng}`
}

function googleMapHref(lat: number, lng: number): string {
  return `https://www.google.com/maps?q=${lat},${lng}`
}

async function load(): Promise<void> {
  const device = deviceStore.currentDevice
  if (!device) return
  loading.value = true
  try {
    const [start, end] = dateRange.value
    const [locRes, histRes] = await Promise.all([
      getLatestLocation(device.id),
      getLocationHistory({
        deviceId: device.id,
        startDate: start,
        endDate: end,
        limit: 200,
      }),
    ])
    latest.value = locRes.data
    historyRows.value = histRes.data
  } finally {
    loading.value = false
  }
}

watch(
  () => [deviceStore.currentDevice?.id, dateRange.value[0], dateRange.value[1]] as const,
  () => {
    void load()
  },
  { immediate: true },
)
</script>

<style scoped>
.page-container {
  padding: 0;
  max-width: 1100px;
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
.range-picker {
  width: 280px;
}
.latest-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 12px;
  padding: 20px 24px;
  margin-bottom: 16px;
  min-height: 120px;
}
.panel-title {
  margin: 0 0 12px;
  font-size: 15px;
  font-weight: 600;
  color: #c8d0da;
}
.coords {
  font-size: 20px;
  font-weight: 700;
  color: #00d4aa;
  font-variant-numeric: tabular-nums;
}
.meta {
  margin: 8px 0 0;
  font-size: 13px;
  color: #7a8ba0;
}
.address {
  margin: 8px 0 0;
  font-size: 14px;
  color: #c8d0da;
}
.actions {
  display: flex;
  gap: 16px;
  margin-top: 14px;
}
.panel {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 12px;
  padding: 16px 20px;
}
.data-table {
  background: transparent;
}
</style>
