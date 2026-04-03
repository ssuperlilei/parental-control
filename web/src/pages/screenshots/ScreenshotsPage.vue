<template>
  <div class="screenshots-page">

    <!-- Page header -->
    <div class="page-header">
      <div>
        <h2 class="page-title">截图查看</h2>
        <p class="page-desc">
          共 {{ total }} 张截图
          <span v-if="filtered.length !== screenshots.length">
            · 筛选后 {{ filtered.length }} 张
          </span>
        </p>
      </div>
      <el-button
        :loading="loading"
        :icon="Refresh"
        circle
        @click="load(true)"
      />
    </div>

    <!-- Filters & view toggle -->
    <div class="filter-bar">
      <div class="filter-left">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          size="small"
          value-format="YYYY-MM-DD"
          :clearable="false"
          class="date-picker"
        />

        <div class="period-tabs">
          <button
            v-for="p in PERIODS"
            :key="p.value"
            :class="['period-btn', { active: timePeriod === p.value }]"
            @click="timePeriod = p.value"
          >
            {{ p.label }}
          </button>
        </div>
      </div>

      <div class="view-toggle">
        <button
          :class="['toggle-btn', { active: viewMode === 'grid' }]"
          @click="viewMode = 'grid'"
        >
          <el-icon><Grid /></el-icon>
          网格
        </button>
        <button
          :class="['toggle-btn', { active: viewMode === 'timeline' }]"
          @click="viewMode = 'timeline'"
        >
          <el-icon><List /></el-icon>
          时间线
        </button>
      </div>
    </div>

    <!-- Content area -->
    <div class="content-area">
      <!-- Loading skeleton -->
      <div v-if="loading" class="skeleton-grid">
        <el-skeleton
          v-for="n in 9"
          :key="n"
          animated
          class="skeleton-card"
        >
          <template #template>
            <el-skeleton-item variant="image" style="height: 160px; border-radius: 8px;" />
            <el-skeleton-item variant="text" style="width: 60%; margin-top: 8px;" />
          </template>
        </el-skeleton>
      </div>

      <template v-else>
        <ScreenshotGrid
          v-if="viewMode === 'grid'"
          :rows="gridRows"
          :loading="loading"
          :loading-more="loadingMore"
          :has-more="hasMore"
          :total="total"
          @open="openLightbox"
          @load-more="loadMore"
        />

        <ScreenshotTimeline
          v-else
          :groups="hourGroups"
          :loading="loading"
          :loading-more="loadingMore"
          :has-more="hasMore"
          @open="openLightbox"
          @load-more="loadMore"
        />
      </template>
    </div>

  </div>

  <!-- Lightbox -->
  <ScreenshotLightbox
    :visible="lightboxVisible"
    :screenshots="filtered"
    :index="lightboxIndex"
    @close="lightboxVisible = false"
    @prev="lightboxIndex = Math.max(0, lightboxIndex - 1)"
    @next="lightboxIndex = Math.min(filtered.length - 1, lightboxIndex + 1)"
    @jump="lightboxIndex = $event"
  />
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { Refresh, Grid, List } from '@element-plus/icons-vue'
import { useScreenshots } from '@/composables/useScreenshots'
import type { TimePeriod } from '@/composables/useScreenshots'
import type { Screenshot } from '@/types'
import ScreenshotGrid from '@/components/screenshots/ScreenshotGrid.vue'
import ScreenshotTimeline from '@/components/screenshots/ScreenshotTimeline.vue'
import ScreenshotLightbox from '@/components/screenshots/ScreenshotLightbox.vue'

const PERIODS: { label: string; value: TimePeriod }[] = [
  { label: '全天', value: 'all' },
  { label: '上午', value: 'morning' },
  { label: '下午', value: 'afternoon' },
  { label: '晚上', value: 'evening' },
]

const {
  screenshots,
  filtered,
  gridRows,
  hourGroups,
  loading,
  loadingMore,
  total,
  hasMore,
  dateRange,
  timePeriod,
  viewMode,
  load,
  loadMore,
} = useScreenshots()

const lightboxVisible = ref(false)
const lightboxIndex = ref(0)

function openLightbox(shot: Screenshot): void {
  const idx = filtered.value.findIndex((s) => s.id === shot.id)
  lightboxIndex.value = idx >= 0 ? idx : 0
  lightboxVisible.value = true
}
</script>

<style scoped>
.screenshots-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 64px - 48px);
  max-width: 1400px;
  gap: 0;
}

/* ── Page header ── */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-shrink: 0;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  color: #e0e8f0;
  margin: 0 0 4px;
}

.page-desc {
  font-size: 13px;
  color: #7a8ba0;
  margin: 0;
}

/* ── Filter bar ── */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
  flex-shrink: 0;
  flex-wrap: wrap;
}

.filter-left {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.date-picker {
  width: 260px;
}

.period-tabs {
  display: flex;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 8px;
  padding: 3px;
  gap: 2px;
}

.period-btn {
  padding: 5px 14px;
  border-radius: 5px;
  border: none;
  background: none;
  color: #7a8ba0;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.period-btn.active {
  background: rgba(0, 212, 170, 0.12);
  color: #00D4AA;
}

.period-btn:hover:not(.active) {
  color: #c8d0da;
}

.view-toggle {
  display: flex;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 8px;
  padding: 3px;
  gap: 2px;
  flex-shrink: 0;
}

.toggle-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 5px 14px;
  border-radius: 5px;
  border: none;
  background: none;
  color: #7a8ba0;
  font-size: 13px;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.toggle-btn.active {
  background: rgba(0, 212, 170, 0.12);
  color: #00D4AA;
}

.toggle-btn:hover:not(.active) {
  color: #c8d0da;
}

/* ── Content ── */
.content-area {
  flex: 1;
  overflow: hidden;
  min-height: 0;
}

/* ── Loading skeleton ── */
.skeleton-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  padding: 4px;
}

.skeleton-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 10px;
  padding: 12px;
}

/* ── Element Plus dark overrides ── */
:deep(.el-date-editor .el-input__wrapper) {
  background: rgba(255, 255, 255, 0.04) !important;
  border-color: rgba(255, 255, 255, 0.08) !important;
  box-shadow: none !important;
}

:deep(.el-date-editor .el-input__inner) {
  color: #c8d0da !important;
}

:deep(.el-range-separator) {
  color: #7a8ba0 !important;
}
</style>
