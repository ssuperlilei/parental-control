<template>
  <div class="page-container">
    <div class="page-header">
      <h2 class="page-title">浏览记录</h2>
      <p class="page-desc">由设备端无障碍服务在支持的内核浏览器中采集的地址栏 URL</p>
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

      <section class="panel">
        <el-table
          v-loading="loading"
          :data="rows"
          stripe
          class="data-table"
          empty-text="所选范围内暂无浏览记录"
        >
          <el-table-column prop="visitedAt" label="时间" width="175" />
          <el-table-column label="网址" min-width="280">
            <template #default="{ row }">
              <el-link
                v-if="isHttpUrl(row.url)"
                type="primary"
                :href="row.url"
                target="_blank"
                rel="noopener noreferrer"
              >
                {{ truncate(row.url, 72) }}
              </el-link>
              <span v-else class="url-text">{{ truncate(row.url, 72) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="120" show-overflow-tooltip />
          <el-table-column prop="packageName" label="浏览器包名" min-width="180" show-overflow-tooltip />
        </el-table>
        <p v-if="rows.length > 0" class="footer-hint">共 {{ rows.length }} 条（当前页）</p>
      </section>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import dayjs from 'dayjs'
import { Refresh } from '@element-plus/icons-vue'
import { useDeviceStore } from '@/stores/device'
import { getBrowseHistory } from '@/api/browseHistory'
import type { BrowseHistoryEntry } from '@/types'

const deviceStore = useDeviceStore()
const loading = ref(false)
const rows = ref<BrowseHistoryEntry[]>([])

const dateRange = ref<[string, string]>([
  dayjs().subtract(6, 'day').format('YYYY-MM-DD'),
  dayjs().format('YYYY-MM-DD'),
])

function truncate(s: string, max: number): string {
  if (s.length <= max) return s
  return `${s.slice(0, max)}…`
}

function isHttpUrl(s: string): boolean {
  return /^https?:\/\//i.test(s)
}

async function load(): Promise<void> {
  const device = deviceStore.currentDevice
  if (!device) return
  loading.value = true
  try {
    const [start, end] = dateRange.value
    const res = await getBrowseHistory({
      deviceId: device.id,
      startDate: start,
      endDate: end,
      limit: 200,
    })
    rows.value = res.data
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
.panel {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 12px;
  padding: 16px 20px;
}
.data-table {
  background: transparent;
}
.url-text {
  color: #c8d0da;
  word-break: break-all;
}
.footer-hint {
  margin: 12px 0 0;
  font-size: 12px;
  color: #4a5568;
}
</style>
