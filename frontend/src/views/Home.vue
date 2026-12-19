<template>
  <div>
    <el-card shadow="never">
      <h2 class="welcome">欢迎，{{ user?.nickname || user?.username }}</h2>
      <p class="desc">
        作品二「workorder-flow」：工单流转系统，展示状态机、条件更新/乐观锁、创建幂等和超时自动关闭。
        当前角色：<el-tag>{{ user?.role }}</el-tag>
      </p>

      <el-row :gutter="16" v-loading="loading">
        <el-col :span="4" v-for="item in cards" :key="item.key" style="margin-bottom: 12px">
          <el-card shadow="hover" class="stat-card">
            <div class="stat-num">{{ stats[item.key] ?? 0 }}</div>
            <div class="stat-label">{{ item.label }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-alert type="info" :closable="false" show-icon style="margin-top: 8px">
        <template #title>
          试一下：新建工单后不改它，到超时时间（可填 1 分钟）系统会自动关闭；
          同一张工单的「接单/解决/关闭」只能按合法顺序走，非法流转会被拒绝。
        </template>
      </el-alert>

      <div style="margin-top: 16px">
        <el-button type="primary" @click="router.push('/orders')">进入工单管理</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { auth } from '../store/auth'
import { getOrderStats } from '../api/order'

const router = useRouter()
const user = computed(() => auth.user)
const stats = reactive({})
const loading = ref(false)

const cards = [
  { key: 'PENDING', label: '待处理' },
  { key: 'PROCESSING', label: '处理中' },
  { key: 'RESOLVED', label: '已解决' },
  { key: 'CLOSED', label: '已关闭' },
  { key: 'TOTAL', label: '工单总数' }
]

async function load() {
  loading.value = true
  try {
    Object.assign(stats, await getOrderStats() || {})
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.welcome {
  margin: 0 0 8px;
}

.desc {
  margin: 0 0 16px;
  color: #606266;
}

.stat-card {
  text-align: center;
}

.stat-num {
  font-size: 26px;
  font-weight: 600;
  color: #409eff;
}

.stat-label {
  margin-top: 4px;
  color: #909399;
  font-size: 13px;
}
</style>
