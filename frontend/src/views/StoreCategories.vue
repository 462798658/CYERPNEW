<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>菜品分类</h2>
        <p>共 {{ total }} 个分类 · 维护分类层级、排序与启停状态，收银端点餐按此分类分页签</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增</el-button>
        <el-button :icon="Upload" :disabled="!canImport" @click="openImport">导入分类</el-button>
        <el-button :icon="Download" :disabled="!canSort || !dirty" :type="dirty ? 'primary' : 'default'"
                   :loading="savingSort" @click="submitSort">保存排序</el-button>
      </div>
    </div>

    <el-alert v-if="dirty" type="warning" show-icon :closable="false" style="margin-bottom: 12px"
              title="排序已变更，请点击保存排序"
              description="未保存前仅在本页生效，离开页面将丢弃排序改动" />

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="请输入关键字" clearable style="width: 220px"
                  @keyup.enter="load" />
        <el-button type="primary" :icon="Search" @click="load">查询</el-button>
        <div class="spacer" />
        <el-select v-model="statusFilter" style="width: 130px" @change="load">
          <el-option label="全部" :value="-1" />
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table ref="tableRef" v-loading="loading" :data="tableData" row-key="id" default-expand-all
                  :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
                  :row-class-name="rowClassName">
          <el-table-column label="分类名称" min-width="320">
            <template #default="{ row }">
              <div class="name-cell" @dragover.prevent="onDragOver(row, $event)"
                   @drop.prevent="onDrop(row, $event)">
                <span class="cat-name">{{ row.categoryName }}</span>
                <template v-if="row.virtual">
                  <el-tag type="success" effect="light" size="small">启用</el-tag>
                  <span v-if="!row.children?.length" class="muted" style="font-size: 12px">
                    暂无分类，点击新增或导入分类快速创建
                  </span>
                </template>
                <span v-else-if="row.status === 1 && row.effectiveStatus === 0" class="muted"
                      style="font-size: 12px">（上级停用）</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="排序" width="110">
            <template #default="{ row }">
              <el-tooltip v-if="!row.virtual" content="按住拖动排序" placement="top" :show-after="250">
                <span class="drag-handle" draggable="true" @dragstart="onDragStart(row, $event)"
                      @dragend="onDragEnd">
                  <svg viewBox="0 0 16 16" width="14" height="14" aria-hidden="true">
                    <rect x="2" y="2.4" width="12" height="1.4" rx="0.7" fill="currentColor" />
                    <rect x="2" y="6" width="12" height="1.4" rx="0.7" fill="currentColor" />
                    <rect x="2" y="9.6" width="12" height="1.4" rx="0.7" fill="currentColor" />
                    <rect x="2" y="13.2" width="12" height="1.4" rx="0.7" fill="currentColor" />
                  </svg>
                </span>
              </el-tooltip>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="140">
            <template #default="{ row }">
              <el-tag v-if="row.virtual" type="success" effect="light">启用</el-tag>
              <el-tag v-else :type="row.status === 1 ? 'success' : 'info'" effect="light">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="菜品数" width="100">
            <template #default="{ row }">
              <span v-if="row.virtual" class="muted">—</span>
              <span v-else>{{ row.dishCount || 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="210" fixed="right">
            <template #default="{ row }">
              <template v-if="!row.virtual">
                <el-button link type="primary" :disabled="!canUpdate" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" :disabled="!canDelete" @click="removeOne(row)">删除</el-button>
                <el-button link :type="row.status === 1 ? 'warning' : 'success'" :disabled="!canStatus"
                           @click="toggleStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
              </template>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="formDialog" :title="editing ? '编辑分类' : '新增分类'" width="480px"
               :close-on-click-modal="false" destroy-on-close @closed="editing = null">
      <el-form label-width="90px">
        <el-form-item label="分类名称" required>
          <el-input v-model="form.categoryName" maxlength="20" show-word-limit placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="上级分类">
          <el-tree-select v-model="form.parentId" :data="parentOptions" check-strictly clearable
                          :render-after-expand="false" placeholder="不选则挂在一级分类（根）下"
                          style="width: 100%" />
          <div class="muted" style="font-size: 12px; line-height: 1.6; margin-top: 4px">
            最多支持三级分类，不可选择自身或自己的子分类
          </div>
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortNo" :min="0" :controls="false" style="width: 100%"
                           placeholder="默认同级末尾" />
          <div class="muted" style="font-size: 12px; line-height: 1.6; margin-top: 4px">
            留空默认同级最大值 +1，列表顺序通过拖拽调整
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <el-button @click="formDialog = false">取消</el-button>
          <el-button type="primary" :loading="saving" @click="save">保存</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="importDialog" title="菜品分类导入" width="560px"
               :close-on-click-modal="false" :before-close="beforeImportClose">
      <div style="margin-bottom: 10px">请选择导入文件(.xls/.xlsx)：</div>
      <div style="display: flex; gap: 10px; align-items: center">
        <el-input :model-value="fileLabel" readonly placeholder="未选择文件" />
        <el-button :icon="FolderOpened" :disabled="importing" @click="pickFile">…</el-button>
      </div>
      <input ref="fileInput" type="file" accept=".xls,.xlsx" style="display: none" @change="onFileChange" />
      <div class="muted" style="font-size: 12px; line-height: 1.8; margin-top: 10px">
        文件不超过 5MB，单次最多 500 条；分类名称同上级重复、上级分类不存在、超过三级的行会跳过并计入失败明细。
      </div>
      <template #footer>
        <el-button type="primary" :loading="templateLoading" :disabled="importing" @click="downloadTemplate">
          下载导入模板
        </el-button>
        <el-button type="primary" :loading="importing" :disabled="!importFile" @click="doImport">导入</el-button>
        <el-button :disabled="importing" @click="closeImport">取消</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resultDialog" title="导入结果" width="640px">
      <div style="margin-bottom: 10px">
        成功 <b style="color: var(--success)">{{ result.successCount }}</b> 条，失败
        <b style="color: var(--danger)">{{ result.failCount }}</b> 条
      </div>
      <el-table v-if="result.failures?.length" :data="result.failures" size="small" max-height="320">
        <el-table-column prop="row" label="行号" width="80" />
        <el-table-column prop="categoryName" label="分类名称" width="160" />
        <el-table-column prop="reason" label="失败原因" />
      </el-table>
      <div v-else class="muted">全部导入成功</div>
      <template #footer>
        <el-button type="primary" @click="resultDialog = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download, FolderOpened, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const tableRef = ref<any>(null)
const tableData = ref<any[]>([])
const allTree = ref<any[]>([])
const total = ref(0)
const version = ref<number | string>('')
const keyword = ref('')
const statusFilter = ref(1)
const loading = ref(false)
const saving = ref(false)
const savingSort = ref(false)
const dirty = ref(false)
const dirtyParents = ref<Set<number>>(new Set())
const dragRow = ref<any>(null)
const dropTarget = ref<{ id: any; position: 'before' | 'after' } | null>(null)

const formDialog = ref(false)
const editing = ref<any>(null)
const form = reactive<{ categoryName: string; parentId: number | undefined; sortNo: number | undefined }>({
  categoryName: '',
  parentId: undefined,
  sortNo: undefined
})

const importDialog = ref(false)
const importing = ref(false)
const templateLoading = ref(false)
const importFile = ref<File | null>(null)
const fileLabel = ref('')
const fileInput = ref<HTMLInputElement | null>(null)
const resultDialog = ref(false)
const result = reactive<{ successCount: number; failCount: number; failures: any[] }>({
  successCount: 0,
  failCount: 0,
  failures: []
})

const canCreate = computed(() => user.hasPerm('basic:category:create'))
const canUpdate = computed(() => user.hasPerm('basic:category:update'))
const canDelete = computed(() => user.hasPerm('basic:category:delete'))
const canStatus = computed(() => user.hasPerm('basic:category:status'))
const canSort = computed(() => user.hasPerm('basic:category:sort'))
const canImport = computed(() => user.hasPerm('basic:category:import'))

const parentOptions = computed(() => {
  const excludeId = editing.value ? Number(editing.value.id) : 0
  const maxLevel = editing.value ? 3 - subtreeHeight(editing.value) : 2
  const build = (nodes: any[]): any[] => {
    const out: any[] = []
    for (const n of nodes) {
      const id = Number(n.id)
      if (excludeId > 0 && id === excludeId) continue
      const item: any = {
        value: id,
        label: n.categoryName,
        disabled: Number(n.categoryLevel || 1) > maxLevel
      }
      if (n.children?.length) item.children = build(n.children)
      out.push(item)
    }
    return out
  }
  return build(allTree.value)
})

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/dish-categories', {
      params: { status: statusFilter.value, keyword: keyword.value.trim() || undefined }
    })
    version.value = data.version ?? ''
    total.value = Number(data.total || 0)
    tableData.value = [{
      id: '__root__',
      virtual: true,
      categoryName: '全部分类',
      status: 1,
      effectiveStatus: 1,
      children: data.records || []
    }]
    clearDirty()
    expandAll()
  } catch {
    tableData.value = [{ id: '__root__', virtual: true, categoryName: '全部分类', status: 1, effectiveStatus: 1, children: [] }]
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadAll() {
  try {
    const data: any = await http.get('/dish-categories', { params: { status: -1 } })
    allTree.value = data.records || []
  } catch {
    allTree.value = []
  }
}

function reset() {
  keyword.value = ''
  statusFilter.value = 1
  load()
}

function expandAll() {
  nextTick(() => {
    const walk = (nodes: any[]) => {
      for (const n of nodes) {
        if (n.children?.length) {
          tableRef.value?.toggleRowExpansion(n, true)
          walk(n.children)
        }
      }
    }
    walk(tableData.value)
  })
}

function clearDirty() {
  dirty.value = false
  dirtyParents.value = new Set()
  dropTarget.value = null
  dragRow.value = null
}

async function confirmDiscard(): Promise<boolean> {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm('排序未保存，继续操作将丢弃排序改动，是否继续？', '提示', { type: 'warning' })
    clearDirty()
    return true
  } catch {
    return false
  }
}

