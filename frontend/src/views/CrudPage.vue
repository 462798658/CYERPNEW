<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ meta.label || resource }}</h2>
        <p>共 {{ total }} 条记录 · 支持搜索、筛选与维护</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button v-if="!meta.readOnly" type="primary" :icon="Plus" @click="openCreate">新增</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="输入名称 / 编码搜索" clearable style="width: 230px" @keyup.enter="search" />
        <el-select v-for="f in filterEnums" :key="f.field" v-model="enumFilters[f.field]" clearable :placeholder="f.label"
                   style="width: 140px" @change="search">
          <el-option v-for="o in f.options" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-date-picker v-if="dateField" v-model="dateRange" type="daterange" value-format="YYYY-MM-DD"
                        start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" @change="search" />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column v-for="c in tableColumns" :key="c.field" :prop="c.field" :label="c.label"
                           :min-width="colWidth(c)" :show-overflow-tooltip="c.type === 'string'">
            <template #default="{ row }">
              <el-tag v-if="c.options?.length" size="small" effect="plain" :type="tagType(row[c.field])">
                {{ enumLabel(c, row[c.field]) }}
              </el-tag>
              <span v-else-if="c.ref">{{ refLabel(c, row[c.field]) }}</span>
              <span v-else-if="c.type === 'decimal' || c.type === 'long' && c.field.toLowerCase().includes('amount')" class="mono">
                {{ c.type === 'decimal' ? money(row[c.field]) : row[c.field] }}
              </span>
              <span v-else>{{ row[c.field] }}</span>
            </template>
          </el-table-column>
          <el-table-column v-if="!meta.readOnly" label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无数据" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background
                       @size-change="load" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="(editing ? '编辑' : '新增') + (meta.label || '')" width="680px" destroy-on-close>
      <el-form label-width="100px">
        <el-row :gutter="14">
          <el-col v-for="c in formColumns" :key="c.field" :span="c.type === 'string' && c.field === 'remark' ? 24 : 12">
            <el-form-item :label="c.label" :required="!c.nullable">
              <el-select v-if="c.options?.length" v-model="form[c.field]" style="width: 100%" clearable>
                <el-option v-for="o in c.options" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
              <el-select v-else-if="c.ref" v-model="form[c.field]" filterable clearable style="width: 100%">
                <el-option v-for="o in refOptions[c.field] || []" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
              <el-input-number v-else-if="c.type === 'int' || c.type === 'long'" v-model="form[c.field]"
                               :controls="false" style="width: 100%" />
              <el-input-number v-else-if="c.type === 'decimal'" v-model="form[c.field]" :precision="2"
                               :controls="false" style="width: 100%" />
              <el-date-picker v-else-if="c.type === 'date'" v-model="form[c.field]" type="date"
                              value-format="YYYY-MM-DD" style="width: 100%" />
              <el-date-picker v-else-if="c.type === 'datetime'" v-model="form[c.field]" type="datetime"
                              value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
              <el-input v-else v-model="form[c.field]" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ resource: string; filters?: Record<string, any> }>()
const meta = ref<any>({ columns: [] })
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const editing = ref<any>(null)
const form = reactive<any>({})
const dateRange = ref<any>(null)
const enumFilters = reactive<any>({})
const refOptions = reactive<Record<string, any[]>>({})
const refLabelMap = reactive<Record<string, Record<string, string>>>({})

const tableColumns = computed(() =>
  (meta.value.columns || []).filter((c: any) =>
    !['tenantId', 'createdBy', 'updatedBy', 'deletedFlag'].includes(c.field) &&
    !(c.type === 'string' && (c.field === 'configValue'))
  ).slice(0, 14)
)
const filterEnums = computed(() =>
  (meta.value.columns || []).filter((c: any) => c.options?.length && ['status', 'billType', 'saleStatus', 'tableType'].includes(c.field)).slice(0, 3)
)
const formColumns = computed(() =>
  (meta.value.columns || []).filter((c: any) => !c.readOnly && !['id', 'tenantId', 'deletedFlag'].includes(c.field))
)
const dateField = computed(() => {
  const cols = meta.value.columns || []
  return cols.find((c: any) => ['businessDate', 'billDate', 'createdAt'].includes(c.field) && ['date', 'datetime'].includes(c.type))
})

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function colWidth(c: any) {
  if (c.type === 'datetime') return 165
  if (c.type === 'date') return 118
  if (c.field === 'remark') return 180
  return 120
}
function enumLabel(c: any, v: any) {
  const o = (c.options || []).find((x: any) => String(x.value) === String(v))
  return o?.label ?? v
}
function tagType(v: any) {
  const n = Number(v)
  return n === 1 ? 'success' : n === 0 ? 'info' : 'warning'
}
function refLabel(c: any, v: any) {
  return refLabelMap[c.field]?.[String(v)] || v
}

async function load() {
  loading.value = true
  try {
    const params: any = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value || undefined,
      ...(props.filters || {}),
      ...enumFilters
    }
    if (dateField.value && dateRange.value?.length === 2) {
      params.start = dateRange.value[0]
      params.end = dateRange.value[1]
    }
    const data: any = await http.get(`/crud/${props.resource}/page`, { params })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

async function loadMeta() {
  meta.value = (await http.get(`/crud/${props.resource}/meta`)) as any
  Object.keys(enumFilters).forEach((k) => delete enumFilters[k])
  for (const c of meta.value.columns || []) {
    if (!c.ref) continue
    try {
      const opts: any = await http.get(`/crud/${c.ref}/options`)
      refOptions[c.field] = opts || []
      refLabelMap[c.field] = Object.fromEntries((opts || []).map((o: any) => [String(o.value), o.label]))
    } catch {
      refOptions[c.field] = []
    }
  }
  load()
}

function search() {
  pageNum.value = 1
  load()
}
function reset() {
  keyword.value = ''
  dateRange.value = null
  Object.keys(enumFilters).forEach((k) => delete enumFilters[k])
  search()
}

function openCreate() {
  editing.value = null
  Object.keys(form).forEach((k) => delete form[k])
  for (const c of formColumns.value) {
    if (c.field === 'status') form[c.field] = 1
    else if (c.type === 'decimal' || c.type === 'int' || c.type === 'long') form[c.field] = c.nullable ? undefined : 0
  }
  dialog.value = true
}

function openEdit(row: any) {
  editing.value = row
  Object.keys(form).forEach((k) => delete form[k])
  Object.assign(form, { ...row })
  dialog.value = true
}

async function save() {
  saving.value = true
  try {
    if (editing.value) {
      await http.put(`/crud/${props.resource}/${editing.value.id}`, { ...form })
    } else {
      await http.post(`/crud/${props.resource}`, { ...form })
    }
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: any) {
  await ElMessageBox.confirm('确认删除该记录？', '删除确认', { type: 'warning' })
  await http.delete(`/crud/${props.resource}/${row.id}`)
  ElMessage.success('已删除')
  load()
}

watch(() => props.resource, () => {
  pageNum.value = 1
  keyword.value = ''
  dateRange.value = null
  loadMeta()
})

onMounted(loadMeta)
</script>
