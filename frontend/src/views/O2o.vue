<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>外卖订单</h2>
        <p>美团 / 饿了么 / 抖音订单接单与出餐跟踪</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-radio-group v-model="status" @change="search">
          <el-radio-button :value="-1">全部</el-radio-button>
          <el-radio-button :value="0">待接单</el-radio-button>
          <el-radio-button :value="1">已接单</el-radio-button>
          <el-radio-button :value="2">制作中</el-radio-button>
          <el-radio-button :value="4">已完成</el-radio-button>
          <el-radio-button :value="5">已取消</el-radio-button>
        </el-radio-group>
        <el-input v-model="keyword" placeholder="平台单号 / 收货人" clearable style="width: 220px; margin-left: 12px" @keyup.enter="search" />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <div class="spacer" />
        <el-tag effect="plain" type="warning">待接单 {{ pendingCount }} 单</el-tag>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column label="平台" width="90">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ platformName(row.platform) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="platform_order_no" label="平台单号" min-width="170" />
          <el-table-column prop="receiver_name" label="收货人" width="110" />
          <el-table-column prop="receiver_phone" label="电话" width="130" />
          <el-table-column prop="receiver_address" label="地址" min-width="200" show-overflow-tooltip />
          <el-table-column label="应付" width="110" align="right">
            <template #default="{ row }"><span class="mono">￥{{ money(row.payable_amount) }}</span></template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.order_status)" effect="plain">{{ statusName(row.order_status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="expected_time" label="预计送达" width="170" />
          <el-table-column prop="created_at" label="下单时间" width="170" />
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <template v-if="Number(row.order_status) === 0">
                <el-button link type="primary" @click="accept(row)">接单</el-button>
                <el-button link type="danger" @click="reject(row)">拒单</el-button>
              </template>
              <el-button v-else-if="[1, 2].includes(Number(row.order_status))" link type="success" @click="finish(row)">完成</el-button>
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无外卖订单" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-drawer v-model="drawer" title="外卖订单详情" size="440px">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="平台">{{ platformName(detail.platform) }}</el-descriptions-item>
        <el-descriptions-item label="平台单号">{{ detail.platform_order_no }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusName(detail.order_status) }}</el-descriptions-item>
        <el-descriptions-item label="收货人">{{ detail.receiver_name }} / {{ detail.receiver_phone }}</el-descriptions-item>
        <el-descriptions-item label="地址">{{ detail.receiver_address }}</el-descriptions-item>
        <el-descriptions-item label="商品金额">￥{{ money(detail.goods_amount) }}</el-descriptions-item>
        <el-descriptions-item label="打包费">￥{{ money(detail.package_fee) }}</el-descriptions-item>
        <el-descriptions-item label="配送费">￥{{ money(detail.delivery_fee) }}</el-descriptions-item>
        <el-descriptions-item label="平台补贴">￥{{ money(detail.platform_discount) }}</el-descriptions-item>
        <el-descriptions-item label="商家优惠">￥{{ money(detail.merchant_discount) }}</el-descriptions-item>
        <el-descriptions-item label="佣金">￥{{ money(detail.commission_amount) }}</el-descriptions-item>
        <el-descriptions-item label="实付">￥{{ money(detail.payable_amount) }}</el-descriptions-item>
        <el-descriptions-item label="预计送达">{{ detail.expected_time || '-' }}</el-descriptions-item>
        <el-descriptions-item label="取消原因">{{ detail.cancel_reason || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const status = ref(-1)
const loading = ref(false)
const drawer = ref(false)
const detail = ref<any>(null)
const pendingCount = computed(() => rows.value.filter((r) => Number(r.order_status) === 0).length)

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function platformName(p: any) {
  return { MEITUAN: '美团', ELEME: '饿了么', DOUYIN: '抖音', meituan: '美团', eleme: '饿了么', douyin: '抖音' }[String(p)] || String(p || '-')
}
function statusName(s: any) {
  return { 0: '待接单', 1: '已接单', 2: '制作中', 3: '配送中', 4: '已完成', 5: '已取消' }[Number(s)] || '-'
}
function statusType(s: any) {
  const n = Number(s)
  return n === 0 ? 'warning' : n === 4 ? 'success' : n === 5 ? 'danger' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/o2o/orders/page', {
      params: { status: status.value >= 0 ? status.value : undefined, keyword: keyword.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value }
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

function openDetail(row: any) {
  detail.value = row
  drawer.value = true
}

async function accept(row: any) {
  await http.post(`/o2o/orders/${row.id}/accept`)
  ElMessage.success('已接单，请及时出餐')
  load()
}

async function reject(row: any) {
  const { value } = await ElMessageBox.prompt('请输入拒单原因', '拒单确认', {
    inputPlaceholder: '如：商品售罄 / 门店打烊',
    confirmButtonText: '确认拒单',
    type: 'warning'
  })
  await http.post(`/o2o/orders/${row.id}/reject`, { reason: value || '' })
  ElMessage.success('已拒单')
  load()
}

async function finish(row: any) {
  await ElMessageBox.confirm(`确认订单 ${row.platform_order_no} 已完成出餐？`, '完成确认', { type: 'warning' })
  await http.post(`/o2o/orders/${row.id}/finish`)
  ElMessage.success('订单已完成')
  load()
}

onMounted(load)
</script>
