<template>
  <div class="page-card">
    <div class="toolbar">
      <el-form :inline="true" :model="query">
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="(text, key) in STATUS_TEXT" :key="key" :label="text" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="query.priority" placeholder="全部" clearable style="width: 100px">
            <el-option v-for="(text, key) in PRIORITY_TEXT" :key="key" :label="text" :value="key" />
          </el-select>
        </el-form-item>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" placeholder="工单号 / 标题" clearable @keyup.enter="onSearch" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="onSearch">查询</el-button>
          <el-button @click="onReset">重置</el-button>
        </el-form-item>
      </el-form>
      <el-button v-if="auth.canWrite()" type="primary" @click="openCreate">新建工单</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="orderNo" label="工单号" width="190" />
      <el-table-column prop="title" label="标题" min-width="160" show-overflow-tooltip />
      <el-table-column label="优先级" width="80">
        <template #default="{ row }">
          <el-tag :type="PRIORITY_TAG[row.priority]" size="small">{{ PRIORITY_TEXT[row.priority] || row.priority }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="STATUS_TAG[row.status]" size="small">{{ STATUS_TEXT[row.status] || row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdByName" label="创建人" width="100" />
      <el-table-column label="超时时间" width="165">
        <template #default="{ row }">{{ formatTime(row.timeoutAt) }}</template>
      </el-table-column>
      <el-table-column prop="version" label="版本" width="60" />
      <el-table-column label="创建时间" width="165">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="330" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button
            v-if="auth.canWrite() && ['PENDING', 'PROCESSING'].includes(row.status)"
            link
            type="primary"
            @click="openEdit(row)"
          >
            编辑
          </el-button>
          <el-button v-if="auth.canWrite() && row.status === 'PENDING'" link type="success" @click="onStart(row)">
            接单
          </el-button>
          <el-button v-if="auth.canWrite() && row.status === 'PROCESSING'" link type="success" @click="onResolve(row)">
            解决
          </el-button>
          <el-button v-if="auth.canWrite() && row.status !== 'CLOSED'" link type="warning" @click="onClose(row)">
            关闭
          </el-button>
          <el-popconfirm v-if="auth.canDelete() && row.status === 'CLOSED'" title="确定删除该工单吗？" @confirm="onDelete(row)">
            <template #reference>
              <el-button link type="danger">删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @size-change="load"
        @current-change="load"
      />
    </div>

    <!-- 新建 / 编辑 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" placeholder="必填" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="问题描述（可空）" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="form.priority" style="width: 100%">
            <el-option label="低" value="LOW" />
            <el-option label="中" value="MEDIUM" />
            <el-option label="高" value="HIGH" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!form.id" label="超时(分钟)">
          <el-input-number v-model="form.timeoutMinutes" :min="1" :max="10080" />
          <span class="hint">默认 120；填 1 可以用来看超时自动关闭</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="工单详情" width="720px" destroy-on-close>
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="工单号">{{ detail.order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="STATUS_TAG[detail.order.status]">{{ STATUS_TEXT[detail.order.status] }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="标题" :span="2">{{ detail.order.title }}</el-descriptions-item>
          <el-descriptions-item label="描述" :span="2">{{ detail.order.content || '-' }}</el-descriptions-item>
          <el-descriptions-item label="优先级">{{ PRIORITY_TEXT[detail.order.priority] }}</el-descriptions-item>
          <el-descriptions-item label="版本号">{{ detail.order.version }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.order.createdByName }}</el-descriptions-item>
          <el-descriptions-item label="超时时间">{{ formatTime(detail.order.timeoutAt) }}</el-descriptions-item>
          <el-descriptions-item label="解决时间">{{ formatTime(detail.order.resolvedAt) }}</el-descriptions-item>
          <el-descriptions-item label="关闭时间">{{ formatTime(detail.order.closedAt) }}</el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 16px 0 8px">流转记录</h4>
        <el-timeline>
          <el-timeline-item
            v-for="log in detail.logs"
            :key="log.id"
            :timestamp="formatTime(log.createdAt)"
            placement="top"
          >
            <div>
              <b>{{ ACTION_TEXT[log.action] || log.action }}</b>
              <span v-if="log.fromStatus">：{{ STATUS_TEXT[log.fromStatus] }} → </span>
              <span v-else>：</span>
              <span>{{ STATUS_TEXT[log.toStatus] || log.toStatus }}</span>
              <span class="operator">（{{ log.operatorName }}）</span>
            </div>
            <div v-if="log.remark" class="remark">{{ log.remark }}</div>
          </el-timeline-item>
        </el-timeline>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { auth } from '../store/auth'
import {
  STATUS_TEXT,
  STATUS_TAG,
  PRIORITY_TEXT,
  PRIORITY_TAG,
  formatTime
} from '../utils/format'
import {
  pageOrders,
  getOrderDetail,
  createOrder,
  updateOrder,
  startOrder,
  resolveOrder,
  closeOrder,
  deleteOrder
} from '../api/order'

const ACTION_TEXT = {
  CREATE: '创建',
  UPDATE: '修改',
  START: '接单',
  RESOLVE: '解决',
  CLOSE: '关闭',
  TIMEOUT: '超时关闭'
}

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, status: undefined, priority: undefined, keyword: '' })

const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  title: '',
  content: '',
  priority: 'MEDIUM',
  timeoutMinutes: 120
})

const detailVisible = ref(false)
const detail = ref(null)

// 同一次「新建」使用同一个 requestId；重复点击不会建出两张工单
let currentRequestId = ''

const dialogTitle = computed(() => (form.id ? '编辑工单' : '新建工单'))
const rules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }]
}

