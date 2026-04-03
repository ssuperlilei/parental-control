<template>
  <div class="stream-card">
    <div class="card-header">
      <span class="card-title">实时事件流</span>
      <span :class="['ws-indicator', connected ? 'live' : 'offline']">
        <span class="dot" />
        {{ connected ? 'LIVE' : '重连中' }}
      </span>
    </div>

    <div class="event-list" ref="listRef">
      <transition-group name="event-slide" tag="div">
        <div
          v-for="event in props.events"
          :key="event.id"
          class="event-item"
        >
          <span class="event-icon">{{ event.icon }}</span>
          <div class="event-body">
            <span class="event-summary">{{ event.summary }}</span>
            <span class="event-time">{{ event.time }}</span>
          </div>
        </div>
      </transition-group>
      <div v-if="props.events.length === 0" class="stream-empty">
        <p>等待实时事件...</p>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { RealtimeEvent } from '@/types'

const props = defineProps<{
  events: RealtimeEvent[]
  connected: boolean
}>()
</script>

<style scoped>
.stream-card {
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
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  flex-shrink: 0;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #c8d0da;
}

.ws-indicator {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.5px;
}

.ws-indicator.live {
  color: #00D4AA;
}

.ws-indicator.offline {
  color: #f87171;
}

.dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.ws-indicator.live .dot {
  animation: pulse 1.5s ease infinite;
}

@keyframes pulse {
  0%, 100% { opacity: 1; transform: scale(1); }
  50% { opacity: 0.4; transform: scale(0.8); }
}

.event-list {
  flex: 1;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.event-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.02);
  border: 1px solid transparent;
  transition: border-color 0.2s;
}

.event-item:first-child {
  border-color: rgba(0, 212, 170, 0.12);
  background: rgba(0, 212, 170, 0.04);
}

.event-icon {
  font-size: 16px;
  flex-shrink: 0;
  line-height: 1.4;
}

.event-body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.event-summary {
  font-size: 13px;
  color: #c8d0da;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.event-time {
  font-size: 11px;
  color: #4a5568;
  font-variant-numeric: tabular-nums;
}

.stream-empty {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #4a5568;
  font-size: 13px;
}

.event-slide-enter-active {
  transition: all 0.3s ease;
}

.event-slide-enter-from {
  opacity: 0;
  transform: translateY(-12px);
}
</style>
