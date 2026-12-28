<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>桌台区域</h2>
        <p>共 {{ total }} 个区域 · 维护门店桌台分组与可售菜品分类</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button type="primary" :icon="Plus" :disabled="readOnly || !canCreate" @click="openCreate">新增区域</el-button>
        <el-button :icon="Delete" :disabled="readOnly || !canDelete || selection.length === 0" @click="batchRemove">
          删除
        </el-button>
      </div>
    </div>

    <div v-if="!user.currentStoreId" class="panel" style="padding: 40px">
      <el-empty description="请先选择门店" :image-size="90" />
    </div>

    <template v-else>
      <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
        <div class="toolbar" style="margin-bottom: 0">
          <el-select v-model="statusFilter" style="width: 130px" @change="search">
            <el-option label="全部" :value="-1" />
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-input v-model="keyword" placeholder="请输入查询信息" clearable style="width: 220px"
                    @keyup.enter="search" />
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <span v-if="readOnly" class="muted">门店已停用，仅可查看</span>
        </div>
      </div>

      <div class="panel">
        <div class="table-wrap">
          <el-table ref="tableRef" v-loading="loading" :data="rows" stripe
                    @selection-change="onSelectionChange" @sort-change="onSortChange">
            <el-table-column type="selection" width="46" :selectable="() => !readOnly" />
            <el-table-column label="序号" width="70">
              <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="areaName" label="区域名称" min-width="160" sortable="custom" />
            <el-table-column prop="sortNo" label="排序号" width="110" sortable="custom" />
            <el-table-column prop="status" label="状态" width="110" sortable="custom">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="可售分类" min-width="150">
              <template #default="{ row }">
                <span v-if="row.categoryIds?.length">已选 {{ row.categoryIds.length }} 个分类</span>
                <span v-else class="muted">不限</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="190" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="readOnly || !canUpdate" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" :disabled="readOnly || !canDelete" @click="removeOne(row)">删除</el-button>
                <el-button link :type="row.status === 1 ? 'warning' : 'success'"
                           :disabled="readOnly || !canStatus" @click="toggleStatus(row)">
                  {{ row.status === 1 ? '停用' : '启用' }}
                </el-button>
              </template>
            </el-table-column>
            <template #empty><el-empty description="暂无数据" :image-size="80" /></template>
          </el-table>
        </div>
        <div class="pager">
          <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                         background @size-change="load" @current-change="load" />
        </div>
      </div>
    </template>

    <el-drawer v-model="drawer" :title="editing ? '区域设置-编辑' : '区域设置-新增'" size="520px"
               :before-close="beforeClose" destroy-on-close>
      <el-form label-width="100px" style="padding-right: 8px">
        <el-form-item label="区域名称" required>
          <el-input ref="nameInput" v-model="form.areaName" maxlength="20" show-word-limit
                    placeholder="请输入区域名称" />
        </el-form-item>
        <el-form-item label="排序号" required>
          <el-input-number v-model="form.sortNo" :min="0" :controls="false" style="width: 100%" />
          <div class="muted" style="font-size: 12px; line-height: 1.6">数字越小越靠前，允许重复</div>
        </el-form-item>
        <el-form-item label="可售分类">
          <el-button @click="openCategory">
            {{ form.categoryIds.length ? `已选 ${form.categoryIds.length} 个分类` : '选择分类' }}
          </el-button>
          <div class="muted" style="font-size: 12px; line-height: 1.6">留空表示不限，全店菜品可选</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <el-button @click="drawer = false">取消</el-button>
          <el-button v-if="!editing" :loading="saving" @click="save(true)">保存继续</el-button>
          <el-button type="primary" :loading="saving" @click="save(false)">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-dialog v-model="categoryDialog" title="选择可售菜品分类" width="480px" destroy-on-close
               @opened="syncCategoryChecked">
      <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px">
        <span class="muted">勾选后确认，留空表示不限</span>
        <div>
          <el-button link type="primary" @click="checkAllCategories">全选</el-button>
          <el-button link @click="clearCategories">清空</el-button>
        </div>
      </div>
      <el-tree ref="categoryTreeRef" :data="categoryTree" node-key="id" show-checkbox check-strictly
               default-expand-all :props="{ label: 'name', children: 'children' }" />
      <el-empty v-if="categoryTree.length === 0" description="暂无菜品分类" :image-size="70" />
      <template #footer>
        <el-button @click="categoryDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmCategories">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const statusFilter = ref(1)
