<template>
  <div class="devices-page">
    <div class="page-header">
      <div>
        <h2 class="page-title">设备管理</h2>
        <p class="page-desc">管理已绑定的孩子设备</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="showAddDialog = true">绑定设备</el-button>
    </div>

    <div v-if="loading" class="loading-wrap">
      <el-icon class="loading-icon"><Loading /></el-icon>
    </div>

    <el-row v-else :gutter="20">
      <el-col :xs="24" :sm="12" :md="8" v-for="device in devices" :key="device.id">
        <div class="device-card" @click="goToDetail(device.id)">
          <div class="device-card-header">
            <div class="device-icon-wrap">
              <el-icon size="22" style="color: #00D4AA"><Cellphone /></el-icon>
            </div>
            <span :class="['status-badge', device.isOnline ? 'online' : 'offline']">
              {{ device.isOnline ? '在线' : '离线' }}
            </span>
          </div>
          <div class="device-name">{{ device.deviceName }}</div>
          <div class="device-meta">{{ device.deviceModel }} · Android {{ device.androidVersion }}</div>
          <div class="device-meta">
            最后在线：{{ device.lastSeenAt ? formatTime(device.lastSeenAt) : '从未' }}
          </div>
          <div class="device-arrow">
            <el-icon><ArrowRight /></el-icon>
          </div>
        </div>
      </el-col>
    </el-row>

    <div v-if="!loading && devices.length === 0" class="empty-state">
      <el-icon size="48" style="color: #2d3f54; margin-bottom: 16px;"><Cellphone /></el-icon>
      <p>暂无绑定设备</p>
      <el-button type="primary" size="small" @click="showAddDialog = true">立即绑定</el-button>
    </div>

    <el-dialog v-model="showAddDialog" title="绑定新设备" width="480px">
      <el-form :model="addForm" label-width="90px">
        <el-form-item label="设备名称">
          <el-input v-model="addForm.deviceName" placeholder="如：小明的手机" />
        </el-form-item>
        <el-form-item label="绑定码">
          <el-input v-model="addForm.deviceToken" placeholder="在子设备 App 中获取" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddDialog = false">取消</el-button>
        <el-button type="primary" :loading="adding" @click="handleAddDevice">确认绑定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus, Cellphone, ArrowRight, Loading } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import { getDevices, createDevice } from '@/api/devices'
import type { Device } from '@/types'

const router = useRouter()
const devices = ref<Device[]>([])
const loading = ref(false)
const showAddDialog = ref(false)
const adding = ref(false)

const addForm = reactive({ deviceName: '', deviceToken: '', deviceModel: '', androidVersion: '' })

function formatTime(time: string): string {
  return dayjs(time).format('YYYY-MM-DD HH:mm')
}

function goToDetail(id: number): void {
  router.push(`/devices/${id}`)
}

async function loadDevices(): Promise<void> {
  loading.value = true
  try {
    const res = await getDevices()
    devices.value = res.data
  } finally {
    loading.value = false
  }
}

async function handleAddDevice(): Promise<void> {
  if (!addForm.deviceName || !addForm.deviceToken) {
    ElMessage.warning('请填写设备名称和绑定码')
    return
  }
  adding.value = true
  try {
    await createDevice(addForm)
    ElMessage.success('绑定成功')
    showAddDialog.value = false
    await loadDevices()
  } catch {
    ElMessage.error('绑定失败，请检查绑定码是否正确')
  } finally {
    adding.value = false
  }
}

onMounted(loadDevices)
</script>

<style scoped>
.devices-page {
  max-width: 1200px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 28px;
}

.page-title {
  font-size: 22px;
  font-weight: 700;
  margin: 0 0 6px;
  color: #e0e8f0;
}

.page-desc {
  font-size: 14px;
  color: #7a8ba0;
  margin: 0;
}

.loading-wrap {
  display: flex;
  justify-content: center;
  padding: 60px;
  color: #00D4AA;
  font-size: 32px;
}

.loading-icon {
  animation: spin 1s linear infinite;
}

@keyframes spin {
  from { transform: rotate(0deg); }
  to { transform: rotate(360deg); }
}

.device-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 14px;
  padding: 20px;
  cursor: pointer;
  margin-bottom: 20px;
  transition: border-color 0.2s, transform 0.2s, background 0.2s;
  position: relative;
}

.device-card:hover {
  border-color: rgba(0, 212, 170, 0.3);
  background: rgba(0, 212, 170, 0.03);
  transform: translateY(-2px);
}

.device-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}

.device-icon-wrap {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  background: rgba(0, 212, 170, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
}

.status-badge {
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 20px;
  font-weight: 500;
}

.status-badge.online {
  background: rgba(0, 212, 170, 0.12);
  color: #00D4AA;
}

.status-badge.offline {
  background: rgba(74, 85, 104, 0.3);
  color: #7a8ba0;
}

.device-name {
  font-size: 16px;
  font-weight: 600;
  color: #e0e8f0;
  margin-bottom: 6px;
}

.device-meta {
  font-size: 13px;
  color: #7a8ba0;
  margin-top: 4px;
}

.device-arrow {
  position: absolute;
  bottom: 20px;
  right: 20px;
  color: #4a5568;
  transition: color 0.2s;
}

.device-card:hover .device-arrow {
  color: #00D4AA;
}

.empty-state {
  text-align: center;
  padding: 80px 24px;
  color: #4a5568;
  font-size: 14px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}
</style>
