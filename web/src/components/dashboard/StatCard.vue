<template>
  <div class="stat-card">
    <div class="stat-header">
      <div class="stat-icon" :style="{ background: props.iconBg, color: props.iconColor }">
        <el-icon size="18"><component :is="props.icon" /></el-icon>
      </div>
      <span class="stat-title">{{ props.title }}</span>
    </div>

    <div class="stat-body">
      <el-skeleton v-if="props.loading" :rows="1" animated style="width: 60%" />
      <div v-else class="stat-value">
        <slot name="value">—</slot>
      </div>
      <div class="stat-sub">
        <slot name="sub" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { Component } from 'vue'

const props = defineProps<{
  title: string
  icon: Component
  iconColor: string
  iconBg: string
  loading?: boolean
}>()
</script>

<style scoped>
.stat-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 14px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  transition: border-color 0.2s, transform 0.2s;
}

.stat-card:hover {
  border-color: rgba(255, 255, 255, 0.1);
  transform: translateY(-1px);
}

.stat-header {
  display: flex;
  align-items: center;
  gap: 10px;
}

.stat-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-title {
  font-size: 13px;
  color: #7a8ba0;
  font-weight: 500;
}

.stat-body {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #e0e8f0;
  line-height: 1.1;
}

.stat-value small {
  font-size: 14px;
  font-weight: 400;
  color: #7a8ba0;
}

.stat-sub {
  font-size: 12px;
  color: #7a8ba0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
