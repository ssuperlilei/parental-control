import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      component: () => import('@/layouts/AuthLayout.vue'),
      meta: { requiresAuth: false },
      children: [
        {
          path: '',
          name: 'Login',
          component: () => import('@/pages/auth/LoginPage.vue'),
          meta: { requiresAuth: false, title: '登录' },
        },
      ],
    },
    {
      path: '/register',
      component: () => import('@/layouts/AuthLayout.vue'),
      meta: { requiresAuth: false },
      children: [
        {
          path: '',
          name: 'Register',
          component: () => import('@/pages/auth/RegisterPage.vue'),
          meta: { requiresAuth: false, title: '注册' },
        },
      ],
    },
    {
      path: '/',
      component: () => import('@/layouts/MainLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          redirect: '/dashboard',
        },
        {
          path: 'dashboard',
          name: 'Dashboard',
          component: () => import('@/pages/dashboard/DashboardPage.vue'),
          meta: { requiresAuth: true, title: '仪表盘' },
        },
        {
          path: 'devices',
          name: 'Devices',
          component: () => import('@/pages/devices/DevicesPage.vue'),
          meta: { requiresAuth: true, title: '设备管理' },
        },
        {
          path: 'devices/:id',
          name: 'DeviceDetail',
          component: () => import('@/pages/devices/DeviceDetailPage.vue'),
          meta: { requiresAuth: true, title: '设备详情' },
        },
        {
          path: 'app-usage',
          name: 'AppUsage',
          component: () => import('@/pages/app-usage/AppUsagePage.vue'),
          meta: { requiresAuth: true, title: '应用使用' },
        },
        {
          path: 'history',
          name: 'BrowseHistory',
          component: () => import('@/pages/history/BrowseHistoryPage.vue'),
          meta: { requiresAuth: true, title: '浏览记录' },
        },
        {
          path: 'location',
          name: 'Location',
          component: () => import('@/pages/location/LocationPage.vue'),
          meta: { requiresAuth: true, title: '位置追踪' },
        },
        {
          path: 'rules',
          name: 'Rules',
          component: () => import('@/pages/rules/RulesPage.vue'),
          meta: { requiresAuth: true, title: '规则设置' },
        },
        {
          path: 'screenshots',
          name: 'Screenshots',
          component: () => import('@/pages/screenshots/ScreenshotsPage.vue'),
          meta: { requiresAuth: true, title: '截图查看' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/',
    },
  ],
})

router.beforeEach((to, _from, next) => {
  const authStore = useAuthStore()
  const requiresAuth = to.meta.requiresAuth !== false

  if (requiresAuth && !authStore.isLoggedIn) {
    next({ name: 'Login', query: { redirect: to.fullPath } })
    return
  }

  if (!requiresAuth && authStore.isLoggedIn && (to.name === 'Login' || to.name === 'Register')) {
    next({ name: 'Dashboard' })
    return
  }

  next()
})

export default router
