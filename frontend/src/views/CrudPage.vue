<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ meta?.label || '数据管理' }}</h2>
        <p>{{ meta?.resource }} · 共 {{ total }} 条记录<span v-if="meta?.readOnly"> · 只读</span></p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button v-if="canWrite" type="primary" :icon="Plus" @click="openCreate">新增</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="query.keyword" placeholder="搜索名称 / 编码 / 单号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select
          v-for="c in enumFilters"
          :key="c.field"
          v-model="query[c.field]"
          :placeholder="c.label"
          clearable
          style="width: 150px"
        >
          <el-option v-for="o in c.options" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-date-picker
          v-if="hasBusinessDate"
          v-model="query.dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          style="width: 240px"
        />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="spacer" />
        <span class="muted">数据范围：{{ scopeLabel }}</span>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" size="default" stripe style="width: 100%">
          <el-table-column
            v-for="c in displayCols"
            :key="c.field"
            :label="c.label || c.field"
            :min-width="colWidth(c)"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <template v-if="c.options?.length">
                <el-tag size="small" effect="plain" :type="tagType(row[c.field])">{{ optionLabel(c, row[c.field]) }}</el-tag>
              </template>
              <template v-else-if="meta?.refs?.[c.field]">
                {{ refLabel(c.field, row[c.field]) }}
              </template>
              <template v-else-if="isMoney(c)">
                <span class="mono">￥{{ money(row[c.field]) }}</span>
              </template>
              <template v-else>
                {{ display(row[c.field]) }}
              </template>
            </template>
          </el-table-column>
          <el-table-column v-if="canWrite" label="操作" width="150" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="暂无数据" :image-size="80" />
          </template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="editing ? '编辑' + (meta?.label || '') : '新增' + (meta?.label || '')" width="720px" destroy-on-close>
      <el-form :model="form" label-width="104px" style="max-height: 62vh; overflow-y: auto; padding-right: 8px">
        <el-row :gutter="14">
          <el-col v-for="c in formCols" :key="c.field" :span="isWide(c) ? 24 : 12">
            <el-form-item :label="c.label || c.field" :required="!c.nullable && isRequired(c)">
              <el-select
                v-if="c.field === 'storeId'"
                v-model="form[c.field]"
                placeholder="请选择门店"
                style="width: 100%"
              >
                <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
              </el-select>
              <el-select
                v-else-if="c.options?.length"
                v-model="form[c.field]"
                :placeholder="'请选择' + c.label"
                clearable
                style="width: 100%"
              >
                <el-option v-for="o in c.options" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
              <el-select
                v-else-if="meta?.refs?.[c.field]"
                v-model="form[c.field]"
                filterable
                :placeholder="'请选择' + c.label"
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="o in refOptions[c.field] || []"
                  :key="o.value"
                  :label="o.label"
                  :value="Number(o.value)"
                />
              </el-select>
              <el-input-number
                v-else-if="isNumber(c)"
                v-model="form[c.field]"
                :precision="c.type.startsWith('DECIMAL') ? 2 : 0"
                :controls="false"
                style="width: 100%"
              />
              <el-date-picker
                v-else-if="c.type.startsWith('DATETIME') || c.type.startsWith('TIMESTAMP')"
                v-model="form[c.field]"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                style="width: 100%"
              />
              <el-date-picker
                v-else-if="c.type === 'DATE'"
                v-model="form[c.field]"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
              <el-input
                v-else-if="isWide(c)"
                v-model="form[c.field]"
                type="textarea"
                :rows="2"
                :placeholder="'请输入' + c.label"
              />
              <el-input v-else v-model="form[c.field]" :placeholder="'请输入' + c.label" />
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
import { useUserStore } from '@/stores/user'

const props = defineProps<{ resource: string; filters?: Record<string, any> }>()
const user = useUserStore()
const meta = ref<any>(null)
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const editing = ref<any>(null)
const form = reactive<Record<string, any>>({})
const refOptions = reactive<Record<string, any[]>>({})
const query = reactive<Record<string, any>>({ pageNum: 1, pageSize: 20, keyword: '', dateRange: null })

const hidden = ['id', 'tenantId', 'createdBy', 'updatedBy', 'deletedAt', 'deletedFlag', 'version', 'createdAt', 'updatedAt']
const cols = computed(() => (meta.value?.columns || []).filter((c: any) => !hidden.includes(c.field)))
const enumFilters = computed(() =>
  cols.value.filter((c: any) => c.options?.length && ['status', 'type', 'billType', 'orderType', 'ruleType', 'categoryType'].includes(c.field)).slice(0, 3)
)
const hasBusinessDate = computed(() => (meta.value?.columns || []).some((c: any) => c.field === 'businessDate'))
const canWrite = computed(() => meta.value && !meta.value.readOnly && user.hasPerm(meta.value.perm))
const scopeLabel = computed(() => {
  if (!meta.value?.storeScoped) return '租户级'
  if (user.isHq) return user.currentStoreId ? user.displayStore?.storeName || '当前门店' : '全部门店'
  return user.displayStore?.storeName || '本店'
})

