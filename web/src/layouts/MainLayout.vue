<template>
  <div class="layout-root">
    <!-- Sidebar -->
    <aside :class="['sidebar', { collapsed: isCollapsed }]">
      <div class="sidebar-logo">
        <span class="logo-icon">🛡️</span>
        <transition name="label-fade">
          <span v-if="!isCollapsed" class="logo-text">ParentalGuard</span>
        </transition>
      </div>

      <nav class="sidebar-nav">
        <RouterLink
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          :class="['nav-item', { active: isActive(item.path) }]"
        >
          <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
          <transition name="label-fade">
            <span v-if="!isCollapsed" class="nav-label">{{ item.label }}</span>
          </transition>
        </RouterLink>
      </nav>

      <button class="collapse-btn" @click="toggleCollapse">
        <el-icon><component :is="isCollapsed ? ArrowRight : ArrowLeft" /></el-icon>
      </button>
    </aside>

    <!-- Main area -->
    <div class="main-area">
      <!-- Header -->
      <header class="topbar">
        <div class="topbar-left">
          <el-select
            v-if="deviceStore.devices.length > 0"
            :model-value="deviceStore.currentDevice?.id"
            placeholder="选择设备"
            size="small"
            class="device-selector"
            @change="handleDeviceChange"
          >
            <el-option
              v-for="device in deviceStore.devices"
              :key="device.id"
              :label="device.deviceName"
              :value="device.id"
            >
              <div class="device-option">
                <span
                  :class="['device-dot', device.isOnline ? 'online' : 'offline']"
                />
                <span>{{ device.deviceName }}</span>
                <span class="device-model">{{ device.deviceModel }}</span>
              </div>
            </el-option>
          </el-select>
          <span v-else class="no-device">暂无设备</span>
        </div>

        <div class="topbar-right">
          <div class="user-info">
            <div class="user-avatar">
              {{ authStore.user?.displayName?.charAt(0)?.toUpperCase() }}
            </div>
            <span class="user-name">{{ authStore.user?.displayName }}</span>
          </div>
          <el-divider direction="vertical" />
          <button class="logout-btn" @click="handleLogout">
            <el-icon><SwitchButton /></el-icon>
            <span>退出</span>
          </button>
        </div>
      </header>

      <!-- Content -->
      <main class="content-area">
        <RouterView v-slot="{ Component, route }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" :key="route.path" />
          </transition>
        </RouterView>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import {
  DataBoard,
  Cellphone,
  Histogram,
  Document,
  Location,
  Setting,
  Camera,
  ArrowLeft,
  ArrowRight,
  SwitchButton,
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useDeviceStore } from '@/stores/device'
import type { Device } from '@/types'

const route = useRoute()
const authStore = useAuthStore()
const deviceStore = useDeviceStore()

const isCollapsed = ref(false)

const navItems = [
  { path: '/dashboard', label: '仪表盘', icon: DataBoard },
  { path: '/devices', label: '设备管理', icon: Cellphone },
  { path: '/app-usage', label: '应用使用', icon: Histogram },
  { path: '/history', label: '浏览记录', icon: Document },
  { path: '/location', label: '位置追踪', icon: Location },
  { path: '/rules', label: '规则设置', icon: Setting },
  { path: '/screenshots', label: '截图查看', icon: Camera },
]

function isActive(path: string): boolean {
  return route.path === path || route.path.startsWith(path + '/')
}

function toggleCollapse(): void {
  isCollapsed.value = !isCollapsed.value
}

function handleDeviceChange(deviceId: number): void {
  const device = deviceStore.devices.find((d: Device) => d.id === deviceId)
  if (device) deviceStore.selectDevice(device)
}

async function handleLogout(): Promise<void> {
  await authStore.logout()
}

const DEVICE_LIST_POLL_MS = 30_000
let deviceListPoll: ReturnType<typeof setInterval> | null = null

onMounted(() => {
  void deviceStore.fetchDevices()
  deviceListPoll = setInterval(() => {
    void deviceStore.fetchDevices()
  }, DEVICE_LIST_POLL_MS)
})

