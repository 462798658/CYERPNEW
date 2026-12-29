<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>一菜多吃设置</h2>
        <p>共 {{ total }} 个吃法 · 维护吃法分组与吃法，配置加价方式、加价金额与出品档口</p>
      </div>
    </div>

    <div class="layout">
      <aside class="panel cat-pane">
        <div class="cat-head">
          <span class="cat-title">吃法组</span>
          <el-button link type="primary" :icon="Plus" :disabled="!canCreate" title="新增吃法分组"
                     @click="openGroupCreate" />
        </div>
        <div class="all-row" :class="{ active: !groupId }" @click="selectGroup('')">
          <span>全部</span>
          <span class="count">{{ allCount }}</span>
        </div>
        <div class="group-list">
          <div v-for="g in groups" :key="g.id" class="group-row" :class="{ active: groupId === g.id }"
               @click="selectGroup(g.id)">
            <span class="group-name" :title="g.groupName">
              {{ g.groupName }}
              <el-tag v-if="g.storeId && g.storeId > 0" size="small" effect="plain" type="info">门店</el-tag>
              <el-tag v-if="g.status === 0" size="small" effect="plain" type="info">停用</el-tag>
            </span>
            <span class="count">{{ g.eatWayCount }}</span>
            <span class="group-ops" @click.stop>
              <el-button link :icon="Edit" size="small" :disabled="!canUpdate || g.readOnly"
                         title="编辑分组" @click="openGroupEdit(g)" />
              <el-button link type="danger" :icon="Delete" size="small" :disabled="!canDelete || g.readOnly"
                         title="删除分组" @click="removeGroup(g)" />
            </span>
          </div>
          <div v-if="!groups.length" class="cat-empty">暂无分组，点右上角 + 新增</div>
        </div>
      </aside>

      <section class="panel main-pane">
        <div class="toolbar">
          <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增吃法</el-button>
          <el-button type="primary" plain :icon="Sort" :disabled="!canSort" @click="openSort">吃法排序</el-button>
          <el-button :icon="Delete" :disabled="!canDelete || !selection.length" @click="batchRemove">删除</el-button>
          <div class="spacer" />
          <el-select v-if="!user.isStoreScoped" v-model="storeId" clearable filterable placeholder="全部门店"
                     style="width: 150px" @change="reloadAll">
            <el-option v-for="s in stores" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
          <el-select v-model="statusFilter" style="width: 120px" @change="search">
            <el-option label="全部" :value="-1" />
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-input v-model="keyword" placeholder="请输入名称" clearable style="width: 200px"
                    @keyup.enter="search" />
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>

        <div class="table-wrap">
          <el-table :data="rows" v-loading="loading" stripe row-key="id"
                    @selection-change="(s: any[]) => (selection = s)" @sort-change="onSortChange">
            <el-table-column type="selection" width="46" fixed="left" />
            <el-table-column label="序号" width="60" fixed="left">
              <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="eatWayName" label="吃法名称" min-width="140" sortable="custom" />
            <el-table-column prop="groupName" label="吃法分组" min-width="120" sortable="custom" />
            <el-table-column prop="addType" label="加价类型" width="110" sortable="custom">
              <template #default="{ row }">{{ row.addTypeName }}</template>
            </el-table-column>
            <el-table-column prop="addAmount" label="加价金额" width="110" align="right" sortable="custom">
              <template #default="{ row }">
                <span :class="{ muted: row.addType === 'none' }">¥ {{ Number(row.addAmount || 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="stationName" label="出品档口" width="130" sortable="custom">
              <template #default="{ row }">
                <span v-if="row.stationName">{{ row.stationName }}</span>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="100" sortable="custom">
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
            <template #empty><el-empty description="暂无吃法" :image-size="80" /></template>
          </el-table>
        </div>
        <div class="pager">
          <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                         background @size-change="load" @current-change="load" />
        </div>
      </section>
    </div>

    <EatWayDialog v-model="dialogVisible" :eat-way="editing" :groups="groups" :default-group-id="groupId"
                  :stations="stations" :store-id="storeId" @saved="reloadAll" />
    <EatWayGroupDialog v-model="groupDialogVisible" :group="editingGroup" :store-id="storeId" @saved="reloadAll" />
    <EatWaySortDialog v-model="sortVisible" :groups="groups" :store-id="storeId" @saved="reloadAll" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Refresh, Search, Sort } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import EatWayDialog from './eatway/EatWayDialog.vue'
import EatWayGroupDialog from './eatway/EatWayGroupDialog.vue'
import EatWaySortDialog from './eatway/EatWaySortDialog.vue'

const user = useUserStore()
const groups = ref<any[]>([])
const rows = ref<any[]>([])
const total = ref(0)
const allCount = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const statusFilter = ref(1)
const storeId = ref('')
const groupId = ref('')
const sortField = ref('')
const sortOrder = ref('')
const selection = ref<any[]>([])
const stores = ref<any[]>([])
const stations = ref<any[]>([])
const dialogVisible = ref(false)
const editing = ref<any>(null)
const groupDialogVisible = ref(false)
const editingGroup = ref<any>(null)
const sortVisible = ref(false)

const canCreate = computed(() => user.hasPerm('basic:eatway:create'))
const canUpdate = computed(() => user.hasPerm('basic:eatway:update'))
const canDelete = computed(() => user.hasPerm('basic:eatway:delete'))
const canStatus = computed(() => user.hasPerm('basic:eatway:status'))
const canSort = computed(() => user.hasPerm('basic:eatway:sort'))

async function loadGroups() {
  try {
    const data: any = await http.get('/eat-way-groups', { params: { storeId: storeId.value || undefined } })
    groups.value = data || []
    allCount.value = groups.value.reduce((sum, g) => sum + Number(g.eatWayCount || 0), 0)
  } catch {
    groups.value = []
    allCount.value = 0
  }
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/eat-ways', {
      params: {
        storeId: storeId.value || undefined,
        groupId: groupId.value || undefined,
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

async function loadStations() {
  try {
    const data: any = await http.get('/output-stations/options', { params: { storeId: storeId.value || undefined } })
    stations.value = data || []
  } catch {
    stations.value = []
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

function reloadAll() {
  loadGroups()
  load()
}

function selectGroup(id: string) {
  groupId.value = id
  pageNum.value = 1
  load()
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
  dialogVisible.value = true
}

function openEdit(row: any) {
  editing.value = { ...row }
  dialogVisible.value = true
}

function openSort() {
  sortVisible.value = true
}

function openGroupCreate() {
  editingGroup.value = null
  groupDialogVisible.value = true
}

function openGroupEdit(g: any) {
  editingGroup.value = { ...g }
  groupDialogVisible.value = true
}

async function removeGroup(g: any) {
  try {
    await ElMessageBox.confirm(`确认删除吃法分组「${g.groupName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/eat-way-groups/${g.id}`)
    ElMessage.success('删除成功')
    if (groupId.value === g.id) groupId.value = ''
    reloadAll()
  } catch {
    /* 已提示 */
  }
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(next === 0
      ? `确认停用吃法「${row.eatWayName}」？停用后菜品资料与点餐端不再展示，历史订单保留。`
      : `确认启用吃法「${row.eatWayName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/eat-ways/${row.id}/status`, { status: next })
    ElMessage.success(next === 0 ? '已停用' : '已启用')
    reloadAll()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除吃法「${row.eatWayName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/eat-ways/${row.id}`)
    ElMessage.success('删除成功')
    reloadAll()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 个吃法？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/eat-ways/batch', { data: { ids: selection.value.map((r) => r.id) } })
    ElMessage.success(`已删除 ${data.successCount} 个吃法`)
    selection.value = []
    reloadAll()
  } catch {
    /* 已提示 */
  }
}

onMounted(() => {
  loadStores()
  loadStations()
  reloadAll()
})
</script>

<style scoped>
.layout { display: flex; gap: 12px; align-items: flex-start; }
.cat-pane { width: 240px; padding: 12px; flex-shrink: 0; }
.cat-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; }
.cat-title { font-weight: 600; font-size: 14px; }
.all-row, .group-row {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 4px;
  cursor: pointer;
  font-size: 13px;
}
.all-row { margin-bottom: 4px; }
.all-row:hover, .group-row:hover { background: var(--el-fill-color-light); }
.all-row.active, .group-row.active { background: var(--el-color-primary-light-9); color: var(--el-color-primary); }
.group-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.group-ops { display: none; }
.group-row:hover .group-ops { display: inline-flex; }
.group-row:hover .count { display: none; }
.count { font-size: 12px; color: var(--el-text-color-secondary); }
.cat-empty { font-size: 12px; color: var(--el-text-color-secondary); padding: 6px 8px; }
.main-pane { flex: 1; min-width: 0; }
.toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 10px; }
</style>