function findNode(nodes: any[], id: any): any {
  for (const n of nodes) {
    if (String(n.id) === String(id)) return n
    if (n.children?.length) {
      const found = findNode(n.children, id)
      if (found) return found
    }
  }
  return null
}

function subtreeHeight(node: any): number {
  const source = findNode(allTree.value, node.id) || node
  return 1 + Math.max(0, ...(source.children || []).map((c: any) => subtreeHeight(c)))
}

function descendants(node: any): number {
  const source = findNode(allTree.value, node.id) || node
  let count = 0
  const walk = (n: any) => {
    for (const c of n.children || []) {
      count += 1
      walk(c)
    }
  }
  walk(source)
  return count
}

function siblingsOf(parentId: number): any[] {
  if (!parentId) return tableData.value[0]?.children || []
  const node = findNode(tableData.value[0]?.children || [], parentId)
  return node?.children || []
}

function rowClassName({ row }: { row: any }) {
  if (dragRow.value && String(row.id) === String(dragRow.value.id)) return 'row-dragging'
  if (dropTarget.value && String(row.id) === String(dropTarget.value.id)) {
    return dropTarget.value.position === 'before' ? 'row-drop-before' : 'row-drop-after'
  }
  return ''
}

function onDragStart(row: any, event: DragEvent) {
  if (row.virtual || !canSort.value) {
    event.preventDefault()
    return
  }
  dragRow.value = row
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    try {
      event.dataTransfer.setData('text/plain', String(row.id))
    } catch {
      // 部分浏览器忽略自定义数据，不影响拖拽
    }
  }
}

