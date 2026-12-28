<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>规格设置</h2>
        <p>共 {{ total }} 个规格 · 维护菜品多规格可选择的规格字典，仅管理名称、排序号与状态</p>
      </div>
    </div>

    <section class="panel">
      <div class="toolbar row-one">
        <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增规格</el-button>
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
          <el-table-column prop="specName" label="规格名称" min-width="200" sortable="custom">
            <template #default="{ row }">
              <div class="name-cell">
                <span class="spec-name">{{ row.specName }}</span>
                <el-tag v-if="row.storeId === 0" size="small" effect="plain" type="warning">总部通用</el-tag>
                <el-tag v-else size="small" effect="plain" type="info">{{ row.storeName || '门店自建' }}</el-tag>
              </div>
              <div v-if="row.refCount > 0" class="muted desc-line">已被 {{ row.refCount }} 个菜品引用</div>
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
          <template #empty><el-empty description="暂无规格" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                       background @size-change="load" @current-change="load" />
      </div>
    </section>

    <SpecDrawer v-model="drawerVisible" :spec="editing" :store-id="storeId" @saved="load" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import SpecDrawer from './spec/SpecDrawer.vue'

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

const canCreate = computed(() => user.hasPerm('basic:spec:create'))
const canUpdate = computed(() => user.hasPerm('basic:spec:update'))
const canDelete = computed(() => user.hasPerm('basic:spec:delete'))
const canStatus = computed(() => user.hasPerm('basic:spec:status'))

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/specs', {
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
      ? `确认停用「${row.specName}」？停用后菜品多规格、套餐与点单的新增选择中不再展示，历史数据保留。`
      : `确认启用「${row.specName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/specs/${row.id}/status`, { status: next })
    ElMessage.success(next === 0 ? '已停用' : '已启用')
    load()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除规格「${row.specName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/specs/${row.id}`)
    ElMessage.success('删除成功')
    load()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 个规格？存在被菜品引用的规格时整批不删除。`,
      '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/specs/batch', { data: { ids: selection.value.map((r) => r.id) } })
    ElMessage.success(`已删除 ${data.successCount} 个规格`)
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
.spec-name { font-weight: 500; }
.desc-line { font-size: 12px; margin-top: 2px; }
</style>
