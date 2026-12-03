<template>
  <div>
    <el-row :gutter="16">
      <el-col :xs="12" :sm="6">
        <div class="stat">
          <div class="label">当前租户</div>
          <div class="value">{{ user.tenantId }}</div>
          <div class="sub">tenant_id 由 JWT 携带</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat">
          <div class="label">当前用户</div>
          <div class="value small">{{ user.username }}</div>
          <div class="sub">userId {{ user.userId }}｜部门 {{ user.deptId ?? '无' }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat">
          <div class="label">角色</div>
          <div class="value small">{{ (user.roles || []).join(' / ') || '无' }}</div>
          <div class="sub">决定权限点与数据范围</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat">
          <div class="label">数据可见范围</div>
          <div class="value small">{{ scopeText }}</div>
          <div class="sub">data_scope = {{ user.dataScope }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :sm="14">
        <el-card shadow="never" class="card">
          <template #header>
            <span class="card-title">当前可看到的用户数据</span>
          </template>

          <div v-loading="loading">
            <div v-if="users.length" class="preview">
              <div class="count">
                <span class="num">{{ users.length }}</span>
                <span class="txt">条记录</span>
              </div>
              <div class="chips">
                <el-tag
                  v-for="u in users"
                  :key="u.id"
                  :type="u.tenantId === user.tenantId ? 'success' : 'danger'"
                  effect="light"
                  size="small"
                >
                  {{ u.username }} · 租户{{ u.tenantId }} · 部门{{ u.deptId ?? '无' }}
                </el-tag>
              </div>
            </div>
            <el-empty v-else description="没有可见数据" :image-size="70" />
          </div>

          <div class="explain">
            同一个接口 <code>GET /users</code>，后端没写任何 where 条件。
            返回的条数由两层过滤决定：<b>租户插件</b>拼的 <code>tenant_id = {{ user.tenantId }}</code>，
            加上 <b>数据权限</b> 的 <code>{{ scopeText }}</code>。
          </div>
        </el-card>
      </el-col>

      <el-col :sm="10">
        <el-card shadow="never" class="card">
          <template #header>
            <span class="card-title">权限点（按钮级）</span>
          </template>
          <div class="perms">
            <el-tag
              v-for="p in user.perms || []"
              :key="p"
              size="small"
              :type="permType(p)"
              effect="plain"
            >
              {{ p }}
            </el-tag>
          </div>
          <div class="explain">
            这些串来自 <code>/auth/me</code> 的 <code>perms</code> 字段，
            前端用 <code>v-if="hasPerm('user:add')"</code> 控制按钮是否渲染；
            真正拦截在后端 <code>@RequirePerm</code>，前端藏起来只是体验，不是安全。
          </div>
        </el-card>

        <el-card shadow="never" class="card" style="margin-top: 16px">
          <template #header>
            <span class="card-title">切换身份试试</span>
          </template>
          <el-alert type="info" :closable="false" show-icon>
            <template #title>
              退出后换账号登录，观察「用户数据条数」和「权限点」的变化：
              <b>admin</b> 全部 → <b>zhangsan</b> 本部门 → <b>lisi</b> 仅自己 →
              <b>wangwu</b> 换租户。
            </template>
          </el-alert>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { auth } from '../store/auth'
import { api } from '../api/request'

const user = computed(() => auth.user || {})
const users = ref([])
const loading = ref(false)

const SCOPE_MAP = { 1: '全部数据', 2: '本部门数据', 3: '本部门及以下', 4: '仅本人数据' }
const scopeText = computed(() => SCOPE_MAP[user.value.dataScope] || '未知')

function permType(p) {
  if (p.endsWith(':delete')) return 'danger'
  if (p.endsWith(':add')) return 'success'
  return 'info'
}

onMounted(async () => {
  loading.value = true
  try {
    users.value = await api.listUsers()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.stat {
  background: #fff; border-radius: 10px; padding: 16px 18px;
  border: 1px solid #e9edf2;
}
.label { font-size: 12px; color: #8b949e; }
.value { font-size: 26px; font-weight: 600; margin: 6px 0 4px; color: #16233a; }
.value.small { font-size: 16px; line-height: 1.5; }
.sub { font-size: 11px; color: #a3adb9; }

.card { border-radius: 10px; border-color: #e9edf2; }
.card-title { font-size: 14px; font-weight: 600; }

.preview { display: flex; gap: 20px; align-items: flex-start; }
.count { display: flex; flex-direction: column; align-items: center; min-width: 78px; }
.num { font-size: 34px; font-weight: 700; color: #409eff; line-height: 1.1; }
.txt { font-size: 11px; color: #8b949e; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; padding-top: 6px; }

.perms { display: flex; flex-wrap: wrap; gap: 6px; min-height: 28px; }

.explain {
  margin-top: 16px; padding: 12px 14px; background: #f7f9fc;
  border-left: 3px solid #cfe3ff; border-radius: 4px;
  font-size: 12px; color: #5b6b7c; line-height: 1.8;
}
.explain code {
  background: #eef2f7; padding: 1px 5px; border-radius: 3px;
  font-family: Consolas, monospace; color: #c7254e; font-size: 11px;
}
</style>
