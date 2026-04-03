<template>
  <div class="actions-card">
    <div class="card-header">
      <span class="card-title">快捷操作</span>
    </div>

    <div class="action-list">
      <!-- Lock screen -->
      <div class="action-item" @click="confirmLock = true">
        <div class="action-icon-wrap lock">
          <el-icon size="20"><Lock /></el-icon>
        </div>
        <div class="action-info">
          <span class="action-name">远程锁屏</span>
          <span class="action-desc">立即锁定设备屏幕</span>
        </div>
        <el-icon class="action-arrow"><ArrowRight /></el-icon>
      </div>

      <!-- Block domain -->
      <div class="action-item" @click="showDomainInput = true">
        <div class="action-icon-wrap block">
          <el-icon size="20"><Remove /></el-icon>
        </div>
        <div class="action-info">
          <span class="action-name">添加网站拦截</span>
          <span class="action-desc">快速封锁指定域名</span>
        </div>
        <el-icon class="action-arrow"><ArrowRight /></el-icon>
      </div>

      <!-- View screenshots -->
      <div class="action-item" @click="router.push('/screenshots')">
        <div class="action-icon-wrap screenshot">
          <el-icon size="20"><Camera /></el-icon>
        </div>
        <div class="action-info">
          <span class="action-name">查看今日截图</span>
          <span class="action-desc">浏览设备屏幕截图</span>
        </div>
        <el-icon class="action-arrow"><ArrowRight /></el-icon>
      </div>

      <!-- Rule settings -->
      <div class="action-item" @click="router.push('/rules')">
        <div class="action-icon-wrap rules">
          <el-icon size="20"><Setting /></el-icon>
        </div>
        <div class="action-info">
          <span class="action-name">规则管理</span>
          <span class="action-desc">管理所有拦截规则</span>
        </div>
        <el-icon class="action-arrow"><ArrowRight /></el-icon>
      </div>
    </div>
  </div>

  <!-- Lock confirm dialog -->
  <el-dialog v-model="confirmLock" title="远程锁屏确认" width="360px">
    <p class="confirm-text">确定要远程锁定该设备屏幕吗？设备需在线才能执行。</p>
    <template #footer>
      <el-button @click="confirmLock = false">取消</el-button>
      <el-button type="danger" :loading="locking" @click="handleLock">确认锁屏</el-button>
    </template>
  </el-dialog>

  <!-- Add domain block dialog -->
  <el-dialog v-model="showDomainInput" title="添加网站拦截" width="400px">
    <el-input
      v-model="domainInput"
      placeholder="例如：tiktok.com"
      clearable
      @keyup.enter="handleAddDomain"
    />
    <template #footer>
      <el-button @click="showDomainInput = false">取消</el-button>
      <el-button type="primary" :loading="addingDomain" @click="handleAddDomain">添加拦截</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Lock, Remove, Camera, Setting, ArrowRight } from '@element-plus/icons-vue'
import { lockDevice } from '@/api/devices'
import { createRule } from '@/api/rules'
import { useDeviceStore } from '@/stores/device'

const router = useRouter()
const deviceStore = useDeviceStore()

const confirmLock = ref(false)
const locking = ref(false)
const showDomainInput = ref(false)
const domainInput = ref('')
const addingDomain = ref(false)

async function handleLock(): Promise<void> {
  const deviceId = deviceStore.currentDevice?.id
  if (!deviceId) { ElMessage.warning('请先选择设备'); return }

  locking.value = true
  try {
    const res = await lockDevice(deviceId)
    ElMessage.success(res.data.delivered ? '锁屏指令已发送' : '设备离线，指令已排队')
    confirmLock.value = false
  } catch {
    ElMessage.error('操作失败，请重试')
  } finally {
    locking.value = false
  }
}

async function handleAddDomain(): Promise<void> {
  const deviceId = deviceStore.currentDevice?.id
  const domain = domainInput.value.trim()
  if (!deviceId) { ElMessage.warning('请先选择设备'); return }
  if (!domain) { ElMessage.warning('请输入域名'); return }

  addingDomain.value = true
  try {
    await createRule({ deviceId, ruleType: 'domain', target: domain })
    ElMessage.success(`已添加拦截：${domain}`)
    showDomainInput.value = false
    domainInput.value = ''
  } catch {
    ElMessage.error('添加失败，请重试')
  } finally {
    addingDomain.value = false
  }
}
</script>

<style scoped>
.actions-card {
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid rgba(255, 255, 255, 0.06);
  border-radius: 14px;
  padding: 20px;
  height: 100%;
}

.card-header {
  margin-bottom: 16px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #c8d0da;
}

.action-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.action-item {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px;
  border-radius: 10px;
  cursor: pointer;
  transition: background 0.2s;
  border: 1px solid transparent;
}

.action-item:hover {
  background: rgba(255, 255, 255, 0.04);
  border-color: rgba(255, 255, 255, 0.06);
}

.action-icon-wrap {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.action-icon-wrap.lock { background: rgba(248, 113, 113, 0.12); color: #f87171; }
.action-icon-wrap.block { background: rgba(251, 146, 60, 0.12); color: #fb923c; }
.action-icon-wrap.screenshot { background: rgba(96, 165, 250, 0.12); color: #60a5fa; }
.action-icon-wrap.rules { background: rgba(167, 139, 250, 0.12); color: #a78bfa; }

.action-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.action-name {
  font-size: 14px;
  font-weight: 500;
  color: #c8d0da;
}

.action-desc {
  font-size: 12px;
  color: #7a8ba0;
}

.action-arrow {
  color: #4a5568;
  font-size: 14px;
  flex-shrink: 0;
}

.action-item:hover .action-arrow {
  color: #00D4AA;
}

.confirm-text {
  color: #c8d0da;
  font-size: 14px;
  line-height: 1.6;
}
</style>
