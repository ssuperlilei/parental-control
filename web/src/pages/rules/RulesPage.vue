<template>
  <div class="rules-page">

    <!-- Page header -->
    <div class="page-header">
      <div>
        <h2 class="page-title">规则设置</h2>
        <p class="page-desc">管理应用限制、网站拦截和设备使用时间表</p>
      </div>
      <el-button :loading="loading" :icon="Refresh" circle @click="load()" />
    </div>

    <!-- Unsaved changes banner -->
    <transition name="banner-slide">
      <div v-if="scheduleIsDirty" class="unsaved-banner">
        <el-icon><Warning /></el-icon>
        <span>时间表有未保存的修改</span>
        <el-button
          type="warning"
          size="small"
          :loading="saving"
          @click="saveSchedule()"
        >
          立即保存
        </el-button>
        <el-button size="small" text @click="discardSchedule">放弃修改</el-button>
      </div>
    </transition>

    <!-- Tab navigation -->
    <div class="tab-bar">
      <button
        v-for="tab in TABS"
        :key="tab.key"
        :class="['tab-btn', { active: activeTab === tab.key }]"
        @click="activeTab = tab.key"
      >
        <el-icon><component :is="tab.icon" /></el-icon>
        {{ tab.label }}
        <span v-if="tab.key === 'domain' && domainRules.length" class="tab-badge">
          {{ domainRules.length }}
        </span>
        <span v-if="tab.key === 'schedule' && scheduleIsDirty" class="tab-dot" />
      </button>
    </div>

    <!-- Tab content -->
    <div class="tab-content">
      <transition name="tab-fade" mode="out-in">

        <!-- Tab 1: App time limits -->
        <div v-if="activeTab === 'app'" key="app">
          <AppTimeLimits
            :apps="knownApps"
            :app-rules="appRules"
            :loading="loading"
            @set-limit="handleSetLimit"
            @set-sleep-block="handleSetSleepBlock"
          />
        </div>

        <!-- Tab 2: Domain blocker -->
        <div v-else-if="activeTab === 'domain'" key="domain">
          <DomainBlocker
            :rules="domainRules"
            :loading="loading"
            @add="handleAddDomain"
            @remove="handleRemoveDomain"
            @toggle="handleToggleDomain"
          />
        </div>

        <!-- Tab 3: Week schedule -->
        <div v-else-if="activeTab === 'schedule'" key="schedule">
          <div class="schedule-section">
            <div class="section-header">
              <div>
                <span class="section-title">设备使用时间表</span>
                <span class="section-desc">红色格子为禁用时段，点击或拖拽选择</span>
              </div>
              <el-button
                type="primary"
                :loading="saving"
                :disabled="!scheduleIsDirty"
                @click="saveSchedule()"
              >
                保存时间表
              </el-button>
            </div>

            <WeekScheduler
              :matrix="scheduleMatrix"
              :is-dirty="scheduleIsDirty"
              @change="onScheduleChange"
            />
          </div>
        </div>

      </transition>
    </div>

  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Warning, Histogram, Link, Calendar } from '@element-plus/icons-vue'
import { useRules } from '@/composables/useRules'
import AppTimeLimits from '@/components/rules/AppTimeLimits.vue'
import DomainBlocker from '@/components/rules/DomainBlocker.vue'
import WeekScheduler from '@/components/rules/WeekScheduler.vue'

const TABS = [
  { key: 'app', label: '应用时间限制', icon: Histogram },
  { key: 'domain', label: '网站拦截', icon: Link },
  { key: 'schedule', label: '使用时间表', icon: Calendar },
] as const

type TabKey = typeof TABS[number]['key']
const activeTab = ref<TabKey>('app')

const {
  domainRules,
  appRules,
  knownApps,
  scheduleMatrix,
  scheduleIsDirty,
  loading,
  saving,
  load,
  addDomain,
  removeDomain,
  toggleDomain,
  setAppSleepBlock,
  setAppDailyLimit,
  saveSchedule,
} = useRules()

// ── Schedule matrix change ───────────────────────────────────────────────

function onScheduleChange(mat: boolean[][]): void {
  scheduleMatrix.value = mat
  scheduleIsDirty.value = true
}

function discardSchedule(): void {
  load()
}

// ── Domain handlers ──────────────────────────────────────────────────────

async function handleAddDomain(domain: string): Promise<void> {
  try {
    await addDomain(domain)
    ElMessage.success(`已添加拦截：${domain}`)
  } catch {
    ElMessage.error('添加失败，请重试')
  }
}

