<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>交班管理</h2>
        <p>{{ user.displayStore?.storeName }} · 班次现金盘点与交接</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="panel" style="margin-bottom: 14px">
      <div class="panel-head">
        <h3>当前班次</h3>
        <div style="display: flex; gap: 10px">
          <el-button v-if="!current" type="primary" @click="openShift">开班</el-button>
          <el-button v-else type="warning" @click="closeVisible = true">交班结算</el-button>
        </div>
      </div>
      <div class="panel-body">
        <el-descriptions v-if="current" :column="4" border size="small">
          <el-descriptions-item label="班次号">{{ current.shift_no }}</el-descriptions-item>
          <el-descriptions-item label="营业日">{{ current.business_date }}</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ current.start_at }}</el-descriptions-item>
          <el-descriptions-item label="备用金">￥{{ money(current.opening_balance) }}</el-descriptions-item>
          <el-descriptions-item label="订单数">{{ current.order_count }}</el-descriptions-item>
          <el-descriptions-item label="实收">￥{{ money(current.paid_amount) }}</el-descriptions-item>
          <el-descriptions-item label="挂账">￥{{ money(current.credit_amount) }}</el-descriptions-item>
          <el-descriptions-item label="应存现金">￥{{ money(current.cash_should) }}</el-descriptions-item>
        </el-descriptions>
        <el-empty v-else description="当前没有进行中的班次，请先开班" :image-size="80" />
      </div>
    </div>

    <div class="panel">
      <div class="panel-head"><h3>交班记录</h3></div>
      <div class="table-wrap">
        <el-table :data="rows" stripe>
          <el-table-column prop="shift_no" label="班次号" min-width="180" />
          <el-table-column prop="business_date" label="营业日" width="110" />
          <el-table-column prop="cashierName" label="收银员" width="100" />
          <el-table-column prop="order_count" label="单数" width="80" align="right" />
          <el-table-column label="实收" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.paid_amount) }}</template>
          </el-table-column>
          <el-table-column label="应有现金" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.cash_should) }}</template>
          </el-table-column>
          <el-table-column label="实交现金" width="110" align="right">
            <template #default="{ row }">￥{{ money(row.cash_actual) }}</template>
          </el-table-column>
          <el-table-column label="差异" width="100" align="right">
            <template #default="{ row }">
              <span :style="{ color: Number(row.cash_diff) === 0 ? '#16a34a' : '#dc2626' }">￥{{ money(row.cash_diff) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 0 ? 'warning' : 'success'" effect="plain">
                {{ row.status === 0 ? '进行中' : '已交班' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="end_at" label="交班时间" width="165" />
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" :page-size="20" :total="total" layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="openVisible" title="开班" width="400px">
      <el-form label-width="90px">
        <el-form-item label="备用金">
          <el-input-number v-model="openingBalance" :precision="2" :min="0" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="openVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmOpen">确认开班</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="closeVisible" title="交班结算" width="420px">
      <el-form label-width="96px">
        <el-form-item label="应有现金">￥{{ money(current?.cash_should) }}</el-form-item>
        <el-form-item label="实交现金">
          <el-input-number v-model="cashActual" :precision="2" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="closeRemark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmClose">确认交班</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const current = ref<any>(null)
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const openVisible = ref(false)
const closeVisible = ref(false)
const openingBalance = ref(500)
const cashActual = ref(0)
const closeRemark = ref('')

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

async function load() {
  const [c, page]: any = await Promise.all([
    http.get('/trade/shifts/current', { params: { storeId: user.currentStoreId || undefined } }),
    http.get('/trade/shifts/page', { params: { storeId: user.currentStoreId || undefined, pageNum: pageNum.value, pageSize: 20 } })
  ])
  current.value = c
  rows.value = page.records || []
  total.value = Number(page.total || 0)
  if (c) cashActual.value = Number(c.cash_should || 0)
  else cashActual.value = 0
}

function openShift() {
  openingBalance.value = 500
  openVisible.value = true
}
async function confirmOpen() {
  await http.post('/trade/shifts/open', { storeId: user.currentStoreId, openingBalance: openingBalance.value })
  ElMessage.success('开班成功')
  openVisible.value = false
  load()
}
async function confirmClose() {
  const res: any = await http.post(`/trade/shifts/${current.value.id}/close`, {
    cashActual: cashActual.value,
    remark: closeRemark.value
  })
  ElMessage.success(`交班完成，现金差异 ￥${money(res.cashDiff)}`)
  closeVisible.value = false
  load()
}

onMounted(load)
</script>
