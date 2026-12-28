<template>
  <el-dialog :model-value="modelValue" title="做法排序" width="720px" :close-on-click-modal="false"
             @update:model-value="close" @open="init">
    <el-tabs v-model="tab" @tab-change="onTabChange">
      <el-tab-pane label="做法分组排序" name="group" />
      <el-tab-pane label="全部做法排序" name="global" />
      <el-tab-pane label="按分组排序做法" name="inGroup" />
    </el-tabs>

    <el-alert :title="tip" type="info" :closable="false" show-icon class="sort-tip" />

    <div class="sort-filter">
      <el-select v-if="tab === 'inGroup'" v-model="groupId" style="width: 180px" @change="loadGroupPractices">
        <el-option v-for="g in groups" :key="g.id" :label="g.groupName" :value="String(g.id)" />
      </el-select>
      <el-input v-model="keyword" :placeholder="searchPlaceholder" clearable style="width: 240px" />
      <div class="spacer" />
      <span class="muted" style="font-size: 12px">共 {{ list.length }} 条</span>
    </div>

    <div v-loading="loading" class="sort-list">
      <div v-for="row in shown" :key="row.id" class="sort-row" draggable="true"
           @dragstart="dragIndex = indexOf(row)" @dragover.prevent @drop="onDrop(row)">
        <span class="drag-handle">⋮⋮</span>
        <el-select :model-value="indexOf(row) + 1" size="small" style="width: 76px"
                   @change="(v: number) => setPosition(row, v)">
          <el-option v-for="n in list.length" :key="n" :label="String(n)" :value="n" />
        </el-select>
        <span class="sort-name">{{ row[labelKey] }}</span>
        <span class="muted sort-sub">{{ row[subKey] || '' }}</span>
        <div class="sort-actions">
          <el-button link :disabled="indexOf(row) === 0" @click="move(row, -1)">上移</el-button>
          <el-button link :disabled="indexOf(row) === list.length - 1" @click="move(row, 1)">下移</el-button>
          <el-button link :disabled="indexOf(row) === 0" @click="moveTop(row)">置顶</el-button>
          <el-button link :disabled="indexOf(row) === list.length - 1" @click="moveBottom(row)">置底</el-button>
        </div>
      </div>
      <el-empty v-if="!shown.length" description="暂无可排序数据" :image-size="60" />
    </div>

    <template #footer>
      <span class="muted footer-count">共 {{ list.length }} 条</span>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; groups: any[]; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const tab = ref('group')
const groupList = ref<any[]>([])
const globalList = ref<any[]>([])
const groupPractices = ref<any[]>([])
const groupId = ref('')
const keyword = ref('')
const loading = ref(false)
const saving = ref(false)
const dragIndex = ref(-1)

const tip = computed(() => {
  if (tab.value === 'group') return '针对分组进行排序，保存后决定点餐端做法分组的展示顺序。'
  if (tab.value === 'global') return '应用于 PC 收银端、安卓收银端快餐界面快捷选择做法时的做法排序。'
  return '对做法分组内的做法进行排序，保存后仅影响该分组内顺序。'
})

const searchPlaceholder = computed(() => (tab.value === 'group' ? '请输入分组名称' : '请输入做法名称/编码'))

const list = computed<any[]>(() => {
  if (tab.value === 'group') return groupList.value
  if (tab.value === 'global') return globalList.value
  return groupPractices.value
})

const labelKey = computed(() => (tab.value === 'group' ? 'groupName' : 'practiceName'))
const subKey = computed(() => (tab.value === 'group' ? 'storeName' : tab.value === 'global' ? 'groupName' : 'posCode'))

const shown = computed(() => {
  const kw = keyword.value.trim()
  if (!kw) return list.value
  return list.value.filter((r) => {
    const name = String(r[labelKey.value] || '')
    const sub = String(r[subKey.value] || '')
    return name.includes(kw) || sub.includes(kw)
  })
})