async function handleRemoveDomain(id: number): Promise<void> {
  try {
    await removeDomain(id)
    ElMessage.success('规则已删除')
  } catch {
    ElMessage.error('删除失败，请重试')
  }
}

async function handleToggleDomain(id: number, isActive: boolean): Promise<void> {
  try {
    await toggleDomain(id, isActive)
  } catch {
    ElMessage.error('操作失败，请重试')
  }
}

// ── App handlers ──────────────────────────────────────────────────────────

async function handleSetLimit(pkg: string, minutes: number): Promise<void> {
  try {
    await setAppDailyLimit(pkg, minutes)
    ElMessage.success(minutes === 0 ? '已取消每日限制' : `限制已设为 ${minutes} 分钟/天`)
  } catch {
    ElMessage.error('设置失败，请重试')
  }
}

async function handleSetSleepBlock(
  pkg: string,
  start: string | null,
  end: string | null,
): Promise<void> {
  try {
    await setAppSleepBlock(pkg, start, end)
    ElMessage.success(start ? `禁用时段已设置：${start} — ${end}` : '禁用时段已清除')
  } catch {
    ElMessage.error('设置失败，请重试')
  }
}

// ── Leave guard ───────────────────────────────────────────────────────────

onBeforeRouteLeave(async (_to, _from, next) => {
  if (!scheduleIsDirty.value) { next(); return }
  try {
    await ElMessageBox.confirm(
      '时间表有未保存的修改，离开后将丢失。确定要离开吗？',
      '未保存的修改',
      {
        confirmButtonText: '离开',
        cancelButtonText: '留下来',
        type: 'warning',
        confirmButtonClass: 'el-button--danger',
      },
    )
    next()
  } catch {
    next(false)
  }
})
</script>

<style scoped>
.rules-page {
  max-width: 900px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* ── Page header ── */
.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.page-title { font-size: 22px; font-weight: 700; color: #e0e8f0; margin: 0 0 4px; }
.page-desc { font-size: 13px; color: #7a8ba0; margin: 0; }

/* ── Unsaved banner ── */
.unsaved-banner {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  background: rgba(245, 158, 11, 0.1);
  border: 1px solid rgba(245, 158, 11, 0.3);
  border-radius: 10px;
  font-size: 13px;
  color: #f59e0b;
}

.unsaved-banner .el-icon { font-size: 16px; flex-shrink: 0; }

.banner-slide-enter-active, .banner-slide-leave-active { transition: all 0.25s ease; }
.banner-slide-enter-from, .banner-slide-leave-to { opacity: 0; transform: translateY(-8px); max-height: 0; }
.banner-slide-enter-to, .banner-slide-leave-from { max-height: 60px; }

/* ── Tab bar ── */
.tab-bar {
  display: flex;
  gap: 4px;
  background: rgba(255,255,255,0.03);
  border: 1px solid rgba(255,255,255,0.06);
  border-radius: 12px;
  padding: 4px;
}

.tab-btn {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 9px 18px;
  border-radius: 8px;
  border: none;
  background: none;
  color: #7a8ba0;
  font-size: 14px;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
  position: relative;
}

.tab-btn:hover:not(.active) { color: #c8d0da; background: rgba(255,255,255,0.03); }

.tab-btn.active {
  background: rgba(0, 212, 170, 0.1);
  color: #00D4AA;
}

.tab-badge {
  background: rgba(248, 113, 113, 0.2);
  color: #f87171;
  border-radius: 10px;
  padding: 0 6px;
  font-size: 11px;
  font-weight: 600;
  line-height: 18px;
}

.tab-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f59e0b;
  position: absolute;
  top: 6px;
  right: 6px;
}

/* ── Tab content ── */
.tab-content {
  background: rgba(255,255,255,0.03);
  border: 1px solid rgba(255,255,255,0.06);
  border-radius: 14px;
  padding: 24px;
}

.tab-fade-enter-active, .tab-fade-leave-active { transition: opacity 0.18s ease; }
.tab-fade-enter-from, .tab-fade-leave-to { opacity: 0; }

/* ── Schedule section ── */
.schedule-section { display: flex; flex-direction: column; gap: 16px; }

.section-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.section-title { font-size: 16px; font-weight: 600; color: #e0e8f0; display: block; }
.section-desc { font-size: 13px; color: #7a8ba0; margin-top: 4px; display: block; }
</style>