const displayCols = computed(() => {
  const score = (c: any) => {
    if (c.field.endsWith('Name') || c.field.endsWith('Code') || c.field.endsWith('No')) return 1
    if (c.options?.length) return 2
    if (c.field === 'salePrice' || c.field === 'payableAmount' || c.field === 'qty' || c.field === 'amount') return 3
    if (c.field.endsWith('At') || c.type === 'DATE') return 5
    return 4
  }
  return [...cols.value].filter((c: any) => c.field !== 'remark' && c.field !== 'description').sort((a: any, b: any) => score(a) - score(b)).slice(0, 10)
})

const formCols = computed(() => cols.value.filter((c: any) => !['businessDate'].includes(c.field)))

function isWide(c: any) {
  return ['remark', 'description', 'address', 'content', 'flavorText', 'configValue', 'features'].includes(c.field)
    || c.type === 'TEXT'
}
function isNumber(c: any) {
  return c.type.startsWith('DECIMAL') || c.type.startsWith('INT') || c.type.startsWith('BIGINT') || c.type.startsWith('TINYINT')
}
function isMoney(c: any) {
  return /amount|price|fee|balance|salary|cost|revenue/i.test(c.field) && c.type.startsWith('DECIMAL')
}
function isRequired(c: any) {
  return !['remark', 'description', 'status'].includes(c.field)
}
function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function display(v: any) {
  if (v === null || v === undefined || v === '') return '-'
  if (typeof v === 'boolean') return v ? '是' : '否'
  return String(v)
}
function optionLabel(c: any, v: any) {
  const hit = (c.options || []).find((o: any) => String(o.value) === String(v))
  return hit ? hit.label : (v ?? '-')
}
function tagType(v: any) {
  const n = Number(v)
  if (n === 1) return 'success'
  if (n === 0) return 'info'
  if (n === 2) return 'warning'
  return 'info'
}
function refLabel(field: string, v: any) {
  if (v === null || v === undefined || v === '' || Number(v) === 0) return '-'
  const list = refOptions[field] || []
  const hit = list.find((o: any) => String(o.value) === String(v))
  return hit ? hit.label : String(v)
}
function colWidth(c: any) {
  if (c.field.endsWith('Name')) return 150
  if (c.field === 'remark' || c.type === 'TEXT') return 200
  if (c.type.startsWith('DECIMAL')) return 110
  return 120
}

async function init() {
  meta.value = await http.get(`/crud/${props.resource}/meta`)
  for (const [field, res] of Object.entries(meta.value.refs || {})) {
    http.get(`/crud/${res}/options`).then((data: any) => {
      refOptions[field] = data || []
    }).catch(() => {})
  }
  await load()
}

async function load() {
  loading.value = true
  try {
    const params: any = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      ...(props.filters || {})
    }
    for (const c of enumFilters.value) {
      if (query[c.field] !== '' && query[c.field] !== null && query[c.field] !== undefined) params[c.field] = query[c.field]
    }
    if (query.dateRange?.length === 2) {
      params.dateStart = query.dateRange[0]
      params.dateEnd = query.dateRange[1]
    }
    const data: any = await http.get(`/crud/${props.resource}/page`, { params })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}
function reset() {
  query.keyword = ''
  query.dateRange = null
  enumFilters.value.forEach((c: any) => (query[c.field] = undefined))
  search()
}

function resetForm() {
  Object.keys(form).forEach((k) => delete form[k])
  for (const c of formCols.value) {
    if (c.options?.length) form[c.field] = c.options[0]?.value
  }
  if (props.filters) Object.assign(form, props.filters)
  if (meta.value?.storeScoped) form.storeId = user.currentStoreId
}

function openCreate() {
  editing.value = null
  resetForm()
  dialog.value = true
}
function openEdit(row: any) {
  editing.value = row
  resetForm()
  for (const c of formCols.value) {
    const v = row[c.field]
    form[c.field] = v === null || v === undefined ? undefined : v
  }
  dialog.value = true
}

async function save() {
  saving.value = true
  try {
    const body: any = { ...(props.filters || {}) }
    for (const c of formCols.value) {
      const v = form[c.field]
      if (v !== undefined && v !== null && v !== '') body[c.field] = v
    }
    if (editing.value) {
      await http.put(`/crud/${props.resource}/${editing.value.id}`, body)
    } else {
      await http.post(`/crud/${props.resource}`, body)
    }
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: any) {
  await ElMessageBox.confirm('确认删除该记录？删除后不可恢复。', '提示', { type: 'warning' })
  await http.delete(`/crud/${props.resource}/${row.id}`)
  ElMessage.success('已删除')
  load()
}

watch(() => props.resource, init)
onMounted(init)
</script>
