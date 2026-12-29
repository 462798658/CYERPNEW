<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>必点菜设置</h2>
        <p>共 {{ total }} 个必点方案 · 按活动渠道、活动时间与桌台区域配置固定必点菜品，门店仅可查看总部下发方案</p>
      </div>
    </div>

    <section class="panel">
      <div class="toolbar row-one">
        <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增必点菜设置</el-button>
        <el-button :icon="Delete" :disabled="!canDelete || !selection.length" @click="batchRemove">删除</el-button>
        <div class="spacer" />
        <el-select v-if="!user.isStoreScoped" v-model="storeId" clearable filterable placeholder="全部门店"
                   style="width: 160px" @change="search">
          <el-option v-for="s in stores" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
      </div>
      <div class="toolbar row-two">
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期"
                        end-placeholder="结束日期" :clearable="false" style="width: 250px" @change="search" />
        <el-select v-model="statusFilter" style="width: 120px" @change="search">
          <el-option label="全部状态" :value="-1" />
          <el-option label="未开始" :value="1" />
          <el-option label="进行中" :value="2" />
          <el-option label="已停止" :value="3" />
          <el-option label="已过期" :value="4" />
        </el-select>
        <el-input v-model="keyword" placeholder="请输入方案名称" clearable style="width: 220px"
                  @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="muted" style="font-size: 12px">已选 {{ selection.length }} 项</span>
      </div>

      <div class="table-wrap">
        <el-table :data="rows" v-loading="loading" stripe row-key="id"
                  @selection-change="(s: any[]) => (selection = s)" @sort-change="onSortChange">
          <el-table-column type="selection" width="46" fixed="left" />
          <el-table-column label="序号" width="60" fixed="left">
            <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
          </el-table-column>
          <el-table-column prop="planName" label="方案名称" min-width="170" sortable="custom">
            <template #default="{ row }">
              <div class="name-cell">
                <span class="name-text">{{ row.planName }}</span>
                <span class="name-meta">
                  <el-tag v-if="row.storeId > 0" size="small" type="info" effect="plain">{{ row.storeName }}</el-tag>
                  <el-tag v-else size="small" type="warning" effect="plain">总部下发</el-tag>
                </span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="channels" label="活动渠道" min-width="200" sortable="custom" show-overflow-tooltip>
            <template #default="{ row }">{{ row.channelsText || '-' }}</template>
          </el-table-column>
          <el-table-column prop="time" label="时间" width="190" sortable="custom">
            <template #default="{ row }">{{ row.timeText }}</template>
          </el-table-column>
          <el-table-column prop="dishSummary" label="菜品名称" min-width="160" sortable="custom">
            <template #default="{ row }">
              <el-tooltip placement="top" :disabled="!row.dishes?.length">
                <template #content>
                  <div v-for="d in row.dishes" :key="d.id">{{ d.dishName }} × {{ formatQty(d.qty) }}</div>
                </template>
                <span>{{ row.dishSummary }}</span>
              </el-tooltip>
            </template>
          </el-table-column>
          <el-table-column prop="orderType" label="必点类型" width="130" sortable="custom">
            <template #default="{ row }">{{ row.orderTypeName }}</template>
          </el-table-column>
          <el-table-column prop="ruleType" label="必点规则" width="110" sortable="custom">
            <template #default="{ row }">{{ row.ruleTypeName }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="100" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="statusType(row.bizStatus)" effect="light">{{ row.bizStatusName }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" :disabled="!canUpdate || row.readOnly" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" :disabled="!canDelete || row.readOnly" @click="removeOne(row)">删除</el-button>
              <el-button link :type="row.status === 1 ? 'warning' : 'success'" :disabled="!canStatus || row.readOnly"
                         @click="toggleStatus(row)">{{ row.status === 1 ? '停止' : '启用' }}</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无必点方案" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                       background @size-change="load" @current-change="load" />
      </div>
    </section>

    <MustOrderDrawer v-model="drawerVisible" :plan="editing" :store-id="storeId" @saved="load" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import MustOrderDrawer from './mustorder/MustOrderDrawer.vue'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const statusFilter = ref(2)
const storeId = ref('')
const sortField = ref('')
const sortOrder = ref('')
const selection = ref<any[]>([])
const stores = ref<any[]>([])
const drawerVisible = ref(false)
const editing = ref<any>(null)

const today = () => {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}
const dateRange = ref<string[]>([today(), today()])

const canCreate = computed(() => user.hasPerm('basic:mustorder:create'))
const canUpdate = computed(() => user.hasPerm('basic:mustorder:update'))
const canDelete = computed(() => user.hasPerm('basic:mustorder:delete'))
const canStatus = computed(() => user.hasPerm('basic:mustorder:status'))

function statusType(status: number) {
  if (status === 1) return 'warning'
  if (status === 2) return 'success'
  if (status === 3) return 'info'
  return 'danger'
}

function formatQty(v: any) {
  return Number(v || 1).toFixed(2).replace(/\.00$/, '')
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/must-order-plans', {
      params: {
        storeId: storeId.value || undefined,
        status: statusFilter.value,
        keyword: keyword.value.trim() || undefined,
        dateFrom: dateRange.value?.[0] || undefined,
        dateTo: dateRange.value?.[1] || undefined,
        sortField: sortField.value || undefined,
        sortOrder: sortOrder.value || undefined,
        page: pageNum.value,
        size: pageSize.value
      }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadStores() {
  if (user.isStoreScoped) return
  try {
    const list: any = await http.get('/auth/stores')
    stores.value = (list || []).map((s: any) => ({ value: String(s.id), label: s.storeName || s.name }))
  } catch {
    stores.value = []
  }
}

function search() {
  pageNum.value = 1
  load()
}

function reset() {
  keyword.value = ''
  statusFilter.value = 2
  sortField.value = ''
  sortOrder.value = ''
  dateRange.value = [today(), today()]
  search()
}

function onSortChange({ prop, order }: any) {
  if (!order) {
    sortField.value = ''
    sortOrder.value = ''
  } else {
    sortField.value = prop
    sortOrder.value = order === 'ascending' ? 'asc' : 'desc'
  }
  search()
}

function openCreate() {
  editing.value = null
  drawerVisible.value = true
}

function openEdit(row: any) {
  editing.value = { ...row }
  drawerVisible.value = true
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(next === 0
      ? `确认停止必点方案「${row.planName}」？停止后该方案在点餐端不再校验，历史订单保留。`
      : `确认启用必点方案「${row.planName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/must-order-plans/${row.id}/status`, { status: next })
    ElMessage.success(next === 0 ? '已停止' : '已启用')
    load()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除必点方案「${row.planName}」？删除后方案及其必点菜品一并移除。`,
      '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/must-order-plans/${row.id}`)
    ElMessage.success('删除成功')
    load()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 个必点方案？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/must-order-plans/batch', {
      data: { ids: selection.value.map((r) => r.id) }
    })
    ElMessage.success(`已删除 ${data.successCount} 个必点方案`)
    selection.value = []
    load()
  } catch {
    /* 已提示 */
  }
}

onMounted(() => {
  loadStores()
  load()
})
</script>

<style scoped>
.row-one, .row-two { margin-bottom: 10px; }
.name-cell { display: flex; flex-direction: column; gap: 2px; line-height: 1.35; }
.name-text { font-weight: 500; }
.name-meta { display: flex; gap: 4px; }
</style>
