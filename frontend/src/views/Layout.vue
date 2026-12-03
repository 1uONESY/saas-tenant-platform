<template>
  <el-container class="layout">
    <!-- 侧边栏 -->
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="logo-area" @click="$router.push('/dashboard')">
        <span class="mark">🏢</span>
        <span v-show="!collapsed" class="name">多租户平台</span>
      </div>

      <el-menu
        :default-active="route.path"
        :collapse="collapsed"
        :collapse-transition="false"
        router
        class="menu"
        background-color="#16233a"
        text-color="#a8b6c9"
        active-text-color="#ffffff"
      >
        <!-- 固定入口 -->
        <el-menu-item index="/dashboard">
          <el-icon><DataLine /></el-icon>
          <template #title>概览</template>
        </el-menu-item>

        <!-- 后端返回的动态菜单 -->
        <template v-for="menu in menus" :key="menu.id">
          <el-sub-menu v-if="menu.children && menu.children.length" :index="'m' + menu.id">
            <template #title>
              <el-icon><Folder /></el-icon>
              <span>{{ menu.name }}</span>
            </template>
            <el-menu-item
              v-for="child in menu.children.filter(c => c.type !== 3)"
              :key="child.id"
              :index="child.path || ('/m' + child.id)"
            >
              {{ child.name }}
            </el-menu-item>
          </el-sub-menu>

          <el-menu-item
            v-else-if="menu.type !== 3 && menu.path"
            :index="menu.path"
          >
            <el-icon><Document /></el-icon>
            <template #title>{{ menu.name }}</template>
          </el-menu-item>
        </template>
      </el-menu>

      <div v-show="!collapsed" class="aside-foot">
        <div class="tenant-badge">租户 {{ user.tenantId }}</div>
        <div class="scope-text">{{ scopeText }}</div>
      </div>
    </el-aside>

    <el-container>
      <!-- 顶栏 -->
      <el-header class="header">
        <div class="left">
          <el-icon class="toggle" @click="collapsed = !collapsed">
            <component :is="collapsed ? 'Expand' : 'Fold'" />
          </el-icon>
          <span class="page-title">{{ route.meta.title || '' }}</span>
        </div>

        <div class="right">
          <el-tag size="small" type="info" effect="plain">租户 {{ user.tenantId }}</el-tag>
          <el-tag v-for="r in user.roles" :key="r" size="small" effect="plain">{{ r }}</el-tag>
          <el-dropdown @command="onCommand">
            <span class="user">
              <el-avatar :size="28" class="avatar">{{ (user.username || '?')[0].toUpperCase() }}</el-avatar>
              <span class="uname">{{ user.username }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">当前身份详情</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-if="ready" />
        <div v-else class="loading">
          <el-skeleton :rows="6" animated />
        </div>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { auth } from '../store/auth'
import { api } from '../api/request'

const route = useRoute()
const router = useRouter()

const collapsed = ref(false)
const ready = ref(false)

const user = computed(() => auth.user || {})
const menus = computed(() => auth.user?.menus || [])

const SCOPE_MAP = {
  1: '全部数据',
  2: '本部门数据',
  3: '本部门及以下',
  4: '仅本人数据'
}
const scopeText = computed(() => SCOPE_MAP[user.value.dataScope] || '未知范围')

onMounted(async () => {
  // 刷新页面后内存状态没了，用 token 重新拉一次身份
  if (!auth.user && auth.token) {
    try {
      auth.setUser(await api.me())
    } catch (e) {
      auth.reset()
      router.replace('/login')
      return
    }
  }
  ready.value = true
})

function onCommand(cmd) {
  if (cmd === 'logout') {
    auth.reset()
    ElMessage.success('已退出登录')
    router.replace('/login')
  } else if (cmd === 'profile') {
    ElMessageBoxProfile()
  }
}

function ElMessageBoxProfile() {
  const u = auth.user || {}
  ElMessage({
    message: `用户：${u.username}｜租户：${u.tenantId}｜部门：${u.deptId ?? '无'}｜范围：${scopeText.value}`,
    duration: 4000
  })
}
</script>

<style scoped>
.layout { height: 100vh; }

.aside {
  background: #16233a;
  transition: width .2s;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.logo-area {
  height: 56px; display: flex; align-items: center; gap: 10px;
  padding: 0 18px; cursor: pointer; border-bottom: 1px solid rgba(255,255,255,.06);
}
.mark { font-size: 20px; }
.name { color: #e6edf5; font-size: 14px; font-weight: 600; white-space: nowrap; }

.menu { border-right: none; flex: 1; overflow-y: auto; }
.menu :deep(.el-menu-item.is-active) { background: #2b4a75; }
.menu :deep(.el-menu-item:hover), .menu :deep(.el-sub-menu__title:hover) { background: #1e2f4a; }

.aside-foot {
  padding: 12px 16px; border-top: 1px solid rgba(255,255,255,.06);
}
.tenant-badge {
  display: inline-block; font-size: 11px;
  color: #7fb2e5; border: 1px solid rgba(127,178,229,.35);
  padding: 1px 7px; border-radius: 99px;
}
.scope-text { color: #6b7f95; font-size: 11px; margin-top: 6px; }

.header {
  height: 56px; background: #fff; border-bottom: 1px solid #e9edf2;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 20px;
}
.left { display: flex; align-items: center; gap: 14px; }
.toggle { cursor: pointer; font-size: 18px; color: #5b6b7c; }
.page-title { font-size: 15px; font-weight: 500; }

.right { display: flex; align-items: center; gap: 10px; }
.user { display: flex; align-items: center; gap: 8px; cursor: pointer; margin-left: 6px; }
.avatar { background: #409eff; color: #fff; font-size: 13px; }
.uname { font-size: 13px; color: #303133; }

.main { padding: 20px; background: #f4f6f9; }
.loading { max-width: 800px; }
</style>
