<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>做法设置</h2>
        <p>共 {{ total }} 条做法 · 维护公共做法库与做法分组，菜品资料按分组引用做法</p>
      </div>
    </div>

    <div class="practice-layout">
      <aside class="panel group-panel">
        <div class="group-head">
          <span>做法组</span>
          <el-button link type="primary" :icon="Plus" :disabled="!canCreate" @click="openGroupDialog(null)">新增</el-button>
        </div>
        <div class="group-item" :class="{ active: activeGroup === '' }" @click="selectGroup('')">
          <span class="group-name">全部</span>
          <span class="group-count">{{ groupsTotal }}</span>
        </div>
        <div v-for="g in groups" :key="g.id" class="group-item" :class="{ active: activeGroup === String(g.id) }"
             @click="selectGroup(String(g.id))">
          <div class="group-main">
            <span class="group-name">{{ g.groupName }}</span>
            <el-tag v-if="g.storeId > 0" size="small" effect="plain" type="info">{{ g.storeName }}</el-tag>
            <el-tag v-if="g.status === 0" size="small" effect="plain" type="danger">停用</el-tag>
          </div>
          <span class="group-count">{{ g.practiceCount }}</span>
          <span class="group-actions" @click.stop>
            <el-button link type="primary" :icon="Edit" :disabled="!canUpdate || g.readOnly"
                       @click="openGroupDialog(g)" />
            <el-button link type="danger" :icon="Delete" :disabled="!canDelete || g.readOnly"
                       @click="removeGroup(g)" />
          </span>
        </div>
        <div v-if="!groups.length" class="group-empty">暂无做法分组</div>
      </aside>

      <section class="panel practice-main">
        <div class="toolbar row-one">
          <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增做法</el-button>
          <el-button type="primary" :icon="Sort" :disabled="!canSort" @click="sortVisible = true">做法排序</el-button>
          <el-button :icon="Upload" :disabled="!canImport" @click="importVisible = true">导入做法</el-button>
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
          <el-table v-loading="loading" :data="rows" stripe row-key="id"
                    @selection-change="(s: any[]) => (selection = s)" @sort-change="onSortChange">
            <el-table-column type="selection" width="46" fixed="left" />
            <el-table-column label="序号" width="60" fixed="left">
              <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="practiceName" label="做法名称" min-width="180" sortable="custom">
              <template #default="{ row }">
                <div class="name-cell">
                  <span class="practice-name">{{ row.practiceName }}</span>
                  <el-tag v-if="row.storeId === 0" size="small" effect="plain" type="warning">总部通用</el-tag>
                  <el-tag v-else size="small" effect="plain" type="info">门店自建</el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="groupName" label="做法分组" width="140" sortable="custom">
              <template #default="{ row }">{{ row.groupName || '—' }}</template>
            </el-table-column>
            <el-table-column prop="addType" label="加价类型" width="100" sortable="custom">
              <template #default="{ row }">
                <el-tag size="small" effect="plain"
                        :type="row.addType === 1 ? 'danger' : row.addType === 2 ? 'success' : 'info'">
                  {{ row.addTypeName }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="addAmount" label="加价金额" width="110" align="right" sortable="custom">
              <template #default="{ row }">
                <span v-if="row.addType === 0" class="muted">—</span>
                <span v-else class="price">{{ row.addType === 2 ? '-' : '+' }}{{ money(row.addAmount) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="posCode" label="点菜宝编码" width="130" sortable="custom">
              <template #default="{ row }">{{ row.posCode || '—' }}</template>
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
            <template #empty><el-empty description="暂无做法" :image-size="80" /></template>
          </el-table>
        </div>
        <div class="pager">
          <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                         background @size-change="load" @current-change="load" />
        </div>
      </section>
    </div>

    <PracticeDrawer v-model="drawerVisible" :practice="editingRow" :groups="groups" :default-group-id="activeGroup"
                    :store-id="storeId" @saved="onSaved" />
    <PracticeGroupDialog v-model="groupDialogVisible" :group="editingGroup" :store-id="storeId"
                         @saved="onGroupSaved" />
    <PracticeSortDialog v-model="sortVisible" :groups="groups" :stores="stores" :store-id="storeId"
                        @saved="load" />
    <PracticeImportDialog v-model="importVisible" :store-id="storeId" @saved="onImportSaved" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Edit, Plus, Refresh, Search, Sort, Upload } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import PracticeDrawer from './practice/PracticeDrawer.vue'
import PracticeGroupDialog from './practice/PracticeGroupDialog.vue'
import PracticeSortDialog from './practice/PracticeSortDialog.vue'
import PracticeImportDialog from './practice/PracticeImportDialog.vue'

const user = useUserStore()
const groups = ref<any[]>([])
const groupsTotal = ref(0)
const stores = ref<any[]>([])
const activeGroup = ref('')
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

const drawerVisible = ref(false)
const editingRow = ref<any>(null)
const groupDialogVisible = ref(false)
const editingGroup = ref<any>(null)
const sortVisible = ref(false)
const importVisible = ref(false)

const canCreate = computed(() => user.hasPerm('basic:practice:create'))
const canUpdate = computed(() => user.hasPerm('basic:practice:update'))
const canDelete = computed(() => user.hasPerm('basic:practice:delete'))
const canStatus = computed(() => user.hasPerm('basic:practice:status'))
const canSort = computed(() => user.hasPerm('basic:practice:sort'))
const canImport = computed(() => user.hasPerm('basic:practice:import'))

function money(v: any) {
  return Number(v || 0).toFixed(2)
}

async function loadGroups() {
  try {
    const data: any = await http.get('/practice-groups', { params: { storeId: storeId.value || undefined } })
    groups.value = data.groups || []
    groupsTotal.value = Number(data.total || 0)
    stores.value = data.stores || stores.value
  } catch {
    groups.value = []
    groupsTotal.value = 0
  }
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/practices', {
      params: {
        groupId: activeGroup.value || undefined,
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

function selectGroup(id: string) {
  activeGroup.value = id
  search()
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
  editingRow.value = null
  drawerVisible.value = true
}

function openEdit(row: any) {
  editingRow.value = { ...row }
  drawerVisible.value = true
}

function onSaved() {
  drawerVisible.value = false
  load()
  loadGroups()
}

function openGroupDialog(group: any) {
  editingGroup.value = group
  groupDialogVisible.value = true
}

function onGroupSaved() {
  groupDialogVisible.value = false
  loadGroups()
  load()
}

async function removeGroup(group: any) {
  try {
    await ElMessageBox.confirm(`确认删除做法分组「${group.groupName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/practice-groups/${group.id}`)
    ElMessage.success('删除成功')
    if (activeGroup.value === String(group.id)) activeGroup.value = ''
    await loadGroups()
    load()
  } catch {
    /* 已提示 */
  }
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(next === 0 ? `确认停用「${row.practiceName}」？停用后点餐端与该做法选择弹窗不再展示。`
      : `确认启用「${row.practiceName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/practices/${row.id}/status`, { status: next })
    ElMessage.success(next === 0 ? '已停用' : '已启用')
    load()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  const refs = Number(row.refCount || 0)
  const content = refs > 0
    ? `该做法已被 ${refs} 个菜品引用，删除后菜品将不再展示，建议改为停用。\n仍要删除？`
    : `确认删除做法「${row.practiceName}」？`
  try {
    await ElMessageBox.confirm(content, refs > 0 ? '删除确认' : '提示', {
      type: 'warning',
      confirmButtonText: refs > 0 ? '仍要删除' : '确定'
    })
  } catch {
    return
  }
  try {
    await http.delete(`/practices/${row.id}`, { params: { force: refs > 0 ? true : undefined } })
    ElMessage.success('删除成功')
    await loadGroups()
    load()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 条做法？被菜品引用的做法会被跳过。`,
      '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/practices/batch', { data: { ids: selection.value.map((r) => r.id) } })
    if (data.failCount > 0) {
      const lines = (data.failures || []).map((f: any) => `${f.practiceName || f.row}：${f.reason}`).join('\n')
      await ElMessageBox.alert(`成功删除 ${data.successCount} 条，失败 ${data.failCount} 条\n${lines}`, '删除结果')
    } else {
      ElMessage.success(`已删除 ${data.successCount} 条做法`)
    }
    selection.value = []
    await loadGroups()
    load()
  } catch {
    /* 已提示 */
  }
}

function onImportSaved() {
  importVisible.value = false
  loadGroups()
  load()
}

onMounted(() => {
  loadGroups()
  load()
})
</script>

<style scoped>
.practice-layout { display: grid; grid-template-columns: 240px 1fr; gap: 14px; align-items: start; }
.group-panel { padding: 12px 10px; min-height: 520px; }
.group-head {
  display: flex; align-items: center; justify-content: space-between;
  font-weight: 600; padding: 2px 6px 10px; border-bottom: 1px solid var(--line); margin-bottom: 6px;
}
.group-item {
  display: flex; align-items: center; gap: 6px; padding: 8px 8px; border-radius: 6px; cursor: pointer;
  font-size: 13px; color: var(--text);
}
.group-item:hover { background: #f6f8fc; }
.group-item.active { background: #fff1e8; color: var(--brand); font-weight: 600; }
.group-main { display: flex; align-items: center; gap: 6px; flex: 1; min-width: 0; }
.group-name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.group-count { color: var(--muted); font-size: 12px; }
.group-actions { display: none; gap: 0; }
.group-item:hover .group-actions { display: inline-flex; }
.group-item:hover .group-count { display: none; }
.group-empty { padding: 16px 8px; color: var(--muted); font-size: 12px; }
.practice-main { min-width: 0; }
.row-one, .row-two { margin-bottom: 10px; }
.name-cell { display: flex; align-items: center; gap: 6px; }
.practice-name { font-weight: 500; }
.price { color: var(--brand); font-weight: 600; }
</style>
