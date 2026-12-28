<template>
  <el-dialog :model-value="modelValue" title="做法选择" width="860px" :close-on-click-modal="false"
             destroy-on-close @update:model-value="close" @open="load">
    <div class="picker-body">
      <aside class="picker-cats">
        <div class="cat-item" :class="{ active: activeCat === '' }" @click="activeCat = ''">全部</div>
        <div v-for="c in categories" :key="c" class="cat-item" :class="{ active: activeCat === c }"
             @click="activeCat = c">{{ c }}</div>
        <div v-if="!categories.length" class="muted" style="padding: 10px; font-size: 12px">暂无做法分类</div>
      </aside>
      <section style="flex: 1; min-width: 0">
        <div class="toolbar" style="margin-bottom: 10px">
          <el-input v-model="keyword" placeholder="请输入做法名称" clearable style="width: 220px" />
          <el-button type="primary" :icon="Search" @click="noop">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
          <div class="spacer" />
          <span class="muted" style="font-size: 12px">已选 {{ selected.size }} 项</span>
        </div>
        <el-table ref="tableRef" :data="filtered" height="360" row-key="id" @selection-change="onSelection">
          <el-table-column type="selection" width="46" reserve-selection />
          <el-table-column type="index" label="序号" width="64" />
          <el-table-column prop="practiceName" label="做法名称" />
          <el-table-column prop="category" label="做法分类" width="120" />
          <el-table-column label="加价类型" width="100">
            <template #default="{ row }">{{ row.addType === 1 ? '加价' : '不加' }}</template>
          </el-table-column>
          <el-table-column label="加价金额" width="100">
            <template #default="{ row }">{{ row.addType === 1 ? Number(row.addAmount || 0).toFixed(2) : '—' }}</template>
          </el-table-column>
          <template #empty><el-empty description="暂无做法，请先在做法字典维护" :image-size="70" /></template>
        </el-table>
      </section>
    </div>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :disabled="!selected.size" @click="confirm">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; excludeNames?: string[] }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; confirm: [any[]] }>()

const tableRef = ref<any>(null)
const all = ref<any[]>([])
const categories = ref<string[]>([])
const activeCat = ref('')
const keyword = ref('')
const selected = ref(new Map<number, any>())

const filtered = computed(() => all.value.filter((r) => {
  if (activeCat.value && r.category !== activeCat.value) return false
  if (keyword.value.trim() && !String(r.practiceName || '').includes(keyword.value.trim())) return false
  return true
}))

async function load() {
  keyword.value = ''
  activeCat.value = ''
  selected.value = new Map()
  try {
    const data: any = await http.get('/dish-practices')
    all.value = data.records || []
    categories.value = data.categories || []
  } catch {
    all.value = []
    categories.value = []
  }
}

function onSelection(rows: any[]) {
  const next = new Map<number, any>()
  for (const r of rows) next.set(Number(r.id), r)
  selected.value = next
}

function reset() {
  keyword.value = ''
  activeCat.value = ''
  tableRef.value?.clearSelection()
}

function confirm() {
  const exists = new Set((props.excludeNames || []).map((x) => x.trim()))
  const picked = Array.from(selected.value.values())
  const list = picked.filter((p) => !exists.has(String(p.practiceName).trim()))
  const skipped = picked.length - list.length
  if (!list.length) {
    ElMessage.warning('所选做法均已存在')
    return
  }
  if (skipped > 0) ElMessage.warning(`${skipped} 个做法已存在，已自动跳过`)
  emit('confirm', list)
  close(false)
}

function close(v = false) {
  emit('update:modelValue', v)
}

function noop() {}
</script>

<style scoped>
.picker-body { display: flex; gap: 14px; }
.picker-cats { width: 160px; border-right: 1px solid var(--line); padding-right: 10px; max-height: 420px; overflow: auto; }
.cat-item { padding: 8px 10px; border-radius: 6px; cursor: pointer; color: var(--text); font-size: 13px; }
.cat-item:hover { background: #f6f8fc; }
.cat-item.active { background: #fff1e8; color: var(--brand); font-weight: 600; }
</style>