function onDragEnd() {
  dragRow.value = null
  dropTarget.value = null
}

function onDragOver(row: any, event: DragEvent) {
  if (!dragRow.value) return
  if (row.virtual || String(row.id) === String(dragRow.value.id)
      || Number(row.parentId) !== Number(dragRow.value.parentId)) {
    dropTarget.value = null
    return
  }
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  dropTarget.value = {
    id: row.id,
    position: event.clientY < rect.top + rect.height / 2 ? 'before' : 'after'
  }
}

function onDrop(row: any, event: DragEvent) {
  event.preventDefault()
  const dragged = dragRow.value
  const target = dropTarget.value
  dragRow.value = null
  dropTarget.value = null
  if (!dragged) return
  if (row.virtual || Number(row.parentId) !== Number(dragged.parentId)) {
    ElMessage.warning('仅支持同级排序')
    return
  }
  const siblings = siblingsOf(Number(dragged.parentId))
  const from = siblings.findIndex((x) => String(x.id) === String(dragged.id))
  if (from < 0) return
  siblings.splice(from, 1)
  let to = siblings.findIndex((x) => String(x.id) === String(row.id))
  if (to < 0) return
  if (target?.position === 'after') to += 1
  siblings.splice(to, 0, dragged)
  markDirty(Number(dragged.parentId))
}

