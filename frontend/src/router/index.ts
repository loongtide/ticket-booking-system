import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      name: 'Home',
      component: () => import('@/views/Home.vue')
    },
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/Login.vue')
    },
    {
      path: '/register',
      name: 'Register',
      component: () => import('@/views/Register.vue')
    },
    {
      path: '/event/:id',
      name: 'EventDetail',
      component: () => import('@/views/EventDetail.vue')
    },
    {
      path: '/orders',
      name: 'MyOrders',
      component: () => import('@/views/MyOrders.vue'),
      meta: { requireAuth: true }
    },
    {
      path: '/order/:id',
      name: 'OrderDetail',
      component: () => import('@/views/OrderDetail.vue'),
      meta: { requireAuth: true }
    },
    {
      path: '/profile',
      name: 'Profile',
      component: () => import('@/views/Profile.vue'),
      meta: { requireAuth: true }
    },
    {
      path: '/organizer/create',
      name: 'CreateEvent',
      component: () => import('@/views/CreateEvent.vue'),
      meta: { requireAuth: true, requireAdmin: true }
    },
    {
      path: '/admin/events',
      name: 'EventManagement',
      component: () => import('@/views/EventManagement.vue'),
      meta: { requireAuth: true, requireAdmin: true }
    }
  ]
})

// 路由守卫：需要登录的页面跳转登录
router.beforeEach((to, _from, next) => {
  const token = localStorage.getItem('token')
  if (to.meta.requireAuth && !token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }
  // 管理员权限检查（简单实现：前端判断）
  if (to.meta.requireAdmin) {
    const userStore = useUserStore()
    if (!userStore.isAdmin()) {
      // 尝试获取用户信息
      if (token && !userStore.userInfo) {
        userStore.fetchUserInfo().then(() => {
          if (!userStore.isAdmin()) {
            next('/')
          } else {
            next()
          }
        }).catch(() => next('/login'))
        return
      }
      if (!userStore.isAdmin()) {
        next('/')
        return
      }
    }
  }
  next()
})

export default router
