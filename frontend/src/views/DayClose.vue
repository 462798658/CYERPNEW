<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>日结管理</h2>
        <p>营业日汇总、复核与锁定</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :icon="DocumentAdd" @click="generate">生成日结</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-date-picker v-model="businessDate" type="date" value-format="YYYY-MM-DD" placeholder="营业日（默认今日）" style="width: 190px" />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <div class="spacer" />
        <span class="muted">生成后为“待复核”，复核后需锁定，锁定后不可修改</span>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="businessDate" label="营业日" width="115" />
          <el-table-column prop="closeNo" label="日结单号" min-width="180" />
          <el-table-column prop="orderCount" label="订单数" width="90" align="right" />
          <el-table-column label="实收" width="115" align="right">
            <template #default="{ row }">￥{{ money(row.paidAmount) }}</template>
          </el-table-column>
          <el-table-column label="挂账" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.creditAmount) }}</template>
          </el-table-column>
          <el-table-column label="现金" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.cashAmount) }}</template>
          </el-table-column>
          <el-table-column label="在线" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.onlineAmount) }}</template>
          </el-table-column>
          <el-table-column label="退款" width="100" align="right">
            <template #default="{ row }">￥{{ money(row.refundAmount) }}</template>
          </el-table-column>
          <el-table-column label="毛利" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.grossProfit) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 3 ? 'success' : row.status === 2 ? 'primary' : 'warning'" effect="plain">
                {{ statusName(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button v-if="Number(row.status) === 1" link type="primary" @click="action(row, 'verify')">复核</el-button>
              <el-button v-if="Number(row.status) === 2" link type="success" @click="action(row, 'lock')">锁定</el-button>
              <span v-if="Number(row.status) === 3" class="muted">已锁定</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无日结记录" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { DocumentAdd, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const businessDate = ref('')
const loading = ref(false)
const statusNames: Record<number, string> = { 1: '待复核', 2: '已复核', 3: '已锁定' }

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function statusName(v: any) {
  return statusNames[Number(v)] || '-'
}
async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/trade/day-close/page', {
      params: { pageNum: pageNum.value, pageSize: pageSize.value, businessDate: businessDate.value || undefined }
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
async function generate() {
  await ElMessageBox.confirm(`确认生成 ${businessDate.value || '今日'} 的日结？`, '生成日结', { type: 'warning' })
  const data: any = await http.post('/trade/day-close/generate', { businessDate: businessDate.value || undefined })
  ElMessage.success(`日结已生成：${data.closeNo}，共 ${data.orderCount} 单`)
  load()
}
async function action(row: any, act: string) {
  await http.post(`/trade/day-close/${row.id}/${act}`)
  ElMessage.success(act === 'verify' ? '已复核' : '已锁定')
  load()
}
onMounted(load)
</script>
