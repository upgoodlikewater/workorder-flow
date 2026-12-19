<template>
  <el-container class="layout">
    <el-aside width="200px" class="sidebar">
      <div class="logo">workorder-flow</div>
      <el-menu
        :default-active="route.path"
        router
        background-color="#1f2d3d"
        text-color="#bfcbd9"
        active-text-color="#409eff"
      >
        <el-menu-item index="/home">
          <el-icon><DataBoard /></el-icon>
          <template #title>首页</template>
        </el-menu-item>
        <el-menu-item index="/orders">
          <el-icon><Tickets /></el-icon>
          <template #title>工单管理</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-title">{{ route.meta.title || '' }}</div>
        <el-dropdown @command="onCommand">
          <span class="user">
            {{ nickname }}
            <el-tag size="small" style="margin-left: 6px">{{ role }}</el-tag>
            <el-icon style="margin-left: 4px"><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { auth } from '../store/auth'
import { logout } from '../api/auth'

const route = useRoute()
const router = useRouter()

const nickname = computed(() => auth.user?.nickname || auth.user?.username || '未登录')
const role = computed(() => auth.user?.role || '')

async function onCommand(command) {
  if (command !== 'logout') {
    return
  }
  try {
    await logout()
  } catch (e) {
    // token 失效也要清本地
  }
  auth.clear()
  ElMessage.success('已退出登录')
  router.push('/login')
}
</script>

<style scoped>
.layout {
  height: 100%;
}

.sidebar {
  background: #1f2d3d;
  color: #fff;
}

.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  font-size: 16px;
  font-weight: 600;
  color: #fff;
  border-bottom: 1px solid #2c3e50;
}

.sidebar .el-menu {
  border-right: none;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  height: 56px;
}

.header-title {
  font-size: 16px;
  font-weight: 500;
}

.user {
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  color: #303133;
}

.main {
  padding: 16px;
  overflow: auto;
}
</style>
