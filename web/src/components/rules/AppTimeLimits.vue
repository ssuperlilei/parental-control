<template>
  <div class="section">
    <div class="section-header">
      <span class="section-title">应用时间限制</span>
      <span class="section-desc">针对每个应用设置每日使用上限和禁用时段</span>
    </div>

    <el-skeleton v-if="props.loading" :rows="4" animated />

    <div v-else-if="props.apps.length === 0" class="empty-tip">
      <p>暂未检测到应用使用记录，待设备上报数据后自动显示</p>
    </div>

    <div v-else class="app-list">
      <div v-for="app in props.apps" :key="app.packageName" class="app-item">
        <!-- App header row -->
        <div class="app-header" @click="toggleExpand(app.packageName)">
          <div class="app-info">
            <div class="app-avatar">
              {{ (app.appName || app.packageName).charAt(0).toUpperCase() }}
            </div>
            <div class="app-meta">
              <span class="app-name">{{ app.appName || app.packageName }}</span>
              <span class="app-pkg">{{ app.packageName }}</span>
            </div>
          </div>
          <div class="app-right">
            <el-tag
              v-if="getBlockRule(app.packageName)"
              size="small"
              type="danger"
              class="rule-tag"
            >
              禁用时段
            </el-tag>
            <el-tag
              v-if="getLimitRule(app.packageName)"
              size="small"
              type="warning"
              class="rule-tag"
            >
              限时
            </el-tag>
            <el-icon :class="['expand-icon', { open: expanded.has(app.packageName) }]">
              <ArrowDown />
            </el-icon>
          </div>
        </div>

        <!-- Expanded settings -->
        <transition name="expand">
          <div v-if="expanded.has(app.packageName)" class="app-settings">
            <!-- Daily limit slider -->
            <div class="setting-row">
              <label class="setting-label">每日使用上限</label>
              <div class="slider-wrap">
                <el-slider
                  :model-value="getLimitMinutes(app.packageName)"
                  :min="0"
                  :max="480"
                  :step="15"
                  :format-tooltip="formatMinutes"
                  :marks="LIMIT_MARKS"
                  class="limit-slider"
                  @change="(v: number) => onLimitChange(app.packageName, v)"
                />
                <span class="slider-label">
                  {{ getLimitMinutes(app.packageName) === 0
                    ? '不限制'
                    : formatMinutes(getLimitMinutes(app.packageName)) }}
                </span>
              </div>
            </div>

            <!-- Sleep block time range -->
            <div class="setting-row">
              <label class="setting-label">禁用时间段</label>
              <div class="time-row">
                <el-time-select
                  :model-value="getBlockStart(app.packageName)"
                  placeholder="开始时间"
                  start="00:00"
                  end="23:30"
                  step="00:30"
                  size="small"
                  class="time-sel"
                  @change="(v: string | null) => onBlockChange(app.packageName, v, getBlockEnd(app.packageName))"
                />
                <span class="time-sep">至</span>
                <el-time-select
                  :model-value="getBlockEnd(app.packageName)"
                  placeholder="结束时间"
                  start="00:00"
                  end="23:30"
                  step="00:30"
                  size="small"
                  class="time-sel"
                  @change="(v: string | null) => onBlockChange(app.packageName, getBlockStart(app.packageName), v)"
                />
                <el-button
                  v-if="getBlockRule(app.packageName)"
                  text
                  type="danger"
                  size="small"
                  @click="onBlockChange(app.packageName, null, null)"
                >
                  清除
                </el-button>
              </div>
            </div>
          </div>
        </transition>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowDown } from '@element-plus/icons-vue'
import type { AppUsageSummary, BlockRule } from '@/types'

const LIMIT_MARKS = { 0: '0', 60: '1h', 120: '2h', 240: '4h', 480: '8h' }

const props = defineProps<{
  apps: AppUsageSummary[]
  appRules: BlockRule[]
  loading: boolean
}>()

const emit = defineEmits<{
  setLimit: [pkg: string, minutes: number]
  setSleepBlock: [pkg: string, start: string | null, end: string | null]
}>()

const expanded = reactive(new Set<string>())
const pendingOps = reactive(new Set<string>())

function toggleExpand(pkg: string): void {
  if (expanded.has(pkg)) expanded.delete(pkg)
  else expanded.add(pkg)
}

