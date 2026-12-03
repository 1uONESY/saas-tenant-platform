<template>
  <el-card shadow="never" class="card">
    <el-result
      icon="info"
      :title="title"
      sub-title="该菜单仅用于演示「后端返回菜单树 + 前端动态渲染」，后端暂未实现对应接口。"
    >
      <template #extra>
        <div class="box">
          <p>
            这条菜单能出现在你左侧，是因为你的角色在 <code>sys_role_menu</code> 里关联了它，
            <code>/auth/me</code> 把它返回给了前端。
          </p>
          <p>
            换成 <b>lisi</b>（普通员工）登录，这个菜单就会消失 ——
            菜单的可见性完全由后端数据驱动，前端没有硬编码任何菜单项。
          </p>
        </div>
        <el-button type="primary" plain @click="$router.push('/dashboard')">回到概览</el-button>
      </template>
    </el-result>
  </el-card>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => route.meta.title || '占位页面')
</script>

<style scoped>
.card { border-radius: 10px; border-color: #e9edf2; min-height: 60vh; }
.box {
  max-width: 560px; margin: 0 auto 20px; text-align: left;
  font-size: 13px; color: #5b6b7c; line-height: 1.9;
}
code {
  background: #eef2f7; padding: 1px 5px; border-radius: 3px;
  font-family: Consolas, monospace; color: #c7254e; font-size: 12px;
}
</style>
