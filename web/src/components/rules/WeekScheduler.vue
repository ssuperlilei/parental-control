<template>
  <div class="scheduler">
    <div class="scheduler-header">
      <div class="legend">
        <span class="legend-item blocked">
          <span class="legend-dot" />禁用
        </span>
        <span class="legend-item allowed">
          <span class="legend-dot" />允许
        </span>
      </div>
      <div class="header-actions">
        <el-button size="small" plain @click="clearAll">清空</el-button>
        <el-button size="small" plain @click="selectNightSlots">快速选择（22:00-7:00）</el-button>
      </div>
    </div>

    <!-- Grid -->
    <div class="grid-container" @mouseleave="dragState.dragging = false" @mouseup="dragState.dragging = false">
      <!-- Hour labels row -->
      <div class="grid-row label-row">
        <div class="day-label" />
        <div
          v-for="h in HOURS"
          :key="h"
          class="hour-label"
        >
          {{ h % 3 === 0 ? String(h).padStart(2, '0') : '' }}
        </div>
      </div>

      <!-- Day rows -->
      <div
        v-for="(dayArr, d) in props.matrix"
        :key="d"
        class="grid-row"
      >
        <div class="day-label">{{ DAYS[d] }}</div>
        <div
          v-for="h in HOURS"
          :key="h"
          :class="['cell', dayArr[h] ? 'blocked' : 'allowed', { 'current-hour': isCurrentHour(d, h) }]"
          @mousedown.prevent="onCellMousedown(d, h)"
          @mouseenter="onCellMouseenter(d, h)"
        />
      </div>
    </div>

    <!-- Stats bar -->
    <div class="stats-bar">
      <span class="stats-text">
        已选 <strong>{{ blockedCount }}</strong> 格
        （约 <strong>{{ Math.round(blockedCount * 24 / 168) }}</strong> 小时/天）
      </span>
      <span v-if="props.isDirty" class="dirty-badge">● 有未保存的修改</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, onUnmounted } from 'vue'
import dayjs from 'dayjs'
import { DAYS } from '@/composables/useRules'

const HOURS = Array.from({ length: 24 }, (_, i) => i)
const TODAY_DAY = (dayjs().day() + 6) % 7   // Mon=0 … Sun=6
const TODAY_HOUR = dayjs().hour()

const props = defineProps<{
  matrix: boolean[][]
  isDirty: boolean
}>()

const emit = defineEmits<{
  change: [matrix: boolean[][]]
}>()

const dragState = reactive({ dragging: false, value: false })

const blockedCount = computed(() =>
  props.matrix.reduce((sum, row) => sum + row.filter(Boolean).length, 0),
)

function isCurrentHour(d: number, h: number): boolean {
  return d === TODAY_DAY && h === TODAY_HOUR
}

function cloneMatrix(): boolean[][] {
  return props.matrix.map((row) => [...row])
}

function onCellMousedown(d: number, h: number): void {
  dragState.dragging = true
  dragState.value = !props.matrix[d][h]
  const mat = cloneMatrix()
  mat[d][h] = dragState.value
  emit('change', mat)
}

function onCellMouseenter(d: number, h: number): void {
  if (!dragState.dragging) return
  const mat = cloneMatrix()
  mat[d][h] = dragState.value
  emit('change', mat)
}

function clearAll(): void {
  emit('change', Array.from({ length: 7 }, () => Array<boolean>(24).fill(false)))
}

function selectNightSlots(): void {
  const mat = cloneMatrix()
  for (let d = 0; d < 7; d++) {
    for (let h = 0; h < 7; h++) mat[d][h] = true   // 00-06
    for (let h = 22; h < 24; h++) mat[d][h] = true  // 22-23
  }
  emit('change', mat)
}

function onWindowMouseup(): void {
  dragState.dragging = false
}

window.addEventListener('mouseup', onWindowMouseup)
onUnmounted(() => window.removeEventListener('mouseup', onWindowMouseup))
</script>

<style scoped>
.scheduler { display: flex; flex-direction: column; gap: 12px; }

.scheduler-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
}

.legend { display: flex; align-items: center; gap: 16px; }

.legend-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #7a8ba0;
}

.legend-dot {
  width: 14px;
  height: 14px;
  border-radius: 3px;
  display: inline-block;
}

.legend-item.blocked .legend-dot { background: rgba(248, 113, 113, 0.7); }
.legend-item.allowed .legend-dot { background: rgba(0, 212, 170, 0.18); border: 1px solid rgba(0,212,170,0.2); }

.header-actions { display: flex; gap: 8px; }

/* ── Grid ── */
.grid-container {
  overflow-x: auto;
  user-select: none;
  border-radius: 10px;
  background: rgba(255,255,255,0.02);
  padding: 10px 12px;
  border: 1px solid rgba(255,255,255,0.05);
}

.grid-row {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-bottom: 2px;
}
.grid-row:last-child { margin-bottom: 0; }

.day-label {
  width: 40px;
  font-size: 11px;
  color: #7a8ba0;
  text-align: right;
  padding-right: 8px;
  flex-shrink: 0;
  font-weight: 500;
}

.hour-label {
  width: 28px;
  font-size: 10px;
  color: #4a5568;
  text-align: center;
  height: 16px;
  flex-shrink: 0;
  line-height: 16px;
}

.cell {
  width: 28px;
  height: 26px;
  border-radius: 3px;
  cursor: pointer;
  flex-shrink: 0;
  transition: background 0.1s, transform 0.1s;
  border: 1px solid transparent;
}

.cell.allowed {
  background: rgba(0, 212, 170, 0.08);
  border-color: rgba(0, 212, 170, 0.1);
}

.cell.blocked {
  background: rgba(248, 113, 113, 0.55);
  border-color: rgba(248, 113, 113, 0.3);
}

.cell.current-hour {
  outline: 2px solid #00D4AA;
  outline-offset: -1px;
}

.cell:hover {
  transform: scale(1.15);
  z-index: 1;
  position: relative;
}

/* ── Stats ── */
.stats-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: #7a8ba0;
  padding: 0 2px;
}

.stats-text strong { color: #c8d0da; }

.dirty-badge {
  color: #f59e0b;
  font-size: 12px;
  font-weight: 500;
  animation: blink 2s ease infinite;
}

@keyframes blink {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}
</style>
