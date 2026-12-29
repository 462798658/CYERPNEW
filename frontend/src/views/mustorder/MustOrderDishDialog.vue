<template>
  <el-dialog :model-value="modelValue" title="选择必点菜品" width="min(1020px, 94vw)" top="6vh"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <div class="picker">
      <aside class="cat-pane">
        <el-input v-model="catKeyword" size="small" placeholder="请输入分类关键字" clearable style="margin-bottom: 8px" />
        <div class="all-row" :class="{ active: !selectedCategory }" @click="selectCategory('')">全部分类</div>
        <el-tree ref="treeRef" :data="categoryTree" node-key="id" highlight-current
                 :props="{ label: 'categoryName', children: 'children' }" :expand-on-click-node="false"
                 default-expand-all :filter-node-method="filterNode"
                 @node-click="(n: any) => selectCategory(String(n.id))" />
        <div v-if="!categoryTree.length" class="cat-empty">暂无分类</div>
      </aside>

      <section class="dish-pane">
        <div class="toolbar">
          <el-input v-model="keyword" size="small" placeholder="请输入条码/品名" clearable style="width: 220px"
                    @keyup.enter="search" />
          <el-button type="primary" size="small" :icon="Search" @click="search">查询</el-button>
          <el-button size="small" :icon="Refresh" @click="resetQuery">重置</el-button>
          <span class="muted" style="font-size: 12px">仅在售菜品可选</span>
        </div>
        <el-table :data="rows" v-loading="loading" height="min(360px, 40vh)" size="small" stripe>
          <el-table-column width="46">
            <template #default="{ row }">
              <el-checkbox :model-value="selected.has(String(row.dishId))" @change="toggle(row)" />
            </template>
          </el-table-column>
          <el-table-column prop="dishName" label="菜品名称" min-width="150">
            <template #default="{ row }">
              <span>{{ row.dishName }}</span>
              <span class="muted code">{{ row.dishCode }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="70" />
          <el-table-column prop="specSummary" label="规格" width="120">
            <template #default="{ row }">{{ row.specSummary || '-' }}</template>
          </el-table-column>
          <el-table-column prop="salePrice" label="售价" width="86" align="right">
            <template #default="{ row }">¥{{ money(row.salePrice) }}</template>
          </el-table-column>
          <el-table-column prop="memberPrice" label="会员价" width="86" align="right">
            <template #default="{ row }">¥{{ money(row.memberPrice) }}</template>
          </el-table-column>
          <el-table-column label="必点数量" width="120" align="center">
            <template #default="{ row }">
              <el-input-number v-if="selected.has(String(row.dishId))" :model-value="qtyOf(row.dishId)"
                               :min="0.01" :precision="2" :step="1" :controls="false" size="small"
                               style="width: 90px" @change="(v: any) => setQty(row, v)" />
              <span v-else class="muted">-</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无菜品" :image-size="60" /></template>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         small background @size-change="loadDishes" @current-change="loadDishes" />
        </div>
      </section>
    </div>

    <div class="selected-bar">
      <div class="selected-head">
        <span>已选择 <b>{{ selectedList.length }}</b> 个菜品</span>
        <el-button link type="danger" :disabled="!selectedList.length" @click="clearSelected">清空</el-button>
      </div>
      <div class="chips">
        <el-tag v-for="d in selectedList" :key="d.dishId" closable size="small" effect="plain" class="chip"
                @close="toggleById(d.dishId)">
          {{ d.dishName }} × {{ formatQty(d.qty) }}
        </el-tag>
        <span v-if="!selectedList.length" class="muted">暂未选择菜品</span>
      </div>
    </div>

    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" @click="confirm">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; selectedDishes?: any[] }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; confirm: [any[]] }>()

const categoryTree = ref<any[]>([])
const catKeyword = ref('')
const selectedCategory = ref('')
const keyword = ref('')
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const selected = ref<Map<string, any>>(new Map())
const treeRef = ref<any>()

const selectedList = computed(() => [...selected.value.values()])

function money(v: any) {
  return Number(v || 0).toFixed(2)
}

function formatQty(v: any) {
  return Number(v || 1).toFixed(2).replace(/\.00$/, '')
}

async function init() {
  keyword.value = ''
  catKeyword.value = ''
  selectedCategory.value = ''
  pageNum.value = 1
  const map = new Map<string, any>()
  for (const d of props.selectedDishes || []) {
    map.set(String(d.dishId), { ...d, qty: Number(d.qty || 1) })
  }
  selected.value = map
  await loadCategories()
  loadDishes()
}

async function loadCategories() {
  try {
    const data: any = await http.get('/dish-categories', { params: { status: 1 } })
    categoryTree.value = data.records || []
  } catch {
    categoryTree.value = []
  }
}

async function loadDishes() {
  loading.value = true
  try {
    const data: any = await http.get('/must-order-plans/dish-options', {
      params: {
        categoryId: selectedCategory.value || undefined,
        keyword: keyword.value.trim() || undefined,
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

function search() {
  pageNum.value = 1
  loadDishes()
}

function resetQuery() {
  keyword.value = ''
  selectedCategory.value = ''
  catKeyword.value = ''
  treeRef.value?.setCurrentKey(null)
  nextTick(() => treeRef.value?.filter(''))
  search()
}

function selectCategory(id: string) {
  selectedCategory.value = id
  search()
}

function filterNode(value: string, data: any) {
  if (!value) return true
  return String(data.categoryName || '').includes(value)
}

function qtyOf(dishId: any) {
  return Number(selected.value.get(String(dishId))?.qty || 1)
}

function setQty(row: any, value: any) {
  const key = String(row.dishId)
  const item = selected.value.get(key)
  if (!item) return
  const qty = Number(value || 0)
  if (!(qty > 0)) {
    ElMessage.warning('必点数量必须大于 0')
    return
  }
  const map = new Map(selected.value)
  map.set(key, { ...item, qty })
  selected.value = map
}

function toggle(row: any) {
  const map = new Map(selected.value)
  const key = String(row.dishId)
  if (map.has(key)) map.delete(key)
  else {
    map.set(key, {
      dishId: String(row.dishId),
      dishName: row.dishName,
      unitName: row.unitName || '',
      specSummary: row.specSummary || '',
      qty: 1
    })
  }
  selected.value = map
}

function toggleById(dishId: any) {
  const map = new Map(selected.value)
  map.delete(String(dishId))
  selected.value = map
}

function clearSelected() {
  selected.value = new Map()
}

function confirm() {
  if (!selected.value.size) {
    ElMessage.warning('请至少选择一个必点菜品')
    return
  }
  emit('confirm', selectedList.value.map((d) => ({ ...d, qty: Number(d.qty || 1) })))
  close(false)
}

function close(v = false) {
  emit('update:modelValue', v)
}
</script>

<style scoped>
.picker { display: flex; gap: 12px; }
.cat-pane { width: 210px; border-right: 1px solid var(--el-border-color-lighter); padding-right: 10px; }
.all-row { padding: 4px 8px; border-radius: 4px; cursor: pointer; font-size: 13px; margin-bottom: 4px; }
.all-row.active { background: var(--el-color-primary-light-9); color: var(--el-color-primary); }
.cat-empty { font-size: 12px; color: var(--el-text-color-secondary); padding: 4px 8px; }
.dish-pane { flex: 1; min-width: 0; }
.dish-pane .toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.code { font-size: 12px; margin-left: 6px; }
.pager { display: flex; justify-content: flex-end; margin-top: 8px; }
.selected-bar { margin-top: 12px; border-top: 1px dashed var(--el-border-color); padding-top: 8px; }
.selected-head { display: flex; align-items: center; gap: 12px; font-size: 13px; margin-bottom: 6px; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; max-height: 90px; overflow: auto; }
.chip { max-width: 240px; }
</style>