const sortField = ref('')
const sortOrder = ref('')
const loading = ref(false)
const saving = ref(false)
const storeStatus = ref(1)
const selection = ref<any[]>([])
const tableRef = ref<any>(null)
const drawer = ref(false)
const editing = ref<any>(null)
const nameInput = ref<any>(null)
const categoryDialog = ref(false)
const categoryTree = ref<any[]>([])
const categoryTreeRef = ref<any>(null)
const form = reactive<{ areaName: string; sortNo: number | undefined; categoryIds: number[] }>({
  areaName: '',
  sortNo: undefined,
  categoryIds: []
})
let snapshot = ''
let skipConfirm = false

const readOnly = computed(() => storeStatus.value !== 1)
const canCreate = computed(() => user.hasPerm('basic:area:create'))
const canUpdate = computed(() => user.hasPerm('basic:area:update'))
const canDelete = computed(() => user.hasPerm('basic:area:delete'))
const canStatus = computed(() => user.hasPerm('basic:area:status'))

async function load() {
  if (!user.currentStoreId) return
  loading.value = true
  try {
    const data: any = await http.get('/store-areas', {
      params: {
        storeId: user.currentStoreId,
        status: statusFilter.value,
        keyword: keyword.value.trim() || undefined,
        sortField: sortField.value || undefined,
        sortOrder: sortOrder.value || undefined,
        pageNum: pageNum.value,
        pageSize: pageSize.value
      }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
    storeStatus.value = Number(data.storeStatus ?? 1)
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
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
  pageNum.value = 1
  tableRef.value?.clearSort()
  load()
}

function onSelectionChange(list: any[]) {
  selection.value = list
}

function onSortChange({ prop, order }: { prop: string; order: string | null }) {
  if (!order) {
    sortField.value = ''
    sortOrder.value = ''
  } else {
    sortField.value = prop
    sortOrder.value = order === 'ascending' ? 'asc' : 'desc'
  }
  pageNum.value = 1
  load()
}

function resetForm() {
  form.areaName = ''
  form.sortNo = undefined
  form.categoryIds = []
  snapshot = JSON.stringify(form)
}

async function defaultSortNo(): Promise<number> {
  try {
    const data: any = await http.get('/store-areas', {
      params: { storeId: user.currentStoreId, status: -1, sortField: 'sortNo', sortOrder: 'desc', pageNum: 1, pageSize: 5 }
    })
    const first = data.records?.[0]
    return Number(first?.sortNo ?? 0) + 1
  } catch {
    return 1
  }
}

async function openCreate() {
  editing.value = null
  resetForm()
  drawer.value = true
  const next = await defaultSortNo()
  if (!form.sortNo) form.sortNo = next
  snapshot = JSON.stringify(form)
  nextTick(() => nameInput.value?.focus())
}

async function openEdit(row: any) {
  editing.value = row
  form.areaName = row.areaName
  form.sortNo = Number(row.sortNo ?? 0)
  form.categoryIds = [...(row.categoryIds || [])].map((x: any) => Number(x))
  snapshot = JSON.stringify(form)
  drawer.value = true
}

function isDirty() {
  return JSON.stringify(form) !== snapshot
}

function beforeClose(done: () => void) {
  if (saving.value) return
  if (skipConfirm || !isDirty()) {
    skipConfirm = false
    done()
    return
  }
  ElMessageBox.confirm('内容未保存，确认离开？', '提示', { type: 'warning' })
    .then(() => {
      skipConfirm = false
      done()
    })
    .catch(() => {})
}

function validate(): boolean {
  const name = form.areaName.trim()
  if (!name) {
    ElMessage.warning('请输入区域名称')
    return false
  }
  if (name.length < 2) {
    ElMessage.warning('区域名称长度需为 2-20 个字')
    return false
  }
  if (form.sortNo === undefined || form.sortNo === null) {
    ElMessage.warning('请输入排序号')
    return false
  }
  if (Number(form.sortNo) < 0) {
    form.sortNo = 0
    ElMessage.warning('排序号不能为负数，已按 0 处理')
  }
  return true
}

async function save(keepOpen: boolean) {
  if (!validate()) return
  saving.value = true
  try {
    const body = {
      storeId: user.currentStoreId,
      areaName: form.areaName.trim(),
      sortNo: Number(form.sortNo),
      categoryIds: form.categoryIds
    }
    if (editing.value) {
      await http.put(`/store-areas/${editing.value.id}`, body)
    } else {
      await http.post('/store-areas', body)
    }
    ElMessage.success('保存成功')
    snapshot = JSON.stringify(form)
    await load()
    if (keepOpen && !editing.value) {
      const next = Number(form.sortNo ?? 0) + 1
      form.areaName = ''
      form.categoryIds = []
      form.sortNo = next
      snapshot = JSON.stringify(form)
      nextTick(() => nameInput.value?.focus())
    } else {
      skipConfirm = true
      drawer.value = false
    }
  } catch {
    // 错误提示由请求拦截器统一处理，保留抽屉便于重试
  } finally {
    saving.value = false
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除区域“${row.areaName}”吗？删除后该区域配置不可恢复。`, '删除确认',
      { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/store-areas/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除选中的 ${selection.value.length} 个区域吗？删除后配置不可恢复。`, '批量删除',
      { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/store-areas/batch', { data: { ids: selection.value.map((r) => r.id) } })
    if (data.failCount > 0) {
      const reasons = (data.failures || []).map((f: any) => `${f.areaName || f.id}：${f.reason}`).join('；')
      ElMessage.warning(`已删除 ${data.successCount} 个，${data.failCount} 个未删除。${reasons}`)
    } else {
      ElMessage.success(`已删除 ${data.successCount} 个`)
    }
    selection.value = []
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  if (next === 0) {
    try {
      await ElMessageBox.confirm(`确认停用区域“${row.areaName}”吗？停用后收银端不再显示该区域。`, '停用确认',
        { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    await http.patch(`/store-areas/${row.id}/status`, { status: next })
    ElMessage.success(next === 1 ? '已启用' : '已停用')
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function loadCategories() {
  try {
    categoryTree.value = ((await http.get('/dish-categories/tree')) as any) || []
  } catch {
    categoryTree.value = []
  }
}

function openCategory() {
  if (!categoryTree.value.length) loadCategories()
  categoryDialog.value = true
}

function syncCategoryChecked() {
  categoryTreeRef.value?.setCheckedKeys(form.categoryIds)
}

function checkAllCategories() {
  const ids: number[] = []
  const walk = (nodes: any[]) => nodes.forEach((n) => { ids.push(Number(n.id)); if (n.children?.length) walk(n.children) })
  walk(categoryTree.value)
  categoryTreeRef.value?.setCheckedKeys(ids)
}

function clearCategories() {
  categoryTreeRef.value?.setCheckedKeys([])
}

function confirmCategories() {
  const ids = (categoryTreeRef.value?.getCheckedKeys() || []).map((x: any) => Number(x))
  form.categoryIds = ids
  categoryDialog.value = false
}

onMounted(() => {
  load()
  loadCategories()
})
</script>
