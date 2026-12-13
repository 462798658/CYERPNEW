<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>订单管理</h2>
        <p>{{ user.displayStore?.storeName }} · 订单明细、退款与反结账</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD" style="width: 240px" start-placeholder="开始日期" end-placeholder="结束日期" />
        <el-select v-model="status" clearable placeholder="订单状态" style="width: 140px">
          <el-option v-for="(v, k) in statusMap" :key="k" :label="v" :value="Number(k)" />
        </el-select>
        <el-input v-model="keyword" placeholder="订单号 / 桌台" clearable style="width: 200px" @keyup.enter="load" />
        <el-button type="primary" plain :icon="Search" @click="load">查询</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe @row-dblclick="openDetail">
          <el-table-column prop="order_no" label="订单号" min-width="190" />
          <el-table-column prop="table_name" label="桌台" width="110" />
          <el-table-column label="类型" width="90">
            <template #default="{ row }">{{ typeName(row.order_type) }}</template>
          </el-table-column>
          <el-table-column prop="guest_count" label="人数" width="70" align="center" />
          <el-table-column label="应收" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.payable_amount) }}</template>
          </el-table-column>
          <el-table-column label="实收" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.paid_amount) }}</template>
          </el-table-column>
          <el-table-column label="优惠" width="100" align="right">
            <template #default="{ row }">￥{{ money(row.discount_amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ statusMap[row.status] || '-' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="checkout_at" label="结账时间" width="165" />
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.status === 4 && user.hasPerm('trade:order:refund-apply')"
                link
                type="warning"
                @click="openRefund(row)"
              >退款</el-button>
              <el-button
                v-if="row.status === 4 && user.hasPerm('trade:order:reverse-apply')"
                link
                type="danger"
                @click="reverse(row)"
              >反结账</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无订单" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="load" />
      </div>
    </div>

    <el-drawer v-model="drawer" title="订单详情" size="480px">
      <template v-if="detail?.order">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="订单号" :span="2">{{ detail.order.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="桌台">{{ detail.order.tableName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusMap[detail.order.status] }}</el-descriptions-item>
          <el-descriptions-item label="应收">￥{{ money(detail.order.payableAmount) }}</el-descriptions-item>
          <el-descriptions-item label="实收">￥{{ money(detail.order.paidAmount) }}</el-descriptions-item>
          <el-descriptions-item label="优惠">￥{{ money(detail.order.discountAmount) }}</el-descriptions-item>
          <el-descriptions-item label="挂账">￥{{ money(detail.order.creditAmount) }}</el-descriptions-item>
        </el-descriptions>
        <h4 style="margin: 18px 0 8px">菜品明细</h4>
        <el-table :data="detail.items" size="small">
          <el-table-column prop="dishName" label="菜品" />
          <el-table-column prop="qty" label="数量" width="60" />
          <el-table-column label="金额" width="90" align="right">
            <template #default="{ row }">￥{{ money(row.netAmount) }}</template>
          </el-table-column>
        </el-table>
        <h4 style="margin: 18px 0 8px">支付流水</h4>
        <el-table :data="detail.payments" size="small">
          <el-table-column prop="payNo" label="支付单号" min-width="150" />
          <el-table-column label="方式" width="80">
            <template #default="{ row }">{{ payName(row.payType) }}</template>
          </el-table-column>
          <el-table-column label="金额" width="90" align="right">
            <template #default="{ row }">￥{{ money(row.amount) }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-drawer>

    <el-dialog v-model="refundVisible" title="退款" width="440px">
      <el-form label-width="80px">
        <el-form-item label="订单">{{ refundOrder?.order_no }}</el-form-item>
        <el-form-item label="可退">￥{{ money(Number(refundOrder?.paid_amount || 0) - Number(refundOrder?.refund_amount || 0)) }}</el-form-item>
        <el-form-item label="退款金额">
          <el-input-number v-model="refundAmount" :precision="2" :min="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="原因"><el-input v-model="refundReason" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="refundVisible = false">取消</el-button>
        <el-button type="danger" @click="submitRefund">确认退款</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const status = ref<any>(undefined)
const keyword = ref('')
const range = ref<string[]>([dayjs().format('YYYY-MM-DD'), dayjs().format('YYYY-MM-DD')])
const drawer = ref(false)
const detail = ref<any>(null)
const refundVisible = ref(false)
const refundOrder = ref<any>(null)
const refundAmount = ref(0)
const refundReason = ref('')
const statusMap: Record<string, string> = { 0: '待下单', 1: '已下单', 2: '制作中', 3: '待结账', 4: '已结账', 5: '已挂账', 6: '已取消', 7: '已退款', 8: '已反结账' }

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function typeName(t: any) {
  return { 1: '堂食', 2: '外卖', 3: '零售', 4: '团购' }[Number(t)] || '-'
}
function payName(t: any) {
  return { 1: '现金', 2: '微信', 3: '支付宝', 4: '银行卡', 5: '会员', 6: '挂账', 7: '团购' }[Number(t)] || '-'
}
function statusType(s: any) {
  return Number(s) === 4 ? 'success' : Number(s) === 5 ? 'warning' : Number(s) === 7 || Number(s) === 8 ? 'danger' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/trade/orders/page', {
      params: {
        pageNum: pageNum.value,
        pageSize: pageSize.value,
        status: status.value,
        keyword: keyword.value || undefined,
        dateStart: range.value?.[0],
        dateEnd: range.value?.[1],
        storeId: user.currentStoreId || undefined
      }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

async function openDetail(row: any) {
  detail.value = await http.get(`/trade/orders/${row.id}`)
  drawer.value = true
}

function openRefund(row: any) {
  refundOrder.value = row
  refundAmount.value = Number(row.paid_amount || 0) - Number(row.refund_amount || 0)
  refundReason.value = ''
  refundVisible.value = true
}

async function submitRefund() {
  await http.post(`/trade/orders/${refundOrder.value.id}/refund`, { amount: refundAmount.value, reason: refundReason.value })
  ElMessage.success('退款成功')
  refundVisible.value = false
  load()
}

async function reverse(row: any) {
  await ElMessageBox.confirm('反结账将作废支付流水并将订单标记为已反结账，确认继续？', '反结账', { type: 'warning' })
  await http.post(`/trade/orders/${row.id}/reverse`, { reason: '收银台反结账' })
  ElMessage.success('反结账成功')
  load()
}

onMounted(load)
</script>
