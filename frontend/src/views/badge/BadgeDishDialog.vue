<template>
  <el-dialog :model-value="modelValue" :title="`选择菜品 - ${badge?.badgeName || ''}`" width="1000px" top="6vh"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <div class="picker">
      <aside class="cat-pane">
        <el-input v-model="catKeyword" size="small" placeholder="请输入分类关键字" clearable style="margin-bottom: 8px" />
        <div class="all-row" :class="{ active: !selectedCategory }" @click="selectCategory('')">全部分类</div>
        <el-tree ref="treeRef" :data="categoryTree" node-key="id" highlight-current
                 :props="{ label: 'categoryName', children: 'children' }" :expand-on-click-node="false"
                 default-expand-all :filter-node-method="filterNode"
                 @node-click="(n: any) => selectCategory(String(n.id))">
          <template #default="{ data }">
            <span class="tree-label">{{ data.categoryName }}</span>
          </template>
        </el-tree>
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
        <el-table ref="tableRef" :data="rows" v-loading="loading" height="380" size="small" stripe>
          <el-table-column width="46">
            <template #default="{ row }">
              <el-checkbox :model-value="selected.has(row.id)" :disabled="row.status !== 1"
                           @change="toggle(row)" />
            </template>
          </el-table-column>
          <el-table-column prop="dishName" label="菜品名称" min-width="150">
            <template #default="{ row }">
              <span>{{ row.dishName }}</span>
              <span class="muted code">{{ row.dishCode }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="80" />
          <el-table-column prop="specSummary" label="规格" width="120">
            <template #default="{ row }">{{ row.specSummary || '-' }}</template>
          </el-table-column>
          <el-table-column prop="salePrice" label="售价" width="90" align="right" />
          <el-table-column prop="memberPrice" label="会员价" width="90" align="right" />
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
        <el-tag v-for="d in selectedList" :key="d.id" closable size="small" effect="plain" class="chip"
                @close="toggleById(d.id)">
          {{ d.dishName }}<span v-if="d.status !== 1" class="off-sale">（已下架）</span>
        </el-tag>
        <span v-if="!selectedList.length" class="muted">暂未选择菜品</span>
      </div>
    </div>

    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; badge: any }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const categoryTree = ref<any[]>([])
const catKeyword = ref('')
const selectedCategory = ref('')
const keyword = ref('')
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const saving = ref(false)
const selected = ref<Map<string, any>>(new Map())
const treeRef = ref<any>()

const selectedList = computed(() => [...selected.value.values()])

async function init() {
  keyword.value = ''
  catKeyword.value = ''
  selectedCategory.value = ''
  pageNum.value = 1
  await Promise.all([loadCategories(), loadLinked()])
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

async function loadLinked() {
  if (!props.badge?.id) return
  const map = new Map<string, any>()
  let page = 1
  try {
    while (page <= 50) {
      const data: any = await http.get(`/dish-badges/${props.badge.id}/dishes`, { params: { page, size: 200 } })
      for (const r of data.records || []) map.set(String(r.id), r)
      const loaded = page * 200
      if (loaded >= Number(data.total || 0)) break
      page += 1
    }
  } catch {
    /* 已提示 */
  }
  selected.value = map
}

async function loadDishes() {
  loading.value = true
  try {
    const data: any = await http.get('/dish-badges/dish-options', {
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

function toggle(row: any) {
  const map = new Map(selected.value)
  const key = String(row.id)
  if (map.has(key)) map.delete(key)
  else map.set(key, row)
  selected.value = map
}

function toggleById(id: string) {
  const map = new Map(selected.value)
  map.delete(String(id))
  selected.value = map
}

function clearSelected() {
  selected.value = new Map()
}

async function save() {
  saving.value = true
  try {
    await http.put(`/dish-badges/${props.badge.id}/dishes`, {
      dishIds: [...selected.value.keys()]
    })
    ElMessage.success(`已保存，当前关联 ${selected.value.size} 个菜品`)
    emit('saved')
    close(false)
  } catch {
    /* 已提示 */
  } finally {
    saving.value = false
  }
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
.tree-label { font-size: 13px; }
.cat-empty { font-size: 12px; color: var(--el-text-color-secondary); padding: 4px 8px; }
.dish-pane { flex: 1; min-width: 0; }
.dish-pane .toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.code { font-size: 12px; margin-left: 6px; }
.pager { display: flex; justify-content: flex-end; margin-top: 8px; }
.selected-bar { margin-top: 12px; border-top: 1px dashed var(--el-border-color); padding-top: 8px; }
.selected-head { display: flex; align-items: center; gap: 12px; font-size: 13px; margin-bottom: 6px; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; max-height: 90px; overflow: auto; }
.chip { max-width: 220px; }
.off-sale { color: var(--el-color-warning); }
</style>
