<template>
  <div class="device-detail">
    <div class="page-header">
      <el-button :icon="ArrowLeft" text @click="router.back()">返回</el-button>
      <h2 class="page-title">{{ device?.deviceName ?? '设备详情' }}</h2>
    </div>

    <el-tabs v-model="activeTab">
      <el-tab-pane label="应用使用" name="events">
        <div class="tab-placeholder">应用事件数据将在此展示</div>
      </el-tab-pane>
      <el-tab-pane label="截图记录" name="screenshots">
        <div class="tab-placeholder">截图记录将在此展示</div>
      </el-tab-pane>
      <el-tab-pane label="位置轨迹" name="location">
        <div class="tab-placeholder">位置信息将在此展示</div>
      </el-tab-pane>
      <el-tab-pane label="拦截规则" name="rules">
        <div class="tab-placeholder">拦截规则配置将在此展示</div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getDevice } from '@/api/devices'
import type { Device } from '@/types'

const route = useRoute()
const router = useRouter()
const device = ref<Device | null>(null)
const activeTab = ref('events')

onMounted(async () => {
  const id = Number(route.params.id)
  try {
    const res = await getDevice(id)
    device.value = res.data
  } catch {
    router.push('/devices')
  }
})
</script>

<style scoped>
.device-detail { max-width: 1200px; }

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin: 0;
  color: #1e2a3a;
}

.tab-placeholder {
  height: 200px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 14px;
}
</style>
