<template>
  <el-dialog :model-value="modelValue" title="选择菜品" width="980px" :close-on-click-modal="false"
             @update:model-value="(v: boolean) => emit('update:modelValue', v)" @open="onOpen">
    <div class="picker">
      <aside class="picker-cat">
        <div class="cat-title">菜品分类</div>
        <div class="cat-item" :class="{ active: categoryId === '' }" @click="pickCategory('')">全部分类</div>
        <el-tree ref="treeRef" :data="categories" node-key="id" highlight-current
                 :props="{ label: 'categoryName', children: 'children' }" :expand-on-click-node="false"
                 default-expand-all @node-click="(n: any) => pickCategory(String(n.id))" />
      </aside>
      <section class="picker-main">
        <div class="picker-toolbar">
          <el-input v-model="keyword" placeholder="菜品名称 / 编码 / 拼音码" clearable style="width: 240px"
                    @keyup.enter="search" />
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="reset">重置</el-button>
        </div>
        <el-table ref="tableRef" v-loading="loading" :data="rows" size="small" height="330" row-key="id"
                  @selection-change="onSelectionChange">
          <el-table-column type="selection" width="46" />
          <el-table-column prop="dishCode" label="菜品编码" width="100" />
          <el-table-column prop="dishName" label="菜品名称" min-width="150" />
          <el-table-column prop="categoryName" label="分类" width="100" />
          <el-table-column prop="unitName" label="单位" width="64" />
          <el-table-column label="售价" width="90" align="right">
            <template #default="{ row }">¥{{ money(row.price) }}</template>
          </el-table-column>
          <el-table-column label="规格" min-width="150">
            <template #default="{ row }">
              <el-tag v-for="s in row.specs" :key="s.id" size="small" effect="plain" class="spec-tag">
                {{ s.specName }}
              </el-tag>
              <span v-if="!row.specs?.length" class="muted">—</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="没有匹配的菜品" :image-size="60" /></template>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="page" v-model:page-size="size" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         background @size-change="load" @current-change="load" />
        </div>
      </section>
    </div>
    <div class="picked-bar">
      <span>已选 {{ picked.length }} 个菜品</span>
      <el-tag v-for="d in picked" :key="d.id" closable size="small" class="picked-tag"
              @close="togglePick(d)">{{ d.dishName }}</el-tag>
    </div>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" :disabled="!picked.length" @click="confirm">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; categories: any[]; excludeIds?: number[] }>()
const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'confirm', dishes: any[]): void
}>()

const rows = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const keyword = ref('')
const categoryId = ref('')
const treeRef = ref<any>(null)
const tableRef = ref<any>(null)
const picked = ref<any[]>([])

function money(v: any) {
  return Number(v || 0).toFixed(2)
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/combos/dish-search', {
      params: {
        categoryId: categoryId.value || undefined,
        keyword: keyword.value.trim() || undefined,
        page: page.value,
        size: size.value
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

function onOpen() {
  picked.value = []
  keyword.value = ''
  categoryId.value = ''
  page.value = 1
  treeRef.value?.setCurrentKey(null)
  load()
}

function pickCategory(id: string) {
  categoryId.value = id
  if (!id) treeRef.value?.setCurrentKey(null)
  search()
}

function search() {
  page.value = 1
  load()
}

function reset() {
  keyword.value = ''
  categoryId.value = ''
  treeRef.value?.setCurrentKey(null)
  search()
}

function onSelectionChange(selection: any[]) {
  const excluded = new Set(props.excludeIds || [])
  for (const row of selection) {
    if (excluded.has(Number(row.id))) continue
    if (!picked.value.some((p) => Number(p.id) === Number(row.id))) picked.value.push(row)
  }
}

function togglePick(dish: any) {
  picked.value = picked.value.filter((p) => Number(p.id) !== Number(dish.id))
}

function confirm() {
  emit('confirm', picked.value.map((d) => ({ ...d })))
  emit('update:modelValue', false)
}
</script>

<style scoped>
.picker { display: flex; gap: 12px; align-items: flex-start; }
.picker-cat {
  width: 190px; flex-shrink: 0; border: 1px solid var(--line); border-radius: 8px; padding: 8px 6px;
  height: 404px; overflow: auto;
}
.cat-title { font-weight: 600; font-size: 13px; padding: 4px 8px 8px; }
.cat-item { padding: 6px 8px; border-radius: 6px; cursor: pointer; font-size: 13px; }
.cat-item:hover { background: #f6f8fc; }
.cat-item.active { background: #fff1e8; color: var(--brand); font-weight: 600; }
.picker-main { flex: 1; min-width: 0; }
.picker-toolbar { display: flex; gap: 8px; margin-bottom: 10px; }
.spec-tag { margin-right: 4px; }
.picked-bar {
  display: flex; flex-wrap: wrap; gap: 6px; align-items: center; margin-top: 12px;
  border-top: 1px dashed var(--line); padding-top: 10px; font-size: 13px;
}
.picked-tag { margin-left: 4px; }
.pager { display: flex; justify-content: flex-end; margin-top: 8px; }
</style>