function markDirty(parentId: number) {
  dirty.value = true
  const next = new Set(dirtyParents.value)
  next.add(parentId)
  dirtyParents.value = next
}

async function submitSort() {
  if (!dirty.value) return
  savingSort.value = true
  try {
    for (const parentId of Array.from(dirtyParents.value)) {
      const ids = siblingsOf(parentId).map((r) => Number(r.id))
      const data: any = await http.put('/dish-categories/sort', { parentId, ids, version: version.value })
      version.value = data.version ?? version.value
    }
    clearDirty()
    ElMessage.success('排序已保存')
    await load()
  } catch {
    // 保存失败：回滚为服务端顺序
    clearDirty()
    await load()
  } finally {
    savingSort.value = false
  }
}

async function openCreate() {
  if (!canCreate.value) return
  if (!(await confirmDiscard())) return
  editing.value = null
  form.categoryName = ''
  form.parentId = undefined
  form.sortNo = undefined
  await loadAll()
  formDialog.value = true
}

async function openEdit(row: any) {
  if (!canUpdate.value) return
  if (!(await confirmDiscard())) return
  editing.value = row
  form.categoryName = row.categoryName
  form.parentId = Number(row.parentId) > 0 ? Number(row.parentId) : undefined
  form.sortNo = Number(row.sortNo ?? 0)
  await loadAll()
  formDialog.value = true
}