onUnmounted(() => {
  if (deviceListPoll != null) {
    clearInterval(deviceListPoll)
    deviceListPoll = null
  }
})
</script>

<style scoped>
.layout-root {
  display: flex;
  height: 100vh;
  background: #0F1629;
  overflow: hidden;
}

/* ── Sidebar ── */
.sidebar {
  width: 220px;
  min-width: 220px;
  background: #0a1020;
  display: flex;
  flex-direction: column;
  transition: width 0.25s ease, min-width 0.25s ease;
  border-right: 1px solid rgba(255, 255, 255, 0.06);
  overflow: hidden;
}

.sidebar.collapsed {
  width: 64px;
  min-width: 64px;
}

.sidebar-logo {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  white-space: nowrap;
  overflow: hidden;
}

.collapsed .sidebar-logo {
  padding: 0;
  justify-content: center;
}

.logo-icon {
  font-size: 22px;
  flex-shrink: 0;
}

.logo-text {
  font-size: 15px;
  font-weight: 700;
  background: linear-gradient(135deg, #fff 0%, #00D4AA 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
  white-space: nowrap;
}

.sidebar-nav {
  flex: 1;
  padding: 12px 0;
  overflow-y: auto;
  overflow-x: hidden;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 20px;
  height: 44px;
  color: #7a8ba0;
  text-decoration: none;
  font-size: 14px;
  white-space: nowrap;
  overflow: hidden;
  transition: color 0.2s, background 0.2s;
  position: relative;
  border-left: 3px solid transparent;
}

.collapsed .nav-item {
  padding: 0;
  justify-content: center;
  border-left-width: 0;
}

.nav-item:hover {
  color: #c8d0da;
  background: rgba(255, 255, 255, 0.04);
}

.nav-item.active {
  color: #00D4AA;
  background: rgba(0, 212, 170, 0.08);
  border-left-color: #00D4AA;
}

.collapsed .nav-item.active {
  border-left-width: 0;
  border-bottom: none;
}

.nav-icon {
  font-size: 18px;
  flex-shrink: 0;
}

.nav-label {
  white-space: nowrap;
}

.collapse-btn {
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: none;
  border: none;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  color: #7a8ba0;
  cursor: pointer;
  transition: color 0.2s, background 0.2s;
  font-size: 16px;
}

.collapse-btn:hover {
  color: #00D4AA;
  background: rgba(0, 212, 170, 0.06);
}

/* ── Main area ── */
.main-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
}

/* ── Topbar ── */
.topbar {
  height: 64px;
  background: #111827;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  flex-shrink: 0;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.device-selector {
  width: 200px;
}

.device-option {
  display: flex;
  align-items: center;
  gap: 8px;
}

.device-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.device-dot.online {
  background: #00D4AA;
  box-shadow: 0 0 6px rgba(0, 212, 170, 0.5);
}

.device-dot.offline {
  background: #4a5568;
}

.device-model {
  margin-left: auto;
  font-size: 12px;
  color: #9ca3af;
}

.no-device {
  color: #4a5568;
  font-size: 14px;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: linear-gradient(135deg, #00D4AA, #0099cc);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
}

.user-name {
  font-size: 14px;
  color: #c8d0da;
}

.logout-btn {
  display: flex;
  align-items: center;
  gap: 6px;
  background: none;
  border: none;
  color: #7a8ba0;
  font-size: 14px;
  cursor: pointer;
  padding: 6px 10px;
  border-radius: 6px;
  transition: color 0.2s, background 0.2s;
}

.logout-btn:hover {
  color: #f56c6c;
  background: rgba(245, 108, 108, 0.08);
}

/* ── Content ── */
.content-area {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
  background: #0F1629;
}

/* ── Transitions ── */
.label-fade-enter-active,
.label-fade-leave-active {
  transition: opacity 0.15s ease;
}
.label-fade-enter-from,
.label-fade-leave-to {
  opacity: 0;
}

.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}
.page-fade-enter-from {
  opacity: 0;
  transform: translateY(8px);
}
.page-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
