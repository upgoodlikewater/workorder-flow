import { createRouter, createWebHashHistory } from 'vue-router'
import { auth } from '../store/auth'
import { getMe } from '../api/auth'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    path: '/',
    component: () => import('../layout/Layout.vue'),
    redirect: '/home',
    children: [
      { path: 'home', name: 'Home', component: () => import('../views/Home.vue'), meta: { title: '首页' } },
      { path: 'orders', name: 'Orders', component: () => import('../views/OrderList.vue'), meta: { title: '工单管理' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/home' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach(async (to) => {
  if (to.meta.public) {
    return true
  }
  if (!auth.token) {
    return '/login'
  }
  if (!auth.user) {
    try {
      auth.setUser(await getMe())
    } catch (e) {
      auth.clear()
      return '/login'
    }
  }
  return true
})

export default router