function newRequestId() {
  if (window.crypto?.randomUUID) {
    return window.crypto.randomUUID()
  }
  return 'req-' + Date.now() + '-' + Math.random().toString(36).slice(2, 10)
}

async function load() {
  loading.value = true
  try {
    const page = await pageOrders({ ...query })
    rows.value = page.records || []
    total.value = Number(page.total || 0)
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.pageNum = 1
  load()
}

function onReset() {
  query.status = undefined
  query.priority = undefined
  query.keyword = ''
  query.pageNum = 1
  load()
}

function openCreate() {
  Object.assign(form, { id: null, title: '', content: '', priority: 'MEDIUM', timeoutMinutes: 120 })
  currentRequestId = newRequestId()
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id,
    title: row.title,
    content: row.content || '',
    priority: row.priority,
    timeoutMinutes: 120
  })
  dialogVisible.value = true
}

async function onSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await updateOrder(form.id, {
        title: form.title,
        content: form.content,
        priority: form.priority
      })
      ElMessage.success('修改成功')
    } else {
      // 重复提交时复用 currentRequestId，后端保证幂等
      await createOrder(
        {
          title: form.title,
          content: form.content,
          priority: form.priority,
          timeoutMinutes: form.timeoutMinutes
        },
        currentRequestId
      )
      ElMessage.success('创建成功')
      currentRequestId = newRequestId()
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function askRemark(title) {
  const result = await ElMessageBox.prompt(title, title, {
    inputPlaceholder: '处理说明（可留空）',
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    inputValidator: (value) => (value || '').length <= 255 || '最多 255 字'
  }).catch(() => null)
  return result ? result.value || '' : null
}

async function onStart(row) {
  await startOrder(row.id)
  ElMessage.success('已接单')
  await load()
}

async function onResolve(row) {
  const remark = await askRemark('解决说明（可留空）')
  if (remark === null) {
    return
  }
  await resolveOrder(row.id, remark)
  ElMessage.success('已标记为解决')
  await load()
}

async function onClose(row) {
  const remark = await askRemark('关闭原因（可留空）')
  if (remark === null) {
    return
  }
  await closeOrder(row.id, remark)
  ElMessage.success('已关闭')
  await load()
}

async function onDelete(row) {
  await deleteOrder(row.id)
  ElMessage.success('删除成功')
  await load()
}

async function openDetail(row) {
  detail.value = await getOrderDetail(row.id)
  detailVisible.value = true
}

onMounted(load)
</script>

<style scoped>
.hint {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}

.operator {
  color: #909399;
  font-size: 13px;
}

.remark {
  margin-top: 4px;
  color: #606266;
  font-size: 13px;
}
</style>
