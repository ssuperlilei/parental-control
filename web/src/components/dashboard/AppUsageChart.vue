<template>
  <div class="chart-card">
    <div class="card-header">
      <span class="card-title">今日应用使用时长</span>
      <span class="card-subtitle">点击查看详情</span>
    </div>
    <div v-if="props.loading" class="chart-skeleton">
      <el-skeleton :rows="6" animated />
    </div>
    <div v-else-if="props.data.length === 0" class="chart-empty">
      <el-icon size="36" style="color: #2d3f54"><Histogram /></el-icon>
      <p>今日暂无应用使用数据</p>
    </div>
    <v-chart
      v-else
      class="chart"
      :option="chartOption"
      autoresize
      @click="handleClick"
    />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import type { ECElementEvent } from 'echarts'
import { Histogram } from '@element-plus/icons-vue'
import type { AppUsageSummary } from '@/types'

use([CanvasRenderer, BarChart, GridComponent, TooltipComponent])

const props = defineProps<{
  data: AppUsageSummary[]
  loading: boolean
}>()

const router = useRouter()

const TOP_N = 8

const displayData = computed(() =>
  [...props.data]
    .sort((a, b) => b.totalSeconds - a.totalSeconds)
    .slice(0, TOP_N),
)

const chartOption = computed(() => {
  const names = displayData.value.map((d) => d.appName || d.packageName)
  const values = displayData.value.map((d) => +(d.totalSeconds / 3600).toFixed(2))

  return {
    backgroundColor: 'transparent',
    grid: { left: 16, right: 24, top: 8, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      backgroundColor: '#1a2535',
      borderColor: '#2d3f54',
      textStyle: { color: '#c8d0da' },
      formatter: (params: Array<{ name: string; value: number }>) =>
        `${params[0].name}<br/><strong>${params[0].value} 小时</strong>`,
    },
    xAxis: {
      type: 'value',
      axisLabel: { color: '#7a8ba0', fontSize: 11, formatter: (v: number) => `${v}h` },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,0.05)' } },
      axisLine: { show: false },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'category',
      data: [...names].reverse(),
      axisLabel: {
        color: '#c8d0da',
        fontSize: 12,
        width: 100,
        overflow: 'truncate',
        ellipsis: '…',
      },
      axisLine: { lineStyle: { color: '#2d3f54' } },
      axisTick: { show: false },
    },
    series: [
      {
        type: 'bar',
        data: [...values].reverse(),
        barMaxWidth: 18,
        itemStyle: {
          borderRadius: [0, 6, 6, 0],
          color: {
            type: 'linear',
            x: 0, y: 0, x2: 1, y2: 0,
            colorStops: [
              { offset: 0, color: '#00D4AA' },
              { offset: 1, color: '#0099cc' },
            ],
          },
        },
        emphasis: {
          itemStyle: {
            color: {
              type: 'linear',
              x: 0, y: 0, x2: 1, y2: 0,
              colorStops: [
                { offset: 0, color: '#00e8bb' },
                { offset: 1, color: '#00aadd' },
              ],
            },
          },
        },
      },
    ],
  }
})

function handleClick(params: ECElementEvent): void {
  if (params.componentType === 'series') {
    router.push('/app-usage')
  }
}
</script>

<style scoped>
.chart-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 14px;
  padding: 20px;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.card-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-shrink: 0;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #c8d0da;
}

.card-subtitle {
  font-size: 12px;
  color: #4a5568;
  cursor: pointer;
}

.card-subtitle:hover {
  color: #00D4AA;
}

.chart {
  flex: 1;
  min-height: 280px;
  cursor: pointer;
}

.chart-skeleton {
  flex: 1;
  padding: 8px 0;
}

.chart-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: #4a5568;
  font-size: 14px;
}
</style>
