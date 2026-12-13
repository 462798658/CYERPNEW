<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ typeName }}</h2>
        <p>库存单据 · 审核后自动更新实时库存与出入库流水</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button v-if="canWrite" type="primary" :icon="Plus" @click="openCreate">新建{{ typeName }}</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="单据号" clearable style="width: 220px" @keyup.enter="load" />
        <el-button type="primary" plain :icon="Search" @click="load">查询</el-button>
        <div class="spacer" />
        <el-tag effect="plain">待审核 {{ pending }} 单</el-tag>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="bill_no" label="单据号" min-width="180" />
          <el-table-column prop="warehouseName" label="仓库" width="140" />
          <el-table-column prop="total_qty" label="数量" width="100" align="right" />
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }">￥{{ money(row.total_amount) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ statusName(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="applyUserName" label="制单人" width="110" />
          <el-table-column prop="created_at" label="创建时间" width="170" />
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.status === 1 && user.hasPerm('inventory:bill:audit')"
                link
                type="primary"
                @click="audit(row)"
              >审核</el-button>
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无单据" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="'新建' + typeName" width="760px" destroy-on-close>
      <el-form label-width="96px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="仓库" required>
              <el-select v-model="form.warehouseId" style="width: 100%" filterable>
                <el-option v-for="w in warehouses" :key="w.value" :label="w.label" :value="Number(w.value)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12" v-if="[2, 3].includes(billType)">
            <el-form-item label="供应商">
              <el-select v-model="form.supplierId" style="width: 100%" clearable filterable>
                <el-option v-for="s in suppliers" :key="s.value" :label="s.label" :value="Number(s.value)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12" v-if="[4, 9].includes(billType)">
            <el-form-item label="目标仓库" required>
              <el-select v-model="form.targetWarehouseId" style="width: 100%" filterable>
                <el-option v-for="w in warehouses" :key="w.value" :label="w.label" :value="Number(w.value)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注"><el-input v-model="form.remark" /></el-form-item>
          </el-col>
        </el-row>

        <el-table :data="form.items" size="small" border>
          <el-table-column label="原料" min-width="180">
            <template #default="{ row }">
              <el-select v-model="row.materialId" filterable style="width: 100%" @change="(v: any) => fillCost(row, v)">
                <el-option v-for="m in materials" :key="m.value" :label="m.label" :value="Number(m.value)" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="数量" width="130">
            <template #default="{ row }">
              <el-input-number v-model="row.qty" :controls="false" :precision="3" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column v-if="billType === 1" label="实盘数" width="130">
            <template #default="{ row }">
              <el-input-number v-model="row.actualQty" :controls="false" :precision="3" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column label="成本价" width="130">
            <template #default="{ row }">
              <el-input-number v-model="row.costPrice" :controls="false" :precision="2" style="width: 100%" />
            </template>
          </el-table-column>
          <el-table-column width="70" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-button style="margin-top: 10px" plain :icon="Plus" @click="addRow">添加明细</el-button>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ billType: number | string }>()
const billType = Number(props.billType || 2)
const user = useUserStore()
const names: Record<number, string> = { 1: '盘点单', 2: '采购单', 3: '采购退货单', 4: '转仓单', 5: '领用单', 6: '报损单', 7: '调整单', 8: '成本变更单', 9: '调拨单', 10: '调拨差异单', 11: '要货单' }
const typeName = computed(() => names[billType] || '库存单据')
const rows = ref<any[]>([])
const total = ref(0)
const pending = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const warehouses = ref<any[]>([])
const suppliers = ref<any[]>([])
const materials = ref<any[]>([])
const canWrite = computed(() => user.hasPerm('inventory:bill:purchase'))
const form = reactive<any>({ warehouseId: undefined, targetWarehouseId: undefined, supplierId: undefined, remark: '', items: [] })

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function statusName(s: any) {
  return { 0: '草稿', 1: '待审核', 2: '已审核', 3: '已执行' }[Number(s)] || '-'
}
function statusType(s: any) {
  return Number(s) === 1 ? 'warning' : Number(s) === 3 ? 'success' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/inventory/bills/page', { params: { billType, keyword: keyword.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value } })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
    pending.value = rows.value.filter((r) => r.status === 1).length
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  if (user.hasPerm('inventory:warehouse:list')) warehouses.value = (await http.get('/crud/inv_warehouse/options')) as any
  if (user.hasPerm('inventory:supplier:list')) suppliers.value = (await http.get('/crud/inv_supplier/options')) as any
  if (user.hasPerm('inventory:material:list')) materials.value = (await http.get('/crud/inv_material/options')) as any
}

function openCreate() {
  form.warehouseId = warehouses.value[0] ? Number(warehouses.value[0].value) : undefined
  form.targetWarehouseId = undefined
  form.supplierId = undefined
  form.remark = ''
  form.items = [{ materialId: undefined, qty: 1, actualQty: 0, costPrice: 0 }]
  dialog.value = true
}

function addRow() {
  form.items.push({ materialId: undefined, qty: 1, actualQty: 0, costPrice: 0 })
}

function fillCost(row: any, v: any) {
  const hit = materials.value.find((m) => String(m.value) === String(v))
  if (hit?.costPrice) row.costPrice = Number(hit.costPrice)
}

async function save() {
  if (!form.warehouseId) {
    ElMessage.warning('请选择仓库')
    return
  }
  const items = form.items.filter((i: any) => i.materialId && Number(i.qty) !== 0)
  if (!items.length) {
    ElMessage.warning('请添加明细')
    return
  }
  saving.value = true
  try {
    await http.post('/inventory/bills', {
      billType,
      warehouseId: form.warehouseId,
      targetWarehouseId: form.targetWarehouseId,
      supplierId: form.supplierId,
      remark: form.remark,
      items
    })
    ElMessage.success('单据已提交，等待审核')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function audit(row: any) {
  await ElMessageBox.confirm(`确认审核单据 ${row.bill_no}？审核后将立即更新库存。`, '审核确认', { type: 'warning' })
  await http.post(`/inventory/bills/${row.id}/audit`)
  ElMessage.success('审核成功，库存已更新')
  load()
}

watch(() => props.billType, load)
onMounted(async () => {
  await loadOptions()
  load()
})
</script>
