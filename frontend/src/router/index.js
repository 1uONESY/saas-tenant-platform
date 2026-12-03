import { createRouter, createWebHistory } from 'vue-router'
import { auth } from '../store/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/Login.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '概览' } },
      { path: 'system/user', name: 'user', component: () => import('../views/UserList.vue'), meta: { title: '用户管理' } },
      { path: 'system/dept', name: 'dept', component: () => import('../views/Placeholder.vue'), meta: { title: '部门管理' } },
      { path: 'system/role', name: 'role', component: () => import('../views/Placeholder.vue'), meta: { title: '角色管理' } },
      { path: 'report/view', name: 'report', component: () => import('../views/Placeholder.vue'), meta: { title: '报表查看' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  if (!to.meta.public && !auth.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && auth.token) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
