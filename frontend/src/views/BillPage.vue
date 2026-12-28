<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ title }}</h2>
        <p>库存单据创建、审核与执行 · 共 {{ total }} 张</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新建{{ title }}</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="单据号搜索" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-model="status" clearable placeholder="单据状态" style="width: 140px" @change="search">
          <el-option label="待审核" :value="1" />
          <el-option label="已执行" :value="3" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="billNo" label="单据号" min-width="190" />
          <el-table-column prop="businessDate" label="业务日期" width="115" />
          <el-table-column prop="warehouseName" label="仓库" width="130" />
          <el-table-column label="数量" width="100" align="right">
            <template #default="{ row }">{{ Number(row.totalQty || 0).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="金额" width="110" align="right">
            <template #default="{ row }"><span class="mono">￥{{ money(row.totalAmount) }}</span></template>
          </el-table-column>
          <el-table-column prop="applyUserName" label="制单人" width="110" />
          <el-table-column prop="createdAt" label="创建时间" width="170" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="Number(row.status) === 3 ? 'success' : 'warning'" effect="plain">
                {{ Number(row.status) === 3 ? '已执行' : '待审核' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="detail(row)">详情</el-button>
              <el-button v-if="Number(row.status) === 1" link type="success" @click="audit(row)">审核</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty :description="'暂无' + title" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="'新建' + title" width="760px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="仓库" required>
              <el-select v-model="form.warehouseId" filterable style="width: 100%">
                <el-option v-for="w in warehouses" :key="w.value" :label="w.label" :value="w.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业务日期">
              <el-date-picker v-model="form.businessDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="供应商">
              <el-select v-model="form.supplierId" clearable filterable style="width: 100%">
                <el-option v-for="s in suppliers" :key="s.value" :label="s.label" :value="s.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注"><el-input v-model="form.remark" /></el-form-item>
          </el-col>
        </el-row>

        <div style="display: flex; justify-content: space-between; align-items: center; margin: 10px 0 8px">
          <b>单据明细</b>
          <el-button size="small" :icon="Plus" @click="addRow">添加原料</el-button>
        </div>
        <el-table :data="form.items" size="small" border>
          <el-table-column label="原料" min-width="180">
            <template #default="{ row }">
              <el-select v-model="row.materialId" filterable style="width: 100%" @change="fillCost(row)">
                <el-option v-for="m in materials" :key="m.value" :label="m.label" :value="m.value" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="数量" width="130">
            <template #default="{ row }"><el-input-number v-model="row.qty" :min="0" :precision="3" :controls="false" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="成本价" width="130">
            <template #default="{ row }"><el-input-number v-model="row.costPrice" :min="0" :precision="4" :controls="false" style="width: 100%" /></template>
          </el-table-column>
          <el-table-column label="金额" width="110" align="right">
            <template #default="{ row }">￥{{ money(Number(row.qty || 0) * Number(row.costPrice || 0)) }}</template>
          </el-table-column>
          <el-table-column width="60">
            <template #default="{ $index }"><el-button link type="danger" @click="form.items.splice($index, 1)">删</el-button></template>
          </el-table-column>
        </el-table>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">提交</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawer" title="单据详情" size="520px">
      <template v-if="current">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="单据号" :span="2">{{ current.bill.billNo }}</el-descriptions-item>
          <el-descriptions-item label="业务日期">{{ current.bill.businessDate }}</el-descriptions-item>
          <el-descriptions-item label="仓库">{{ current.bill.warehouseId }}</el-descriptions-item>
          <el-descriptions-item label="总金额">￥{{ money(current.bill.totalAmount) }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ Number(current.bill.status) === 3 ? '已执行' : '待审核' }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="current.items" size="small" border style="margin-top: 14px">
          <el-table-column prop="materialName" label="原料" />
          <el-table-column prop="qty" label="数量" width="80" align="right" />
          <el-table-column label="成本" width="90" align="right">
            <template #default="{ row }">￥{{ money(row.costPrice) }}</template>
          </el-table-column>
          <el-table-column label="金额" width="90" align="right">
            <template #default="{ row }">￥{{ money(row.amount) }}</template>
          </el-table-column>
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ billType: number }>()
const titles: Record<number, string> = { 1: '盘点单', 2: '采购单', 4: '调拨单', 5: '领用单', 6: '报损单', 11: '要货单' }
const title = computed(() => titles[props.billType] || '库存单据')
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const status = ref<number>()
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const drawer = ref(false)
const current = ref<any>(null)
const warehouses = ref<any[]>([])
const suppliers = ref<any[]>([])
const materials = ref<any[]>([])
const form = reactive<any>({ warehouseId: undefined, supplierId: undefined, businessDate: '', remark: '', items: [] })

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/inventory/bills/page', {
      params: { billType: props.billType, pageNum: pageNum.value, pageSize: pageSize.value, keyword: keyword.value || undefined, status: status.value }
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
async function loadOptions() {
  ;[warehouses.value, suppliers.value, materials.value] = await Promise.all([
    http.get('/crud/inv_warehouse/options') as any,
    http.get('/crud/inv_supplier/options').catch(() => []) as any,
    http.get('/crud/inv_material/options') as any
  ])
}
function openCreate() {
  form.warehouseId = warehouses.value[0]?.value
  form.supplierId = undefined
  form.businessDate = new Date().toISOString().slice(0, 10)
  form.remark = ''
  form.items = [{ materialId: undefined, qty: 1, costPrice: 0 }]
  dialog.value = true
}
function addRow() {
  form.items.push({ materialId: undefined, qty: 1, costPrice: 0 })
}
function fillCost(row: any) {
  const m = materials.value.find((x) => x.value === row.materialId)
  if (m) row.costPrice = Number(m.costPrice || m.salePrice || 0)
}
async function save() {
  if (!form.warehouseId) return ElMessage.warning('请选择仓库')
  const items = form.items.filter((x: any) => x.materialId && Number(x.qty) > 0)
  if (!items.length) return ElMessage.warning('请添加明细')
  saving.value = true
  try {
    await http.post('/inventory/bills', {
      billType: props.billType,
      warehouseId: form.warehouseId,
      supplierId: form.supplierId,
      businessDate: form.businessDate,
      remark: form.remark,
      items: items.map((x: any) => ({
        materialId: x.materialId, qty: Number(x.qty), costPrice: Number(x.costPrice),
        bookQty: 0, actualQty: Number(x.qty)
      }))
    })
    ElMessage.success('单据已提交')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}
async function audit(row: any) {
  await ElMessageBox.confirm('审核后将立即更新库存，确认继续？', '审核确认', { type: 'warning' })
  await http.post(`/inventory/bills/${row.id}/audit`)
  ElMessage.success('审核成功，库存已更新')
  load()
}
async function detail(row: any) {
  current.value = (await http.get(`/inventory/bills/${row.id}`)) as any
  drawer.value = true
}
onMounted(async () => {
  await loadOptions()
  load()
})
</script>
