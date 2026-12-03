<template>
  <div>
    <el-card shadow="never" class="card">
      <template #header>
        <div class="head">
          <div class="title">
            用户管理
            <el-tag size="small" type="info" effect="plain">租户 {{ user.tenantId }}</el-tag>
            <el-tag size="small" type="warning" effect="plain">{{ scopeText }}</el-tag>
          </div>
          <div class="ops">
            <el-input
              v-model="keyword"
              placeholder="按用户名 / 昵称过滤"
              size="small"
              clearable
              style="width: 200px"
            >
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-button size="small" @click="load" :loading="loading">刷新</el-button>
            <!-- 按钮级权限：没有 user:add 就不渲染 -->
            <el-button
              v-if="auth.hasPerm('user:add')"
              type="primary"
              size="small"
              @click="openCreate"
            >
              新增用户
            </el-button>
            <el-tooltip
              v-else
              content="当前角色没有 user:add 权限，按钮不渲染"
              placement="top"
            >
              <el-button size="small" disabled>新增用户</el-button>
            </el-tooltip>
          </div>
        </div>
      </template>

      <el-table :data="filtered" v-loading="loading" stripe style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="用户名" min-width="140" />
        <el-table-column prop="nickname" label="昵称" min-width="120" />
        <el-table-column label="租户" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="row.tenantId === user.tenantId ? 'success' : 'danger'">
              {{ row.tenantId }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="部门" width="100">
          <template #default="{ row }">{{ row.deptId ?? '—' }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" min-width="170">
          <template #default="{ row }">{{ (row.createdAt || '').replace('T', ' ') }}</template>
        </el-table-column>

        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="auth.hasPerm('user:delete')"
              link
              type="danger"
              size="small"
              @click="remove(row)"
            >
              删除
            </el-button>
            <el-tooltip v-else content="无 user:delete 权限" placement="top">
              <span class="no-perm">删除</span>
            </el-tooltip>
          </template>
        </el-table-column>
      </el-table>

      <div class="foot">
        共 {{ filtered.length }} 条。表里只会出现租户 {{ user.tenantId }} 的数据，
        且受「{{ scopeText }}」限制 —— 这不是前端过滤，是后端只给了这些。
      </div>
    </el-card>

    <!-- 新增 / 编辑 -->
    <el-dialog v-model="dialog" :title="form.id ? '编辑用户' : '新增用户'" width="440px">
      <el-form :model="form" label-width="72px">
        <el-form-item label="用户名">
          <el-input v-model="form.username" :disabled="!!form.id" placeholder="租户内唯一" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" placeholder="不填则不修改" />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" />
        </el-form-item>
        <el-form-item label="部门ID">
          <el-input-number v-model="form.deptId" :min="0" :controls="false" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/request'
import { auth } from '../store/auth'

const user = computed(() => auth.user || {})
const rows = ref([])
const loading = ref(false)
const keyword = ref('')
const dialog = ref(false)
const saving = ref(false)

const form = reactive({ id: null, username: '', password: '', nickname: '', deptId: 1 })

const SCOPE_MAP = { 1: '全部数据', 2: '本部门数据', 3: '本部门及以下', 4: '仅本人数据' }
const scopeText = computed(() => SCOPE_MAP[user.value.dataScope] || '未知')

const filtered = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return rows.value
  return rows.value.filter(
    (u) =>
      (u.username || '').toLowerCase().includes(k) ||
      (u.nickname || '').toLowerCase().includes(k)
  )
})

async function load() {
  loading.value = true
  try {
    rows.value = await api.listUsers()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, username: '', password: '123456', nickname: '', deptId: 1 })
  dialog.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    username: row.username,
    password: '',
    nickname: row.nickname,
    deptId: row.deptId ?? 0
  })
  dialog.value = true
}

async function save() {
  if (!form.username) {
    ElMessage.warning('用户名必填')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      const payload = { id: form.id, nickname: form.nickname, deptId: form.deptId }
      if (form.password) payload.password = form.password
      await api.updateUser(payload)
      ElMessage.success('已更新')
    } else {
      await api.createUser({
        username: form.username,
        password: form.password || '123456',
        nickname: form.nickname,
        deptId: form.deptId
      })
      ElMessage.success('已新增，tenant_id 由插件自动补')
    }
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除用户 ${row.username}？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  await api.deleteUser(row.id)
  ElMessage.success('已删除，缓存同步失效')
  load()
}

onMounted(load)
</script>

<style scoped>
.card { border-radius: 10px; border-color: #e9edf2; }
.head { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 10px; }
.title { font-size: 14px; font-weight: 600; display: flex; align-items: center; gap: 8px; }
.ops { display: flex; gap: 8px; align-items: center; }
.foot {
  margin-top: 14px; font-size: 12px; color: #8b949e;
  padding-top: 12px; border-top: 1px dashed #eef1f4; line-height: 1.7;
}
.no-perm { color: #c8ced6; font-size: 12px; cursor: not-allowed; }
</style>
