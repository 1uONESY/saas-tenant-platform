<template>
  <div class="login-page">
    <!-- 左侧品牌区 -->
    <div class="brand">
      <div class="brand-inner">
        <div class="logo">🏢</div>
        <h1>SaaS 多租户隔离平台</h1>
        <p class="tagline">一套代码，多个租户，数据互不可见</p>

        <div class="points">
          <div class="point">
            <span class="idx">01</span>
            <div>
              <b>租户隔离</b>
              <p>SQL 自动追加 tenant_id，业务代码零侵入</p>
            </div>
          </div>
          <div class="point">
            <span class="idx">02</span>
            <div>
              <b>数据权限</b>
              <p>同租户内按部门与角色控制可见范围</p>
            </div>
          </div>
          <div class="point">
            <span class="idx">03</span>
            <div>
              <b>缓存隔离</b>
              <p>Redis key 强制带租户前缀</p>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 右侧登录区 -->
    <div class="panel">
      <div class="form-box">
        <h2>登录</h2>
        <p class="hint">用户名为租户内唯一，请选择所属租户</p>

        <el-form :model="form" @submit.prevent>
          <el-form-item label="租户">
            <el-select v-model="form.tenantCode" style="width: 100%">
              <el-option label="tenant_a · 租户A" value="tenant_a" />
              <el-option label="tenant_b · 租户B" value="tenant_b" />
            </el-select>
          </el-form-item>

          <el-form-item label="用户名">
            <el-input v-model="form.username" placeholder="admin" @keyup.enter="submit" />
          </el-form-item>

          <el-form-item label="密码">
            <el-input v-model="form.password" type="password" show-password @keyup.enter="submit" />
          </el-form-item>

          <el-button type="primary" :loading="loading" style="width: 100%" @click="submit">
            登 录
          </el-button>
        </el-form>

        <div class="quick">
          <p class="quick-title">快捷登录（密码均为 123456）</p>
          <div class="quick-list">
            <div v-for="acc in accounts" :key="acc.username" class="acc" @click="quickLogin(acc)">
              <b>{{ acc.username }}</b>
              <span>{{ acc.desc }}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api/request'
import { auth } from '../store/auth'

const router = useRouter()
const route = useRoute()

const form = reactive({ tenantCode: 'tenant_a', username: 'admin', password: '123456' })
const loading = ref(false)

const accounts = [
  { tenantCode: 'tenant_a', username: 'admin', desc: '超管 · 全部数据' },
  { tenantCode: 'tenant_a', username: 'zhangsan', desc: '部门管理员 · 本部门' },
  { tenantCode: 'tenant_a', username: 'lisi', desc: '普通员工 · 仅本人' },
  { tenantCode: 'tenant_b', username: 'wangwu', desc: '租户B · 全部数据' }
]

function quickLogin(acc) {
  form.tenantCode = acc.tenantCode
  form.username = acc.username
  form.password = '123456'
  submit()
}

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请填写用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await api.login({
      tenantCode: form.tenantCode,
      username: form.username,
      password: form.password
    })
    auth.setToken(res.token)
    const me = await api.me()
    auth.setUser(me)
    ElMessage.success(`欢迎，${me.username}（租户 ${me.tenantId}）`)
    router.replace(route.query.redirect || '/dashboard')
  } catch (e) {
    // 错误提示由拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { display: flex; height: 100vh; }

.brand {
  flex: 1;
  background: linear-gradient(150deg, #1e3a5f 0%, #16324f 45%, #0f2438 100%);
  color: #fff;
  position: relative;
  overflow: hidden;
}
.brand::after {
  content: '';
  position: absolute;
  width: 520px; height: 520px;
  right: -160px; bottom: -180px;
  background: radial-gradient(circle, rgba(64,158,255,.28), transparent 65%);
}
.brand-inner { position: relative; z-index: 1; padding: 64px 56px; max-width: 560px; }
.logo { font-size: 40px; margin-bottom: 18px; }
.brand h1 { font-size: 27px; margin: 0 0 10px; letter-spacing: .5px; }
.tagline { color: #9fb6cc; font-size: 14px; margin: 0 0 44px; }

.points { display: flex; flex-direction: column; gap: 22px; }
.point { display: flex; gap: 14px; align-items: flex-start; }
.idx {
  font-size: 12px; color: #6ea8dc; font-weight: 700;
  border: 1px solid rgba(110,168,220,.4);
  border-radius: 4px; padding: 2px 6px; margin-top: 2px;
}
.point b { font-size: 15px; }
.point p { margin: 4px 0 0; font-size: 13px; color: #93aabd; }

.panel {
  width: 460px; background: #fff;
  display: flex; align-items: center; justify-content: center;
  box-shadow: -8px 0 32px rgba(15,36,56,.06);
}
.form-box { width: 100%; padding: 0 48px; }
.form-box h2 { margin: 0 0 6px; font-size: 22px; }
.hint { color: #8b949e; font-size: 12px; margin: 0 0 26px; }

.quick { margin-top: 30px; border-top: 1px dashed #e3e5e8; padding-top: 18px; }
.quick-title { font-size: 12px; color: #8b949e; margin: 0 0 10px; }
.quick-list { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.acc {
  border: 1px solid #e3e5e8; border-radius: 8px;
  padding: 8px 10px; cursor: pointer; transition: all .15s;
  display: flex; flex-direction: column; gap: 2px;
}
.acc:hover { border-color: #409eff; background: #f2f8ff; }
.acc b { font-size: 13px; }
.acc span { font-size: 11px; color: #8b949e; }

@media (max-width: 860px) {
  .brand { display: none; }
  .panel { width: 100%; }
  .form-box { padding: 0 28px; }
}
</style>
