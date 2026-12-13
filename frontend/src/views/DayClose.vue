<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>日结对账</h2>
        <p>{{ user.displayStore?.storeName }} · 生成日结 → 财务复核 → 锁定营业日</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" style="width: 180px" />
        <el-button type="primary" :icon="Calendar" @click="generate">生成 / 重新汇总</el-button>
        <div class="spacer" />
        <el-tag type="warning" effect="plain">锁定后禁止退款与反结账</el-tag>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="close_no" label="日结单号" min-width="180" />
          <el-table-column prop="business_date" label="营业日" width="110" />
          <el-table-column prop="order_count" label="单数" width="80" align="right" />
          <el-table-column label="营业额" width="120" align="right">
            <template #default="{ row }">￥{{ money(row.payable_amount) }}</template>
          </el-table-column>
          <el-table-column label="实收" width="120" align="right">
            <template #default="{ row }">￥{{ money(row.paid_amount) }}</template>
          </el-table-column>
          <el-table-column label="挂账" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.credit_amount) }}</template>
          </el-table-column>
          <el-table-column label="退款" width="100" align="right">
            <template #default="{ row }">￥{{ money(row.refund_amount) }}</template>
          </el-table-column>
          <el-table-column label="毛利率" width="90" align="right">
            <template #default="{ row }">{{ (Number(row.gross_rate || 0) * 100).toFixed(1) }}%</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 3 ? 'success' : row.status === 2 ? 'warning' : 'info'" effect="plain">
                {{ statusName(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 1 && user.hasPerm('trade:dayclose:lock')" link type="primary" @click="action(row, 'review')">复核</el-button>
              <el-button v-if="row.status === 2 && user.hasPerm('trade:dayclose:lock')" link type="danger" @click="action(row, 'lock')">锁定</el-button>
              <el-button link type="primary" @click="detail = row; drawer = true">详情</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="该营业日尚未生成日结" :image-size="80" /></template>
        </el-table>
      </div>
    </div>

    <el-drawer v-model="drawer" title="日结详情" size="440px">
      <el-descriptions v-if="detail" :column="2" border size="small">
        <el-descriptions-item label="日结单号" :span="2">{{ detail.close_no }}</el-descriptions-item>
        <el-descriptions-item label="营业日">{{ detail.business_date }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ statusName(detail.status) }}</el-descriptions-item>
        <el-descriptions-item label="订单数">{{ detail.order_count }}</el-descriptions-item>
        <el-descriptions-item label="客流量">{{ detail.guest_count }}</el-descriptions-item>
        <el-descriptions-item label="营业额">￥{{ money(detail.payable_amount) }}</el-descriptions-item>
        <el-descriptions-item label="实收">￥{{ money(detail.paid_amount) }}</el-descriptions-item>
        <el-descriptions-item label="优惠">￥{{ money(detail.discount_amount) }}</el-descriptions-item>
        <el-descriptions-item label="挂账">￥{{ money(detail.credit_amount) }}</el-descriptions-item>
        <el-descriptions-item label="退款">￥{{ money(detail.refund_amount) }}</el-descriptions-item>
        <el-descriptions-item label="成本">￥{{ money(detail.cost_amount) }}</el-descriptions-item>
        <el-descriptions-item label="毛利">￥{{ money(detail.gross_profit) }}</el-descriptions-item>
        <el-descriptions-item label="毛利率">{{ (Number(detail.gross_rate || 0) * 100).toFixed(1) }}%</el-descriptions-item>
        <el-descriptions-item label="客单价">￥{{ money(detail.avg_price) }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const date = ref(dayjs().format('YYYY-MM-DD'))
const rows = ref<any[]>([])
const loading = ref(false)
const drawer = ref(false)
const detail = ref<any>(null)

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function statusName(s: any) {
  return { 0: '待生成', 1: '待复核', 2: '已复核', 3: '已锁定' }[Number(s)] || '-'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/trade/day-close/page', {
      params: { storeId: user.currentStoreId || undefined, businessDate: date.value, pageSize: 50 }
    })
    rows.value = data.records || []
  } finally {
    loading.value = false
  }
}

async function generate() {
  const res: any = await http.post('/trade/day-close/generate', {
    storeId: user.currentStoreId,
    businessDate: date.value
  })
  ElMessage.success(`已生成日结 ${res.closeNo}，订单 ${res.orderCount} 单`)
  load()
}

async function action(row: any, act: string) {
  await ElMessageBox.confirm(
    act === 'review' ? '确认复核该日结数据？' : '锁定后该营业日禁止退款与反结账，确认锁定？',
    '提示',
    { type: 'warning' }
  )
  await http.post(`/trade/day-close/${row.id}/${act}`)
  ElMessage.success(act === 'review' ? '复核完成' : '已锁定')
  load()
}

onMounted(load)
</script>
