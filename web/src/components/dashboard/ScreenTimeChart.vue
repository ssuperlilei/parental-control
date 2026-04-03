<template>
  <div class="chart-card">
    <div class="card-header">
      <span class="card-title">今日屏幕时间分布</span>
      <span class="card-meta">单位：分钟</span>
    </div>
    <div v-if="props.loading" class="chart-skeleton">
      <el-skeleton :rows="4" animated />
    </div>
    <v-chart
      v-else
      class="chart"
      :option="chartOption"
      autoresize
    />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import type { HourlyUsage } from '@/types'

use([CanvasRenderer, LineChart, GridComponent, TooltipComponent])

const props = defineProps<{
  data: HourlyUsage[]
  loading: boolean
}>()

const hours = Array.from({ length: 24 }, (_, i) => `${String(i).padStart(2, '0')}:00`)

const chartOption = computed(() => {
  const values = props.data.map((d) => d.minutes)

  return {
    backgroundColor: 'transparent',
    grid: { left: 8, right: 16, top: 16, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#1a2535',
      borderColor: '#2d3f54',
      textStyle: { color: '#c8d0da' },
      formatter: (params: Array<{ name: string; value: number }>) =>
        `${params[0].name}<br/><strong>${params[0].value} 分钟</strong>`,
    },
    xAxis: {
      type: 'category',
      data: hours,
      boundaryGap: false,
      axisLabel: {
        color: '#7a8ba0',
        fontSize: 10,
        interval: 3,
        formatter: (v: string) => v.slice(0, 2),
      },
      axisLine: { lineStyle: { color: '#2d3f54' } },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: '#7a8ba0', fontSize: 10 },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,0.04)' } },
      axisLine: { show: false },
      axisTick: { show: false },
    },
    series: [
      {
        type: 'line',
        data: values,
        smooth: true,
        symbol: 'none',
        lineStyle: { color: '#00D4AA', width: 2 },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(0, 212, 170, 0.25)' },
              { offset: 1, color: 'rgba(0, 212, 170, 0.01)' },
            ],
          },
        },
      },
    ],
  }
})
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

.card-meta {
  font-size: 12px;
  color: #4a5568;
}

.chart {
  flex: 1;
  min-height: 200px;
}

.chart-skeleton {
  flex: 1;
  padding: 8px 0;
}
</style>
