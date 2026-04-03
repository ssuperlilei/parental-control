<template>
  <div class="timeline-wrap">
    <div v-bind="containerProps" class="virtual-container">
      <div v-bind="wrapperProps">
        <div
          v-for="{ data: group, index: gi } in list"
          :key="gi"
          class="hour-group"
        >
          <!-- Hour header -->
          <div class="hour-header">
            <div class="hour-dot" />
            <span class="hour-label">{{ group.label }}</span>
            <span class="hour-count">{{ group.items.length }} 张</span>
          </div>

          <!-- Mini grid of screenshots in this hour -->
          <div class="hour-grid">
            <div
              v-for="shot in group.items"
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
                  <el-icon size="18"><ZoomIn /></el-icon>
                </div>
                <el-tag size="small" class="shot-trigger">{{ triggerLabel(shot.trigger) }}</el-tag>
              </div>
              <div class="shot-time">{{ formatTime(shot.takenAt) }}</div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Empty state -->
    <div v-if="!props.loading && props.groups.length === 0" class="timeline-empty">
      <el-icon size="40" style="color: #2d3f54; margin-bottom: 14px"><Camera /></el-icon>
      <p>该时间段暂无截图</p>
    </div>

    <!-- Load more -->
    <div v-if="props.hasMore && !props.loading" class="load-more">
      <el-button :loading="props.loadingMore" @click="emit('loadMore')">加载更多</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useVirtualList } from '@vueuse/core'
import dayjs from 'dayjs'
import { ZoomIn, Camera } from '@element-plus/icons-vue'
import type { Screenshot } from '@/types'
import type { HourGroup } from '@/composables/useScreenshots'

const COLS = 3
const SHOT_H = 192   // thumb(140px) + time(28px) + gap(24px)
const HEADER_H = 52  // hour header

const props = defineProps<{
  groups: HourGroup[]
  loading: boolean
  loadingMore: boolean
  hasMore: boolean
}>()

const emit = defineEmits<{
  open: [shot: Screenshot]
  loadMore: []
}>()

function groupHeight(index: number): number {
  const group = props.groups[index]
  if (!group) return HEADER_H
  const rows = Math.ceil(group.items.length / COLS)
  return HEADER_H + rows * SHOT_H + 16 // 16px bottom margin
}

const { list, containerProps, wrapperProps } = useVirtualList(
  computed(() => props.groups),
  { itemHeight: groupHeight, overscan: 2 },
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
.timeline-wrap {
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

/* ── Hour group ── */
.hour-group {
  margin-bottom: 16px;
}

.hour-header {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  position: sticky;
  top: 0;
  background: #0F1629;
  padding: 8px 0 4px;
  z-index: 1;
}

.hour-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #00D4AA;
  flex-shrink: 0;
  box-shadow: 0 0 8px rgba(0, 212, 170, 0.4);
}

.hour-label {
  font-size: 14px;
  font-weight: 600;
  color: #c8d0da;
}

.hour-count {
  font-size: 12px;
  color: #7a8ba0;
  margin-left: 4px;
}

/* ── Screenshot grid within hour ── */
.hour-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  padding-left: 20px; /* align with timeline dots */
}

.shot-card {
  border-radius: 8px;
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

.shot-thumb {
  position: relative;
  height: 140px;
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
  top: 6px;
  right: 6px;
  background: rgba(0, 0, 0, 0.6) !important;
  border-color: transparent !important;
  color: #c8d0da !important;
  font-size: 10px;
}

.shot-time {
  padding: 6px 8px;
  font-size: 11px;
  color: #7a8ba0;
  font-variant-numeric: tabular-nums;
}

.timeline-empty {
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