async function init() {
  tab.value = 'group'
  keyword.value = ''
  groupList.value = (props.groups || []).filter((g) => !g.readOnly).map((g) => ({ ...g }))
  globalList.value = []
  groupPractices.value = []
  groupId.value = props.groups && props.groups.length ? String(props.groups[0].id) : ''
  await loadGlobals()
  if (groupId.value) await loadGroupPractices()
}

async function fetchAll(params: Record<string, any>) {
  const all: any[] = []
  let page = 1
  while (page < 50) {
    const data: any = await http.get('/practices', {
      params: { ...params, page, size: 200 }
    })
    const records = data.records || []
    all.push(...records)
    if (all.length >= Number(data.total || 0) || !records.length) break
    page++
  }
  return all
}

async function loadGlobals() {
  loading.value = true
  try {
    globalList.value = await fetchAll({ status: -1, storeId: props.storeId || undefined })
  } catch {
    globalList.value = []
  } finally {
    loading.value = false
  }
}

async function loadGroupPractices() {
  if (!groupId.value) {
    groupPractices.value = []
    return
  }
  loading.value = true
  try {
    groupPractices.value = await fetchAll({ status: -1, groupId: groupId.value, storeId: props.storeId || undefined })
  } catch {
    groupPractices.value = []
  } finally {
    loading.value = false
  }
}

function onTabChange() {
  keyword.value = ''
}

function indexOf(row: any) {
  return list.value.findIndex((r) => r.id === row.id)
}

function setPosition(row: any, value: number) {
  const arr = list.value
  const from = indexOf(row)
  const to = Math.max(0, Math.min(Number(value) - 1, arr.length - 1))
  if (from < 0 || from === to) return
  arr.splice(from, 1)
  arr.splice(to, 0, row)
}

function move(row: any, delta: number) {
  const arr = list.value
  const from = indexOf(row)
  const to = from + delta
  if (from < 0 || to < 0 || to >= arr.length) return
  arr.splice(from, 1)
  arr.splice(to, 0, row)
}

function moveTop(row: any) {
  const arr = list.value
  const from = indexOf(row)
  if (from <= 0) return
  arr.splice(from, 1)
  arr.unshift(row)
}

function moveBottom(row: any) {
  const arr = list.value
  const from = indexOf(row)
  if (from < 0 || from >= arr.length - 1) return
  arr.splice(from, 1)
  arr.push(row)
}

function onDrop(row: any) {
  const to = indexOf(row)
  if (dragIndex.value < 0 || to < 0 || dragIndex.value === to) return
  const arr = list.value
  const [moved] = arr.splice(dragIndex.value, 1)
  arr.splice(to, 0, moved)
  dragIndex.value = -1
}

async function save() {
  saving.value = true
  try {
    if (tab.value === 'group') {
      await http.put('/practice-groups/sort', { orderedIds: groupList.value.map((g) => g.id) })
    } else if (tab.value === 'global') {
      await http.put('/practices/global-sort', { orderedIds: globalList.value.map((p) => p.id) })
    } else {
      if (!groupId.value) {
        ElMessage.warning('请先选择做法分组')
        return
      }
      await http.put('/practices/group-sort', {
        groupId: groupId.value,
        orderedIds: groupPractices.value.map((p) => p.id)
      })
    }
    ElMessage.success('排序已保存')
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
.sort-tip { margin-bottom: 12px; }
.sort-filter { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.sort-list { max-height: 380px; overflow: auto; border: 1px solid var(--line); border-radius: 8px; padding: 6px; }
.sort-row {
  display: flex; align-items: center; gap: 10px; padding: 6px 8px; border-radius: 6px; cursor: grab;
}
.sort-row:hover { background: #f6f8fc; }
.drag-handle { color: var(--muted); letter-spacing: -2px; }
.sort-name { flex: 1; font-size: 13px; }
.sort-sub { font-size: 12px; }
.footer-count { margin-right: 12px; font-size: 12px; }
</style>
