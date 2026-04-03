<template>
  <div class="login-card">
    <div class="login-header">
      <h1 class="login-title">欢迎回来</h1>
      <p class="login-subtitle">登录家长控制中心，守护孩子健康成长</p>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" @submit.prevent="handleLogin">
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
          placeholder="密码"
          size="large"
          show-password
          :prefix-icon="Lock"
          autocomplete="current-password"
        />
      </el-form-item>

      <el-button
        type="primary"
        size="large"
        class="submit-btn"
        :loading="loading"
        native-type="submit"
      >
        登录
      </el-button>
    </el-form>

    <p class="alt-link">
      还没有账号？
      <RouterLink to="/register">立即注册</RouterLink>
    </p>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Message, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({ email: '', password: '' })

const rules: FormRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, message: '密码至少 8 位', trigger: 'blur' },
  ],
}

async function handleLogin(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await authStore.login(form)
    const raw = route.query.redirect
    const redirect = (Array.isArray(raw) ? raw[0] : raw) || '/dashboard'
    await router.push(redirect)
  } catch {
    ElMessage.error('邮箱或密码错误，请重试')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-card {
  width: 420px;
  background: rgba(255, 255, 255, 0.04);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.08);
  border-radius: 20px;
  padding: 48px 44px;
  box-shadow: 0 24px 64px rgba(0, 0, 0, 0.4);
}

.login-header {
  margin-bottom: 36px;
}

.login-title {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 700;
  color: #fff;
}

.login-subtitle {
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
