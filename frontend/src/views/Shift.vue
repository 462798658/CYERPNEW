<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>交班管理</h2>
        <p>当前班次、现金盘点与历史交班记录</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button v-if="!current" type="primary" @click="openShift">开班</el-button>
        <el-button v-else type="warning" @click="openClose">交班盘点</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 18px; margin-bottom: 16px">
      <template v-if="current">
        <div style="display: flex; justify-content: space-between; align-items: flex-start">
          <div>
            <div class="muted" style="margin-bottom: 6px">当前班次</div>
            <div style="font-size: 22px; font-weight: 700">{{ current.shiftNo }}</div>
            <div class="muted" style="margin-top: 6px">{{ current.shiftName }} · 开始于 {{ current.startAt }}</div>
          </div>
          <el-tag type="success" effect="plain">进行中</el-tag>
        </div>
        <div class="kpi-grid" style="margin-top: 18px; margin-bottom: 0">
          <div class="kpi-card"><div class="label">订单数</div><div class="value">{{ current.orderCount }}</div></div>
          <div class="kpi-card"><div class="label">实收金额</div><div class="value">￥{{ money(current.paidAmount) }}</div></div>
          <div class="kpi-card"><div class="label">现金应缴</div><div class="value">￥{{ money(current.cashShould) }}</div></div>
          <div class="kpi-card"><div class="label">退款金额</div><div class="value">￥{{ money(current.refundAmount) }}</div></div>
        </div>
      </template>
      <el-empty v-else description="当前没有进行中的班次" :image-size="80" />
    </div>

    <div class="panel">
      <div class="panel-title"><h3>历史交班记录</h3></div>
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="shiftNo" label="班次号" min-width="180" />
          <el-table-column prop="shiftName" label="班次" width="100" />
          <el-table-column prop="businessDate" label="营业日" width="115" />
          <el-table-column prop="cashierName" label="收银员" width="110" />
          <el-table-column prop="startAt" label="开始时间" width="170" />
          <el-table-column prop="endAt" label="结束时间" width="170" />
          <el-table-column prop="orderCount" label="订单数" width="85" align="right" />
          <el-table-column label="实收" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.paidAmount) }}</template>
          </el-table-column>
          <el-table-column label="现金差异" width="110" align="right">
            <template #default="{ row }">
              <span :style="{ color: Number(row.cashDiff) === 0 ? '' : 'var(--danger)' }">￥{{ money(row.cashDiff) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="Number(row.status) === 0 ? 'success' : 'info'" effect="plain">
                {{ Number(row.status) === 0 ? '进行中' : '已交班' }}
              </el-tag>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无交班记录" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="closeDialog" title="交班盘点" width="460px">
      <el-form label-width="100px">
        <el-form-item label="班次号">{{ current?.shiftNo }}</el-form-item>
        <el-form-item label="现金应缴">￥{{ money(current?.cashShould) }}</el-form-item>
        <el-form-item label="实盘现金"><el-input-number v-model="cashActual" :precision="2" :controls="false" style="width: 100%" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="closeShift">确认交班</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'

const current = ref<any>(null)
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const saving = ref(false)
const closeDialog = ref(false)
const cashActual = ref(0)
const remark = ref('')

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
async function load() {
  loading.value = true
  try {
    current.value = (await http.get('/trade/shifts/current').catch(() => null)) as any
    const data: any = await http.get('/trade/shifts/page', { params: { pageNum: pageNum.value, pageSize: pageSize.value } })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}
async function openShift() {
  await http.post('/trade/shifts/open', { shiftName: '早班' })
  ElMessage.success('已开班')
  load()
}
function openClose() {
  cashActual.value = Number(current.value?.cashShould || 0)
  remark.value = ''
  closeDialog.value = true
}
async function closeShift() {
  saving.value = true
  try {
    await http.post(`/trade/shifts/${current.value.id}/close`, { cashActual: cashActual.value, remark: remark.value })
    ElMessage.success('交班完成')
    closeDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}
onMounted(load)
</script>
