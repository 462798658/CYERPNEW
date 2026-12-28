<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>单位设置</h2>
        <p>共 {{ total }} 个单位 · 维护菜品、商品、套餐等业务可选择的计量单位</p>
      </div>
    </div>

    <section class="panel">
      <div class="toolbar row-one">
        <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增单位</el-button>
        <el-button :icon="Delete" :disabled="!canDelete || !selection.length" @click="batchRemove">删除</el-button>
        <div class="spacer" />
        <el-select v-if="!user.isStoreScoped" v-model="storeId" clearable filterable placeholder="全部门店"
                   style="width: 160px" @change="search">
          <el-option v-for="s in stores" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-select v-model="statusFilter" style="width: 120px" @change="search">
          <el-option label="全部" :value="-1" />
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </div>
      <div class="toolbar row-two">
        <el-input v-model="keyword" placeholder="请输入查询信息" clearable style="width: 260px"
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
          <el-table-column prop="unitName" label="单位名称" min-width="200" sortable="custom">
            <template #default="{ row }">
              <div class="name-cell">
                <span class="unit-name">{{ row.unitName }}</span>
                <el-tag v-if="row.storeId === 0" size="small" effect="plain" type="warning">总部通用</el-tag>
                <el-tag v-else size="small" effect="plain" type="info">{{ row.storeName || '门店自建' }}</el-tag>
              </div>
              <div v-if="row.refCount > 0" class="muted desc-line">
                已被 {{ row.dishRefCount }} 个菜品{{ row.materialRefCount ? `、${row.materialRefCount} 个原料` : '' }}引用
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="sortNo" label="排序号" width="110" align="center" sortable="custom" />
          <el-table-column prop="status" label="状态" width="110" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" :disabled="!canUpdate || row.readOnly" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" :disabled="!canDelete || row.readOnly" @click="removeOne(row)">删除</el-button>
              <el-button link :type="row.status === 1 ? 'warning' : 'success'" :disabled="!canStatus || row.readOnly"
                         @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无单位" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                       background @size-change="load" @current-change="load" />
      </div>
    </section>

    <UnitDrawer v-model="drawerVisible" :unit="editing" :store-id="storeId" @saved="load" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import UnitDrawer from './unit/UnitDrawer.vue'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const statusFilter = ref(1)
const storeId = ref('')
const sortField = ref('')
const sortOrder = ref('')
const selection = ref<any[]>([])
const stores = ref<any[]>([])
const drawerVisible = ref(false)
const editing = ref<any>(null)

const canCreate = computed(() => user.hasPerm('basic:unit:create'))
const canUpdate = computed(() => user.hasPerm('basic:unit:update'))
const canDelete = computed(() => user.hasPerm('basic:unit:delete'))
const canStatus = computed(() => user.hasPerm('basic:unit:status'))

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/units', {
      params: {
        storeId: storeId.value || undefined,
        status: statusFilter.value,
        keyword: keyword.value.trim() || undefined,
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
    stores.value = (list || []).map((s: any) => ({
      value: String(s.id),
      label: s.storeName || s.name
    }))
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
  statusFilter.value = 1
  sortField.value = ''
  sortOrder.value = ''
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
      ? `确认停用「${row.unitName}」？停用后新增单据与下拉中不再可选，历史数据保留。`
      : `确认启用「${row.unitName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/units/${row.id}/status`, { status: next })
    ElMessage.success(next === 0 ? '已停用' : '已启用')
    load()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除单位「${row.unitName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/units/${row.id}`)
    ElMessage.success('删除成功')
    load()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 个单位？存在被引用的单位时整批不删除。`,
      '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/units/batch', { data: { ids: selection.value.map((r) => r.id) } })
    ElMessage.success(`已删除 ${data.successCount} 个单位`)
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
.name-cell { display: flex; align-items: center; gap: 6px; }
.unit-name { font-weight: 500; }
.desc-line { font-size: 12px; margin-top: 2px; }
</style>