function getBlockRule(pkg: string): BlockRule | undefined {
  return props.appRules.find((r) => r.target === pkg && r.scheduleStart !== 'limit')
}

function getLimitRule(pkg: string): BlockRule | undefined {
  return props.appRules.find((r) => r.target === pkg && r.scheduleStart === 'limit')
}

function getLimitMinutes(pkg: string): number {
  const rule = getLimitRule(pkg)
  return rule ? Number(rule.scheduleEnd) || 0 : 0
}

function getBlockStart(pkg: string): string | null {
  return getBlockRule(pkg)?.scheduleStart ?? null
}

function getBlockEnd(pkg: string): string | null {
  return getBlockRule(pkg)?.scheduleEnd ?? null
}

function formatMinutes(v: number): string {
  if (v === 0) return '不限制'
  const h = Math.floor(v / 60)
  const m = v % 60
  return h > 0 ? (m > 0 ? `${h}h${m}m` : `${h}h`) : `${m}m`
}

async function onLimitChange(pkg: string, minutes: number): Promise<void> {
  if (pendingOps.has(`limit:${pkg}`)) return
  pendingOps.add(`limit:${pkg}`)
  try {
    emit('setLimit', pkg, minutes)
  } finally {
    pendingOps.delete(`limit:${pkg}`)
  }
}

function onBlockChange(pkg: string, start: string | null, end: string | null): void {
  if (start && !end) { ElMessage.warning('请选择结束时间'); return }
  if (!start && end) { ElMessage.warning('请选择开始时间'); return }
  emit('setSleepBlock', pkg, start, end)
}
</script>

<style scoped>
.section { display: flex; flex-direction: column; gap: 16px; }

.section-header { margin-bottom: 4px; }

.section-title { font-size: 16px; font-weight: 600; color: #e0e8f0; display: block; }

.section-desc { font-size: 13px; color: #7a8ba0; margin-top: 4px; display: block; }

.empty-tip {
  padding: 40px;
  text-align: center;
  color: #4a5568;
  font-size: 14px;
  background: rgba(255,255,255,0.02);
  border-radius: 10px;
  border: 1px dashed rgba(255,255,255,0.06);
}

.app-list { display: flex; flex-direction: column; gap: 8px; }

.app-item {
  background: rgba(255,255,255,0.04);
  border: 1px solid rgba(255,255,255,0.06);
  border-radius: 12px;
  overflow: hidden;
  transition: border-color 0.2s;
}

.app-item:hover { border-color: rgba(255,255,255,0.1); }

.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  cursor: pointer;
  user-select: none;
}

.app-info { display: flex; align-items: center; gap: 12px; }

.app-avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #00D4AA22, #0099cc22);
  border: 1px solid rgba(0,212,170,0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  color: #00D4AA;
  flex-shrink: 0;
}

.app-meta { display: flex; flex-direction: column; gap: 2px; }

.app-name { font-size: 14px; font-weight: 500; color: #c8d0da; }

.app-pkg { font-size: 11px; color: #4a5568; }

.app-right { display: flex; align-items: center; gap: 8px; }

.rule-tag { flex-shrink: 0; }

.expand-icon {
  color: #7a8ba0;
  transition: transform 0.2s;
  font-size: 14px;
}
.expand-icon.open { transform: rotate(180deg); }

/* Expanded settings */
.app-settings {
  padding: 4px 16px 16px;
  border-top: 1px solid rgba(255,255,255,0.04);
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.setting-row { display: flex; flex-direction: column; gap: 8px; }

.setting-label { font-size: 12px; color: #7a8ba0; font-weight: 500; }

.slider-wrap { display: flex; align-items: center; gap: 16px; padding: 0 8px; }

.limit-slider { flex: 1; }

.slider-label { font-size: 13px; color: #00D4AA; width: 64px; text-align: right; flex-shrink: 0; }

.time-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }

.time-sel { width: 120px; }

.time-sep { font-size: 13px; color: #7a8ba0; }

/* Expand transition */
.expand-enter-active, .expand-leave-active { transition: all 0.25s ease; overflow: hidden; }
.expand-enter-from, .expand-leave-to { opacity: 0; max-height: 0; padding-top: 0; padding-bottom: 0; }
.expand-enter-to, .expand-leave-from { max-height: 200px; }
</style>
