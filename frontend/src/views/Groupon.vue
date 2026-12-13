<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>团购核销</h2>
        <p>美团 / 抖音团购券核销与撤销，核销后自动计入营业日报</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="padding: 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0; flex-wrap: wrap">
        <el-input v-model="verifyForm.voucherCode" placeholder="扫描或输入券码" clearable style="width: 240px" @keyup.enter="verify" />
        <el-select v-model="verifyForm.platform" style="width: 120px">
          <el-option label="美团" value="MEITUAN" />
          <el-option label="抖音" value="DOUYIN" />
          <el-option label="其他" value="OTHER" />
        </el-select>
        <el-input v-model="verifyForm.voucherName" placeholder="券名称（可选）" style="width: 180px" />
        <el-input-number v-model="verifyForm.faceAmount" :min="0" :precision="2" :controls="false" placeholder="面额" style="width: 130px" />
        <el-button type="primary" :icon="Check" :loading="verifying" @click="verify">核销</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar" style="padding: 12px 16px 0">
        <el-radio-group v-model="status" @change="search">
          <el-radio-button :value="-1">全部</el-radio-button>
          <el-radio-button :value="0">待核销</el-radio-button>
          <el-radio-button :value="1">已核销</el-radio-button>
          <el-radio-button :value="2">已撤销</el-radio-button>
        </el-radio-group>
        <div class="spacer" />
        <el-tag effect="plain" type="success">今日已核销 {{ verifiedAmount }} 元</el-tag>
      </div>
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column label="平台" width="90">
            <template #default="{ row }">{{ platformName(row.platform) }}</template>
          </el-table-column>
          <el-table-column prop="voucher_code" label="券码" min-width="180" />
          <el-table-column prop="voucher_name" label="券名称" min-width="140" />
          <el-table-column label="面额" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.face_amount) }}</template>
          </el-table-column>
          <el-table-column label="核销金额" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.verify_amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ statusName(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="business_date" label="营业日" width="120" />
          <el-table-column prop="verify_at" label="核销时间" width="170" />
          <el-table-column prop="reverse_reason" label="撤销原因" min-width="140" show-overflow-tooltip />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="Number(row.status) === 1" link type="danger" @click="reverse(row)">撤销</el-button>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无核销记录" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Check, Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const status = ref(-1)
const loading = ref(false)
const verifying = ref(false)
const verifyForm = reactive<any>({ voucherCode: '', platform: 'MEITUAN', voucherName: '', faceAmount: 0 })

const verifiedAmount = computed(() =>
  rows.value.filter((r) => Number(r.status) === 1).reduce((s, r) => s + Number(r.verify_amount || 0), 0).toFixed(2)
)

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function platformName(p: any) {
  return { MEITUAN: '美团', DOUYIN: '抖音', OTHER: '其他' }[String(p)] || String(p || '-')
}
function statusName(s: any) {
  return { 0: '待核销', 1: '已核销', 2: '已撤销' }[Number(s)] || '-'
}
function statusType(s: any) {
  return Number(s) === 1 ? 'success' : Number(s) === 2 ? 'danger' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/o2o/groupon/page', {
      params: { status: status.value >= 0 ? status.value : undefined, pageNum: pageNum.value, pageSize: pageSize.value }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  load()
}

async function verify() {
  if (!verifyForm.voucherCode) {
    ElMessage.warning('请输入券码')
    return
  }
  verifying.value = true
  try {
    const data: any = await http.post('/o2o/groupon/verify', { ...verifyForm })
    ElMessage.success(`核销成功，金额 ￥${money(data.amount)}`)
    verifyForm.voucherCode = ''
    verifyForm.voucherName = ''
    verifyForm.faceAmount = 0
    load()
  } finally {
    verifying.value = false
  }
}

async function reverse(row: any) {
  const { value } = await ElMessageBox.prompt('请输入撤销原因', '撤销核销', {
    inputPlaceholder: '如：顾客退款 / 误核销',
    confirmButtonText: '确认撤销',
    type: 'warning'
  })
  await http.post(`/o2o/groupon/${row.id}/reverse`, { reason: value || '' })
  ElMessage.success('已撤销')
  load()
}

onMounted(load)
</script>
