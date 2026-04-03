<template>
  <div class="register-card">
    <div class="register-header">
      <h1 class="register-title">创建账号</h1>
      <p class="register-subtitle">开始守护您孩子的数字安全</p>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="handleRegister">
      <el-form-item prop="displayName">
        <el-input
          v-model="form.displayName"
          placeholder="您的姓名"
          size="large"
          :prefix-icon="User"
        />
      </el-form-item>
      <el-form-item prop="email">
        <el-input
          v-model="form.email"
          placeholder="邮箱地址"
          size="large"
          :prefix-icon="Message"
          autocomplete="email"
        />
      </el-form-item>
      <el-form-item prop="password">
        <el-input
          v-model="form.password"
          type="password"
          placeholder="密码（至少 8 位）"
          size="large"
          show-password
          :prefix-icon="Lock"
          autocomplete="new-password"
        />
      </el-form-item>

      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :loading="loading"
        native-type="submit"
      >
        注册
      </el-button>
    </el-form>

    <p class="alt-link">
      已有账号？
      <RouterLink to="/login">立即登录</RouterLink>
    </p>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { User, Message, Lock } from '@element-plus/icons-vue'
import { register } from '@/api/auth'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({ displayName: '', email: '', password: '' })

const rules: FormRules = {
  displayName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' },
  ],
}

async function handleRegister(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await register(form)
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch {
    ElMessage.error('注册失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-card {
  width: 420px;
  background: rgba(255, 255, 255, 0.04);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 20px;
  padding: 48px 44px;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.4);
}

.register-header {
  margin-bottom: 36px;
}

.register-title {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 700;
  color: #fff;
}

.register-subtitle {
  margin: 0;
  font-size: 14px;
  color: #7a8ba0;
}

.submit-btn {
  width: 100%;
  margin-top: 8px;
  background: linear-gradient(135deg, #00D4AA 0%, #00a882 100%);
  border: none;
  font-weight: 600;
  letter-spacing: 0.5px;
}

.submit-btn:hover {
  background: linear-gradient(135deg, #00e8bb 0%, #00D4AA 100%);
}

.alt-link {
  text-align: center;
  margin-top: 24px;
  color: #7a8ba0;
  font-size: 14px;
}

.alt-link a {
  color: #00D4AA;
  text-decoration: none;
  font-weight: 600;
}

.alt-link a:hover {
  text-decoration: underline;
}

:deep(.el-input__wrapper) {
  background: rgba(255, 255, 255, 0.06) !important;
  border: 1px solid rgba(255, 255, 255, 0.1) !important;
  box-shadow: none !important;
}

:deep(.el-input__wrapper:hover) {
  border-color: rgba(0, 212, 170, 0.4) !important;
}

:deep(.el-input__wrapper.is-focus) {
  border-color: #00D4AA !important;
  box-shadow: 0 0 0 2px rgba(0, 212, 170, 0.15) !important;
}

:deep(.el-input__inner) {
  color: #e0e8f0 !important;
}

:deep(.el-input__inner::placeholder) {
  color: #4a5568 !important;
}

:deep(.el-input__prefix-inner .el-icon) {
  color: #7a8ba0;
}
</style>
