<template>
  <teleport to="body">
    <transition name="lightbox-fade">
      <div v-if="props.visible" class="lightbox-overlay" @click.self="emit('close')">

        <!-- Toolbar -->
        <div class="lightbox-toolbar">
          <div class="lightbox-meta">
            <span class="lb-index">{{ props.index + 1 }} / {{ props.screenshots.length }}</span>
            <span class="lb-time">{{ current ? formatFull(current.takenAt) : '' }}</span>
            <el-tag v-if="current" size="small" class="lb-trigger">
              {{ triggerLabel(current.trigger) }}
            </el-tag>
          </div>
          <button class="lb-close" @click="emit('close')">
            <el-icon size="20"><Close /></el-icon>
          </button>
        </div>

        <!-- Image area -->
        <div class="lightbox-stage">
          <button
            class="lb-nav lb-prev"
            :disabled="props.index <= 0"
            @click="emit('prev')"
          >
            <el-icon size="28"><ArrowLeft /></el-icon>
          </button>

          <transition :name="slideDir" mode="out-in">
            <img
              v-if="current"
              :key="current.id"
              :src="current.fileUrl"
              class="lightbox-img"
              alt="Screenshot"
            />
          </transition>

          <button
            class="lb-nav lb-next"
            :disabled="props.index >= props.screenshots.length - 1"
            @click="emit('next')"
          >
            <el-icon size="28"><ArrowRight /></el-icon>
          </button>
        </div>

        <!-- Thumbnail strip -->
        <div class="lb-thumbs" ref="thumbsRef">
          <img
            v-for="(s, i) in props.screenshots"
            :key="s.id"
            :src="s.fileUrl"
            :class="['lb-thumb', { active: i === props.index }]"
            loading="lazy"
            @click="emit('jump', i)"
          />
        </div>

      </div>
    </transition>
  </teleport>
</template>

<script setup lang="ts">
import { computed, watch, ref, onMounted, onUnmounted } from 'vue'
import dayjs from 'dayjs'
import { Close, ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import type { Screenshot } from '@/types'

const props = defineProps<{
  visible: boolean
  screenshots: Screenshot[]
  index: number
}>()

const emit = defineEmits<{
  close: []
  prev: []
  next: []
  jump: [index: number]
}>()

const thumbsRef = ref<HTMLElement | null>(null)
const slideDir = ref('slide-left')
let prevIndex = props.index

const current = computed<Screenshot | undefined>(() => props.screenshots[props.index])

watch(
  () => props.index,
  (newVal, oldVal) => {
    slideDir.value = newVal > oldVal ? 'slide-left' : 'slide-right'
    prevIndex = oldVal
    scrollThumbIntoView(newVal)
  },
)

watch(
  () => props.visible,
  (v) => {
    if (v) {
      document.addEventListener('keydown', onKeydown)
      document.body.style.overflow = 'hidden'
    } else {
      document.removeEventListener('keydown', onKeydown)
      document.body.style.overflow = ''
    }
  },
)

onMounted(() => {
  if (props.visible) {
    document.addEventListener('keydown', onKeydown)
    document.body.style.overflow = 'hidden'
  }
})

onUnmounted(() => {
  document.removeEventListener('keydown', onKeydown)
  document.body.style.overflow = ''
})

function onKeydown(e: KeyboardEvent): void {
  if (!props.visible) return
  if (e.key === 'ArrowLeft') emit('prev')
  else if (e.key === 'ArrowRight') emit('next')
  else if (e.key === 'Escape') emit('close')
}

function scrollThumbIntoView(index: number): void {
  const el = thumbsRef.value
  if (!el) return
  const thumb = el.children[index] as HTMLElement | undefined
  thumb?.scrollIntoView({ behavior: 'smooth', inline: 'center', block: 'nearest' })
}

function formatFull(time: string): string {
  return dayjs(time).format('YYYY-MM-DD HH:mm:ss')
}

function triggerLabel(t: Screenshot['trigger']): string {
  const map: Record<Screenshot['trigger'], string> = {
    scheduled: '定时截图',
    manual: '手动截图',
    keyword: '关键词触发',
  }
  return map[t]
}

void prevIndex
</script>

<style scoped>
.lightbox-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.92);
  z-index: 9000;
  display: flex;
  flex-direction: column;
  backdrop-filter: blur(4px);
}

/* ── Toolbar ── */
.lightbox-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 24px;
  flex-shrink: 0;
}

.lightbox-meta {
  display: flex;
  align-items: center;
  gap: 12px;
}

.lb-index {
  font-size: 14px;
  color: #7a8ba0;
  font-variant-numeric: tabular-nums;
}

.lb-time {
  font-size: 14px;
  color: #c8d0da;
}

.lb-trigger {
  background: rgba(0, 212, 170, 0.12);
  color: #00D4AA;
  border-color: transparent;
}

.lb-close {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.06);
  border: none;
  color: #c8d0da;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.2s, color 0.2s;
}

.lb-close:hover {
  background: rgba(245, 108, 108, 0.15);
  color: #f87171;
}

/* ── Stage ── */
.lightbox-stage {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  padding: 0 16px;
  min-height: 0;
  position: relative;
}

.lb-nav {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.08);
  border: none;
  color: #c8d0da;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  transition: background 0.2s, color 0.2s;
}

.lb-nav:hover:not(:disabled) {
  background: rgba(0, 212, 170, 0.15);
  color: #00D4AA;
}

.lb-nav:disabled {
  opacity: 0.2;
  cursor: not-allowed;
}

.lightbox-img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
  border-radius: 8px;
  box-shadow: 0 16px 64px rgba(0, 0, 0, 0.6);
  user-select: none;
}

/* ── Thumbnail strip ── */
.lb-thumbs {
  display: flex;
  gap: 6px;
  padding: 12px 24px;
  overflow-x: auto;
  flex-shrink: 0;
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.12) transparent;
}

.lb-thumb {
  width: 60px;
  height: 44px;
  object-fit: cover;
  border-radius: 4px;
  border: 2px solid transparent;
  cursor: pointer;
  opacity: 0.5;
  transition: opacity 0.2s, border-color 0.2s;
  flex-shrink: 0;
}

.lb-thumb:hover {
  opacity: 0.8;
}

.lb-thumb.active {
  border-color: #00D4AA;
  opacity: 1;
}

/* ── Transitions ── */
.lightbox-fade-enter-active,
.lightbox-fade-leave-active {
  transition: opacity 0.2s ease;
}
.lightbox-fade-enter-from,
.lightbox-fade-leave-to {
  opacity: 0;
}

.slide-left-enter-active,
.slide-left-leave-active,
.slide-right-enter-active,
.slide-right-leave-active {
  transition: all 0.2s ease;
}
.slide-left-enter-from { transform: translateX(40px); opacity: 0; }
.slide-left-leave-to { transform: translateX(-40px); opacity: 0; }
.slide-right-enter-from { transform: translateX(-40px); opacity: 0; }
.slide-right-leave-to { transform: translateX(40px); opacity: 0; }
</style>