async function save() {
  const name = form.categoryName.trim()
  if (!name) {
    ElMessage.warning('请输入分类名称')
    return
  }
  if (name.length < 2) {
    ElMessage.warning('分类名称长度需为 2-20 个字')
    return
  }
  const parentId = Number(form.parentId || 0)
  if (editing.value) {
    const oldParentId = Number(editing.value.parentId || 0)
    if (parentId !== oldParentId && Number(editing.value.dishCount || 0) > 0) {
      try {
        await ElMessageBox.confirm(
          `调整上级后，该分类下 ${editing.value.dishCount} 个菜品将跟随变更，是否继续？`, '调整上级确认',
          { type: 'warning' })
      } catch {
        return
      }
    }
  }
  saving.value = true
  try {
    const body: any = {
      categoryName: name,
      parentId,
      sortNo: form.sortNo === undefined || form.sortNo === null ? undefined : Number(form.sortNo)
    }
    if (editing.value) {
      await http.put(`/dish-categories/${editing.value.id}`, body)
      ElMessage.success('保存成功')
    } else {
      await http.post('/dish-categories', body)
      ElMessage.success('新增成功')
    }
    formDialog.value = false
    await Promise.all([load(), loadAll()])
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function removeOne(row: any) {
  if (!canDelete.value) return
  if (!(await confirmDiscard())) return
  try {
    await ElMessageBox.confirm(`确认删除分类“${row.categoryName}”吗？删除后不可恢复。`, '删除确认',
      { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/dish-categories/${row.id}`)
    ElMessage.success('已删除')
    await Promise.all([load(), loadAll()])
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function toggleStatus(row: any) {
  if (!canStatus.value) return
  if (!(await confirmDiscard())) return
  const next = row.status === 1 ? 0 : 1
  if (next === 0) {
    const count = descendants(row)
    const detail = count > 0
      ? `其下 ${count} 个子分类将同时停止展示。`
      : '停用后收银端与扫码点餐不再展示该分类及其菜品。'
    try {
      await ElMessageBox.confirm(`确认停用分类“${row.categoryName}”吗？${detail}`, '停用确认', { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    const data: any = await http.patch(`/dish-categories/${row.id}/status`, { status: next })
    if (data?.warning) ElMessage.warning(data.warning)
    else ElMessage.success(next === 1 ? '已启用' : '已停用')
    await Promise.all([load(), loadAll()])
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function openImport() {
  if (!canImport.value) return
  importFile.value = null
  fileLabel.value = ''
  if (fileInput.value) fileInput.value.value = ''
  importDialog.value = true
}

function pickFile() {
  fileInput.value?.click()
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const name = file.name.toLowerCase()
  if (!name.endsWith('.xls') && !name.endsWith('.xlsx')) {
    ElMessage.warning('请上传 .xls 或 .xlsx 文件')
    input.value = ''
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('文件大小不能超过 5MB')
    input.value = ''
    return
  }
  importFile.value = file
  fileLabel.value = file.name
}

async function downloadTemplate() {
  templateLoading.value = true
  try {
    const blob: any = await http.get('/dish-categories/import-template', { responseType: 'blob' })
    saveBlob(blob, '菜品分类导入模板.xlsx')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    templateLoading.value = false
  }
}

function saveBlob(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  a.click()
  URL.revokeObjectURL(url)
}

async function doImport() {
  if (!importFile.value) {
    ElMessage.warning('请先选择导入文件')
    return
  }
  importing.value = true
  try {
    const fd = new FormData()
    fd.append('file', importFile.value)
    const data: any = await http.post('/dish-categories/import', fd)
    result.successCount = Number(data.successCount || 0)
    result.failCount = Number(data.failCount || 0)
    result.failures = data.failures || []
    importDialog.value = false
    resultDialog.value = true
    await Promise.all([load(), loadAll()])
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    importing.value = false
  }
}

function beforeImportClose(done: () => void) {
  if (importing.value) return
  done()
}

function closeImport() {
  if (importing.value) return
  importDialog.value = false
}

function beforeUnload(event: BeforeUnloadEvent) {
  if (!dirty.value) return
  event.preventDefault()
  event.returnValue = ''
}

onBeforeRouteLeave(async (_to, _from, next) => {
  if (!dirty.value) {
    next()
    return
  }
  try {
    await ElMessageBox.confirm('排序未保存，确认离开？', '提示', { type: 'warning' })
    next()
  } catch {
    next(false)
  }
})

onMounted(() => {
  load()
  loadAll()
  window.addEventListener('beforeunload', beforeUnload)
})

onUnmounted(() => {
  window.removeEventListener('beforeunload', beforeUnload)
})
</script>

<style scoped>
.name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 24px;
  width: 100%;
}

.cat-name {
  font-weight: 500;
}

.drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--muted);
  cursor: grab;
  padding: 2px 6px;
  border-radius: 4px;
}

.drag-handle:hover {
  color: var(--brand);
  background: #fff4ee;
}

.drag-handle:active {
  cursor: grabbing;
}

:deep(.row-dragging) {
  opacity: 0.5;
}

:deep(.row-drop-before td) {
  border-top: 2px solid var(--brand) !important;
}

:deep(.row-drop-after td) {
  border-bottom: 2px solid var(--brand) !important;
}
</style>
