<template>
  <div class="grid-wrap">
    <!-- Virtual scroll container -->
    <div v-bind="containerProps" class="virtual-container">
      <div v-bind="wrapperProps">
        <div
          v-for="{ data: row, index: rowIdx } in list"
          :key="rowIdx"
          class="shot-row"
        >
          <div
            v-for="shot in row"
            :key="shot.id"
            class="shot-card"
            @click="handleOpen(shot)"
          >
            <div class="shot-thumb">
              <img
                :src="shot.fileUrl"
                :alt="`截图 ${shot.id}`"
                loading="lazy"
                class="shot-img"
              />
              <div class="shot-overlay">
                <el-icon size="24"><ZoomIn /></el-icon>
              </div>
              <el-tag size="small" class="shot-trigger">{{ triggerLabel(shot.trigger) }}</el-tag>
            </div>
            <div class="shot-footer">
              <span class="shot-time">{{ formatTime(shot.takenAt) }}</span>
            </div>
          </div>

          <!-- Empty placeholders to keep grid aligned -->
          <div
            v-for="n in COLS - row.length"
            :key="`ph-${n}`"
            class="shot-card shot-placeholder"
          />
        </div>
      </div>
    </div>

    <!-- Empty state -->
    <div v-if="!props.loading && props.rows.length === 0" class="grid-empty">
      <el-icon size="40" style="color: #2d3f54; margin-bottom: 14px"><Camera /></el-icon>
      <p>该时间段暂无截图</p>
    </div>

    <!-- Load more -->
    <div v-if="props.hasMore && !props.loading" class="load-more">
      <el-button :loading="props.loadingMore" @click="emit('loadMore')">
        加载更多（已加载 {{ props.total - props.remaining }} / {{ props.total }}）
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useVirtualList } from '@vueuse/core'
import { computed } from 'vue'
import dayjs from 'dayjs'
import { ZoomIn, Camera } from '@element-plus/icons-vue'
import type { Screenshot } from '@/types'

const COLS = 3
const ROW_H = 224  // image(160px) + footer(40px) + gap(24px)

const props = defineProps<{
  rows: Screenshot[][]
  loading: boolean
  loadingMore: boolean
  hasMore: boolean
  total: number
}>()

const emit = defineEmits<{
  open: [shot: Screenshot]
  loadMore: []
}>()

const remaining = computed(() => props.rows.flat().length)

const { list, containerProps, wrapperProps } = useVirtualList(
  computed(() => props.rows),
  { itemHeight: ROW_H, overscan: 3 },
)

function handleOpen(shot: Screenshot): void {
  emit('open', shot)
}

function formatTime(t: string): string {
  return dayjs(t).format('HH:mm:ss')
}

function triggerLabel(t: Screenshot['trigger']): string {
  const map: Record<Screenshot['trigger'], string> = {
    scheduled: '定时',
    manual: '手动',
    keyword: '关键词',
  }
  return map[t]
}
</script>

<style scoped>
.grid-wrap {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.virtual-container {
  flex: 1;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.1) transparent;
}

.shot-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  padding: 0 2px 8px;
}

.shot-card {
  border-radius: 10px;
  overflow: hidden;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  cursor: pointer;
  transition: border-color 0.2s, transform 0.2s;
}

.shot-card:hover {
  border-color: rgba(0, 212, 170, 0.3);
  transform: translateY(-2px);
}

.shot-placeholder {
  cursor: default;
  background: transparent;
  border-color: transparent;
}

.shot-placeholder:hover {
  transform: none;
  border-color: transparent;
}

.shot-thumb {
  position: relative;
  height: 160px;
  overflow: hidden;
  background: #0a1020;
}

.shot-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
}

.shot-card:hover .shot-img {
  transform: scale(1.04);
}

.shot-overlay {
  position: absolute;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  opacity: 0;
  transition: opacity 0.2s;
}

.shot-card:hover .shot-overlay {
  opacity: 1;
}

.shot-trigger {
  position: absolute;
  top: 8px;
  right: 8px;
  background: rgba(0, 0, 0, 0.6) !important;
  border-color: transparent !important;
  color: #c8d0da !important;
  font-size: 11px;
}

.shot-footer {
  padding: 8px 10px;
  height: 40px;
  display: flex;
  align-items: center;
}

.shot-time {
  font-size: 12px;
  color: #7a8ba0;
  font-variant-numeric: tabular-nums;
}

.grid-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #4a5568;
  font-size: 14px;
}

.load-more {
  padding: 16px 0;
  text-align: center;
  flex-shrink: 0;
}
</style>
