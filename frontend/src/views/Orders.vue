<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>订单管理</h2>
        <p>订单查询、明细查看、退款与反结账</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="订单号 / 桌台" clearable style="width: 200px" @keyup.enter="search" />
        <el-select v-model="status" clearable placeholder="订单状态" style="width: 140px" @change="search">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期"
                        end-placeholder="结束日期" style="width: 250px" @change="search" />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="orderNo" label="订单号" min-width="180" />
          <el-table-column prop="businessDate" label="营业日" width="115" />
          <el-table-column prop="tableName" label="桌台" width="120" />
          <el-table-column label="人数" width="70" align="center">
            <template #default="{ row }">{{ row.guestCount }}</template>
          </el-table-column>
          <el-table-column label="应收" width="110" align="right">
            <template #default="{ row }"><span class="mono">￥{{ money(row.payableAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="实收" width="110" align="right">
            <template #default="{ row }"><span class="mono">￥{{ money(row.paidAmount) }}</span></template>
          </el-table-column>
          <el-table-column label="挂账" width="100" align="right">
            <template #default="{ row }">￥{{ money(row.creditAmount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ statusName(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="memberCardNo" label="会员卡" width="120" />
          <el-table-column prop="checkoutAt" label="结账时间" width="170" />
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="detail(row)">详情</el-button>
              <el-button v-if="[4, 5].includes(Number(row.status))" link type="warning" @click="refund(row)">退款</el-button>
              <el-button v-if="[4, 5].includes(Number(row.status))" link type="danger" @click="reverse(row)">反结账</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无订单" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background
                       @size-change="load" @current-change="load" />
      </div>
    </div>

    <el-drawer v-model="drawer" title="订单详情" size="520px">
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="订单号" :span="2">{{ current.order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="桌台">{{ current.order.tableName || '快餐' }}</el-descriptions-item>
          <el-descriptions-item label="人数">{{ current.order.guestCount }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusName(current.order.status) }}</el-descriptions-item>
          <el-descriptions-item label="营业日">{{ current.order.businessDate }}</el-descriptions-item>
          <el-descriptions-item label="应收">￥{{ money(current.order.payableAmount) }}</el-descriptions-item>
          <el-descriptions-item label="实收">￥{{ money(current.order.paidAmount) }}</el-descriptions-item>
          <el-descriptions-item label="挂账">￥{{ money(current.order.creditAmount) }}</el-descriptions-item>
          <el-descriptions-item label="退款">￥{{ money(current.order.refundAmount) }}</el-descriptions-item>
          <el-descriptions-item label="会员卡号" :span="2">{{ current.order.memberCardNo || '-' }}</el-descriptions-item>
        </el-descriptions>
        <h4 style="margin: 18px 0 8px">菜品明细</h4>
        <el-table :data="current.items.filter((i: any) => Number(i.status) === 1)" size="small" border>
          <el-table-column prop="dishName" label="菜品" />
          <el-table-column prop="qty" label="数量" width="70" align="right" />
          <el-table-column label="金额" width="90" align="right">
            <template #default="{ row }">￥{{ money(row.amount) }}</template>
          </el-table-column>
        </el-table>
        <h4 style="margin: 18px 0 8px">支付记录</h4>
        <el-table :data="current.payments" size="small" border>
          <el-table-column label="方式" width="110">
            <template #default="{ row }">{{ methodName(row.methodCode) }}</template>
          </el-table-column>
          <el-table-column label="金额" align="right">
            <template #default="{ row }">￥{{ money(row.amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="80">
            <template #default="{ row }">{{ Number(row.status) === 1 ? '成功' : '已退款' }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const status = ref<number>()
const range = ref<any>(null)
const loading = ref(false)
const drawer = ref(false)
const current = ref<any>(null)
const statusOptions = [
  { value: 1, label: '已下单' }, { value: 2, label: '制作中' }, { value: 3, label: '待结账' },
  { value: 4, label: '已结账' }, { value: 5, label: '已挂账' }, { value: 6, label: '已取消' },
  { value: 7, label: '已退款' }, { value: 8, label: '已反结账' }
]

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function statusName(v: any) {
  return statusOptions.find((s) => s.value === Number(v))?.label || '未知'
}
function statusType(v: any) {
  const n = Number(v)
  return n === 4 ? 'success' : n === 5 ? 'warning' : [6, 7, 8].includes(n) ? 'danger' : 'info'
}
function methodName(code: any) {
  return { CASH: '现金', WECHAT: '微信', ALIPAY: '支付宝', BANK: '银行卡', MEMBER: '会员储值', CREDIT: '企业挂账' }[String(code)] || code
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/trade/orders/page', {
      params: {
        pageNum: pageNum.value, pageSize: pageSize.value,
        keyword: keyword.value || undefined, status: status.value,
        dateStart: range.value?.[0], dateEnd: range.value?.[1]
      }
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
function reset() {
  keyword.value = ''
  status.value = undefined
  range.value = null
  search()
}
async function detail(row: any) {
  current.value = (await http.get(`/trade/orders/${row.id}`)) as any
  drawer.value = true
}
async function refund(row: any) {
  const { value } = await ElMessageBox.prompt(`退款金额（实收 ￥${money(row.paidAmount)}）`, '退款确认', {
    inputValue: String(Number(row.paidAmount || row.payableAmount)),
    inputPattern: /^\d+(\.\d+)?$/,
    type: 'warning'
  })
  await http.post(`/trade/orders/${row.id}/refund`, { amount: Number(value), reason: '顾客申请退款' })
  ElMessage.success('退款成功')
  load()
}
async function reverse(row: any) {
  await ElMessageBox.confirm('反结账后订单将回到未结账状态，确认继续？', '反结账', { type: 'warning' })
  await http.post(`/trade/orders/${row.id}/reverse`, { reason: '收银反结账' })
  ElMessage.success('已反结账')
  load()
}

onMounted(load)
</script>
