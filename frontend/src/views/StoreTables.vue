<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>桌台管理</h2>
        <p>共 {{ total }} 个桌台 · 按区域维护门店桌台档案、二维码与超时提醒</p>
      </div>
    </div>

    <div v-if="!user.currentStoreId" class="panel" style="padding: 40px">
      <el-empty description="请先选择门店" :image-size="90" />
    </div>

    <div v-else class="table-layout">
      <aside class="panel area-tree">
        <div class="area-tree-title">区域</div>
        <div class="area-item" :class="{ active: activeArea === '' }" @click="selectArea('')">全部区域</div>
        <div v-for="a in areas" :key="a.id" class="area-item" :class="{ active: activeArea === String(a.id) }"
             @click="selectArea(String(a.id))">
          {{ a.areaName }}
        </div>
        <div v-if="areas.length === 0" class="area-empty">
          暂无区域，请先到桌台区域添加
        </div>
      </aside>

      <section class="panel table-main">
        <div class="toolbar table-toolbar">
          <el-button type="primary" :icon="Plus" :disabled="readOnly || !canCreate" @click="openCreate">新增桌台</el-button>
          <el-button type="primary" :disabled="readOnly || !canBatch" @click="openBatchCreate">批量新增桌台</el-button>
          <el-button type="primary" :disabled="readOnly || !canBatch || selection.length === 0" @click="openBatchUpdate">
            批量修改
          </el-button>
          <el-button :icon="Download" :disabled="!canQrcode || selection.length === 0" @click="batchDownloadQr">
            批量下载桌台二维码
          </el-button>
          <el-button :icon="Delete" :disabled="readOnly || !canDelete || selection.length === 0" @click="batchRemove">
            删除
          </el-button>
          <div class="spacer" />
          <el-select v-model="typeFilter" style="width: 130px" @change="search">
            <el-option label="全部类型" value="" />
            <el-option v-for="t in types" :key="t.id" :label="t.typeName" :value="String(t.id)" />
          </el-select>
          <el-select v-model="statusFilter" style="width: 110px" @change="search">
            <el-option label="全部" :value="-1" />
            <el-option label="启用" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
          <el-input v-model="keyword" placeholder="请输入名称或桌台" clearable style="width: 200px"
                    @keyup.enter="search" />
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </div>
        <div v-if="readOnly" class="muted" style="padding: 0 16px 8px">门店已停用，仅可查看</div>

        <div class="table-wrap" style="padding-left: 0; padding-right: 0">
          <el-table ref="tableRef" v-loading="loading" :data="rows" stripe
                    @selection-change="onSelectionChange" @sort-change="onSortChange">
            <el-table-column type="selection" width="46" :selectable="() => !readOnly" fixed="left" />
            <el-table-column label="序号" width="64" fixed="left">
              <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
            </el-table-column>
            <el-table-column prop="tableCode" label="桌台编码" width="120" sortable="custom" fixed="left" />
            <el-table-column prop="tableName" label="桌台名称" min-width="150" sortable="custom" />
            <el-table-column prop="areaName" label="区域" width="130" sortable="custom">
              <template #default="{ row }">
                <div>{{ row.areaName || '—' }}</div>
                <el-tag v-if="areaOff(row)" type="warning" size="small" effect="light">所属区域已停用</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="tableTypeName" label="餐桌类型" width="110" sortable="custom">
              <template #default="{ row }">{{ row.tableTypeName || '—' }}</template>
            </el-table-column>
            <el-table-column prop="seatCount" label="桌台人数" width="100" sortable="custom" />
            <el-table-column label="桌台二维码" width="110" align="center">
              <template #default="{ row }">
                <img v-if="qrMap[row.id]" :src="qrMap[row.id]" class="qr-thumb" alt="二维码" />
                <span v-else class="muted">—</span>
              </template>
            </el-table-column>
            <el-table-column prop="sortNo" label="排序号" width="90" sortable="custom" />
            <el-table-column prop="status" label="状态" width="90" sortable="custom">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
                  {{ row.status === 1 ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="270" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="!canQrcode || areaOff(row)"
                           @click="downloadQr(row)">下载二维码</el-button>
                <el-button link type="primary" :disabled="readOnly || !canUpdate || areaOff(row)"
                           @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" :disabled="readOnly || !canDelete || areaOff(row)"
                           @click="removeOne(row)">删除</el-button>
                <el-button link :type="row.status === 1 ? 'warning' : 'success'"
                           :disabled="readOnly || !canStatus || areaOff(row)" @click="toggleStatus(row)">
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
      </section>
    </div>

    <el-drawer v-model="drawer" :title="editing ? '桌台资料-编辑' : '桌台资料-新增'" size="560px"
               :before-close="beforeClose" destroy-on-close>
      <div class="form-group">
        <div class="group-title">基本信息</div>
        <el-form label-width="112px" label-position="right">
          <el-form-item label="桌台编码" required>
            <el-input v-model="form.tableCode" maxlength="20" placeholder="请输入桌台编码" style="width: 100%">
              <template #append>
                <el-button @click="fillCode">生成</el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item label="桌台名称" required>
            <el-input v-model="form.tableName" maxlength="20" show-word-limit placeholder="请输入桌台名称" />
          </el-form-item>
          <el-form-item label="区域" required>
            <el-select v-model="form.areaId" placeholder="请选择" style="width: 100%">
              <el-option v-for="a in areas" :key="a.id" :label="a.areaName" :value="String(a.id)" />
            </el-select>
          </el-form-item>
          <el-form-item label="附加费">
            <el-select v-model="form.attachFeeId" placeholder="无" style="width: 100%">
              <el-option label="无" value="" />
              <el-option v-for="f in fees" :key="f.id" :label="f.feeName" :value="String(f.id)" />
            </el-select>
          </el-form-item>
          <el-form-item label="是否接受预订">
            <el-switch v-model="form.acceptReserve" />
          </el-form-item>
          <el-form-item label="桌台人数" required>
            <el-input-number v-model="form.seatCount" :min="1" :max="99" :precision="0" style="width: 100%" />
          </el-form-item>
          <el-form-item label="排序号">
            <el-input-number v-model="form.sortNo" :min="0" :controls="false" style="width: 100%" />
            <div class="muted hint">默认门店桌台总数 +1，允许重复</div>
          </el-form-item>
          <el-form-item label="餐桌类型">
            <div style="display: flex; gap: 8px; width: 100%">
              <el-select v-model="form.tableTypeId" placeholder="请选择" clearable style="flex: 1">
                <el-option v-for="t in types" :key="t.id" :label="t.typeName" :value="String(t.id)" />
              </el-select>
              <el-button @click="typeDialog = true">新增</el-button>
            </div>
          </el-form-item>
          <el-form-item label="扫码下单模式">
            <el-select v-model="form.scanOrderMode" style="width: 100%">
              <el-option v-for="m in scanModes" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
          </el-form-item>
        </el-form>
      </div>

      <div class="form-group">
        <div class="group-title">桌台超时设置</div>
        <el-form label-width="112px">
          <el-form-item label="开始时长">
            <el-input-number v-model="form.overtimeStartMinutes" :min="0" :precision="0" style="width: 160px" />
            <span class="unit">分钟后计入超时</span>
          </el-form-item>
          <el-form-item label="提前提醒">
            <el-input-number v-model="form.overtimeAheadMinutes" :min="0" :precision="0" style="width: 160px" />
            <span class="unit">分钟</span>
          </el-form-item>
          <el-form-item label="提醒次数">
            <el-input-number v-model="form.remindTimes" :min="0" :precision="0" style="width: 160px" />
            <span class="unit">次</span>
          </el-form-item>
          <el-form-item label="提醒间隔">
            <el-input-number v-model="form.remindIntervalMinutes" :min="0" :precision="0" style="width: 160px" />
            <span class="unit">分钟</span>
          </el-form-item>
          <div class="muted hint" style="padding-left: 112px">四项需成组填写，未填完整时超时提醒不生效</div>
        </el-form>
      </div>

      <template #footer>
        <div style="display: flex; justify-content: flex-end; gap: 10px">
          <el-button @click="drawer = false">取消</el-button>
          <el-button v-if="!editing" :loading="saving" @click="save(true)">保存继续</el-button>
          <el-button type="primary" :loading="saving" @click="save(false)">保存</el-button>
        </div>
      </template>
    </el-drawer>

    <el-dialog v-model="typeDialog" title="新增餐桌类型" width="420px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="类型名称" required>
          <el-input v-model="typeName" maxlength="20" placeholder="如：圆桌、方桌、卡座" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" :loading="typeSaving" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bcDialog" title="批量新增桌台" width="760px" destroy-on-close>
      <el-form label-width="90px" inline>
        <el-form-item label="区域" required>
          <el-select v-model="bc.areaId" placeholder="请选择" style="width: 160px">
            <el-option v-for="a in areas" :key="a.id" :label="a.areaName" :value="String(a.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="起始编码" required>
          <el-input v-model="bc.startCode" placeholder="如 A05" style="width: 140px" />
        </el-form-item>
        <el-form-item label="数量" required>
          <el-input-number v-model="bc.count" :min="1" :max="100" :precision="0" style="width: 120px" />
        </el-form-item>
        <el-form-item label="人数">
          <el-input-number v-model="bc.seatCount" :min="1" :max="99" :precision="0" style="width: 110px" />
        </el-form-item>
        <el-form-item label="餐桌类型">
          <el-select v-model="bc.tableTypeId" placeholder="请选择" clearable style="width: 140px">
            <el-option v-for="t in types" :key="t.id" :label="t.typeName" :value="String(t.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序号起点">
          <el-input-number v-model="bc.sortStart" :min="0" :controls="false" style="width: 120px" />
        </el-form-item>
      </el-form>
      <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px">
        <span class="muted">系统按起始编码递增生成，可在预览中逐行调整名称、人数与排序号</span>
        <el-button type="primary" plain @click="buildPreview">生成预览</el-button>
      </div>
      <el-table :data="bcPreview" border max-height="300">
        <el-table-column prop="tableCode" label="桌台编码" width="120" />
        <el-table-column label="桌台名称" min-width="150">
          <template #default="{ row }">
            <el-input v-model="row.tableName" maxlength="20" />
          </template>
        </el-table-column>
        <el-table-column label="桌台人数" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.seatCount" :min="1" :max="99" :precision="0" :controls="false"
                             style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="排序号" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.sortNo" :min="0" :precision="0" :controls="false" style="width: 100%" />
          </template>
        </el-table-column>
        <template #empty><el-empty description="请先填写条件并生成预览" :image-size="70" /></template>
      </el-table>
      <template #footer>
        <el-button @click="bcDialog = false">取消</el-button>
        <el-button type="primary" :loading="bcSaving" @click="submitBatchCreate">确认新增</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="buDialog" title="批量修改桌台" width="620px" destroy-on-close>
      <el-alert type="info" :closable="false" show-icon
                :title="`将覆盖 ${selection.length} 个桌台的所选字段（编码、名称、人数不参与批量修改）`"
                style="margin-bottom: 14px" />
      <el-form label-width="110px">
        <el-form-item>
          <el-checkbox v-model="bu.areaOn">区域</el-checkbox>
          <el-select v-model="bu.areaId" :disabled="!bu.areaOn" placeholder="请选择" style="width: 200px">
            <el-option v-for="a in areas" :key="a.id" :label="a.areaName" :value="String(a.id)" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="bu.feeOn">附加费</el-checkbox>
          <el-select v-model="bu.attachFeeId" :disabled="!bu.feeOn" placeholder="无" style="width: 200px">
            <el-option label="无" value="" />
            <el-option v-for="f in fees" :key="f.id" :label="f.feeName" :value="String(f.id)" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="bu.reserveOn">是否接受预订</el-checkbox>
          <el-switch v-model="bu.acceptReserve" :disabled="!bu.reserveOn" />
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="bu.scanOn">扫码下单模式</el-checkbox>
          <el-select v-model="bu.scanOrderMode" :disabled="!bu.scanOn" style="width: 200px">
            <el-option v-for="m in scanModes" :key="m.value" :label="m.label" :value="m.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="bu.statusOn">桌台状态</el-checkbox>
          <el-radio-group v-model="bu.status" :disabled="!bu.statusOn">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item>
          <el-checkbox v-model="bu.overtimeOn">超时设置</el-checkbox>
        </el-form-item>
        <el-form-item v-if="bu.overtimeOn" label-width="0">
          <div style="display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; width: 100%">
            <div>
              <span class="unit">开始时长</span>
              <el-input-number v-model="bu.overtimeStartMinutes" :min="0" :precision="0" style="width: 100%" />
            </div>
            <div>
              <span class="unit">提前提醒（分钟）</span>
              <el-input-number v-model="bu.overtimeAheadMinutes" :min="0" :precision="0" style="width: 100%" />
            </div>
            <div>
              <span class="unit">提醒次数</span>
              <el-input-number v-model="bu.remindTimes" :min="0" :precision="0" style="width: 100%" />
            </div>
            <div>
              <span class="unit">提醒间隔（分钟）</span>
              <el-input-number v-model="bu.remindIntervalMinutes" :min="0" :precision="0" style="width: 100%" />
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="buDialog = false">取消</el-button>
        <el-button type="primary" :loading="buSaving" @click="submitBatchUpdate">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Download, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const statusFilter = ref(1)
const typeFilter = ref('')
const activeArea = ref('')
const sortField = ref('')
const sortOrder = ref('')
const loading = ref(false)
const saving = ref(false)
const storeStatus = ref(1)
const selection = ref<any[]>([])
const tableRef = ref<any>(null)
const areas = ref<any[]>([])
const types = ref<any[]>([])
const fees = ref<any[]>([])
const qrMap = reactive<Record<string, string>>({})

const drawer = ref(false)
const editing = ref<any>(null)
const form = reactive({
  tableCode: '',
  tableName: '',
  areaId: '',
  attachFeeId: '',
  acceptReserve: true,
  seatCount: 4,
  sortNo: undefined as number | undefined,
  tableTypeId: '',
  scanOrderMode: 'default',
  overtimeStartMinutes: 0,
  overtimeAheadMinutes: 0,
  remindTimes: 0,
  remindIntervalMinutes: 5
})
let snapshot = ''
let skipConfirm = false

const typeDialog = ref(false)
const typeName = ref('')
const typeSaving = ref(false)

const bcDialog = ref(false)
const bcSaving = ref(false)
const bc = reactive({
  areaId: '',
  startCode: '',
  count: 5,
  seatCount: 4,
  tableTypeId: '',
  sortStart: undefined as number | undefined
})
const bcPreview = ref<any[]>([])

const buDialog = ref(false)
const buSaving = ref(false)
const bu = reactive({
  areaOn: false,
  areaId: '',
  feeOn: false,
  attachFeeId: '',
  reserveOn: false,
  acceptReserve: true,
  scanOn: false,
  scanOrderMode: 'default',
  statusOn: false,
  status: 1,
  overtimeOn: false,
  overtimeStartMinutes: 0,
  overtimeAheadMinutes: 0,
  remindTimes: 0,
  remindIntervalMinutes: 5
})

const scanModes = [
  { value: 'default', label: '默认' },
  { value: 'scan', label: '扫码点餐' },
  { value: 'self', label: '自助点餐' }
]

const readOnly = computed(() => storeStatus.value !== 1)
const canCreate = computed(() => user.hasPerm('basic:table:create'))
const canUpdate = computed(() => user.hasPerm('basic:table:update'))
const canDelete = computed(() => user.hasPerm('basic:table:delete'))
const canStatus = computed(() => user.hasPerm('basic:table:status'))
const canBatch = computed(() => user.hasPerm('basic:table:batch'))
const canQrcode = computed(() => user.hasPerm('basic:table:qrcode'))

function areaOff(row: any) {
  return Number(row.areaStatus) !== 1
}

async function load() {
  if (!user.currentStoreId) return
  loading.value = true
  try {
    const data: any = await http.get('/store-tables', {
      params: {
        storeId: user.currentStoreId,
        areaId: activeArea.value || undefined,
        tableTypeId: typeFilter.value || undefined,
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
    loadQr()
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function clearQr() {
  Object.values(qrMap).forEach((url) => URL.revokeObjectURL(url))
  Object.keys(qrMap).forEach((key) => delete qrMap[key])
}

async function loadQr() {
  clearQr()
  if (!canQrcode.value) return
  for (const row of rows.value) {
    try {
      const blob: any = await http.get(`/store-tables/${row.id}/qrcode`, {
        params: { size: 80, inline: 1 },
        responseType: 'blob'
      })
      qrMap[row.id] = URL.createObjectURL(blob)
    } catch {
      // 二维码生成失败不影响列表展示
    }
  }
}

async function loadAreas() {
  try {
    areas.value = ((await http.get('/store-areas/tree', {
      params: { storeId: user.currentStoreId }
    })) as any) || []
  } catch {
    areas.value = []
  }
}

async function loadTypes() {
  try {
    types.value = ((await http.get('/table-types')) as any) || []
  } catch {
    types.value = []
  }
}

async function loadFees() {
  try {
    fees.value = ((await http.get('/store-tables/attach-fees', {
      params: { storeId: user.currentStoreId }
    })) as any) || []
  } catch {
    fees.value = []
  }
}

function search() {
  pageNum.value = 1
  load()
}

function selectArea(id: string) {
  activeArea.value = id
  pageNum.value = 1
  load()
}

function reset() {
  keyword.value = ''
  typeFilter.value = ''
  statusFilter.value = 1
  activeArea.value = ''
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
  form.tableCode = ''
  form.tableName = ''
  form.areaId = activeArea.value || (areas.value[0] ? String(areas.value[0].id) : '')
  form.attachFeeId = ''
  form.acceptReserve = true
  form.seatCount = 4
  form.sortNo = undefined
  form.tableTypeId = ''
  form.scanOrderMode = 'default'
  form.overtimeStartMinutes = 0
  form.overtimeAheadMinutes = 0
  form.remindTimes = 0
  form.remindIntervalMinutes = 5
  snapshot = JSON.stringify(form)
}

async function fillCode() {
  try {
    const data: any = await http.get('/store-tables/gen-code', { params: { storeId: user.currentStoreId } })
    form.tableCode = data.tableCode || ''
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function openCreate() {
  editing.value = null
  resetForm()
  drawer.value = true
  form.sortNo = total.value + 1
  await fillCode()
  snapshot = JSON.stringify(form)
}

async function openEdit(row: any) {
  editing.value = row
  form.tableCode = row.tableCode
  form.tableName = row.tableName
  form.areaId = String(row.areaId || '')
  form.attachFeeId = Number(row.attachFeeId) > 0 ? String(row.attachFeeId) : ''
  form.acceptReserve = Number(row.acceptReserve) === 1
  form.seatCount = Number(row.seatCount ?? 4)
  form.sortNo = Number(row.sortNo ?? 0)
  form.tableTypeId = Number(row.tableTypeId) > 0 ? String(row.tableTypeId) : ''
  form.scanOrderMode = row.scanOrderMode || 'default'
  form.overtimeStartMinutes = Number(row.overtimeStartMinutes ?? 0)
  form.overtimeAheadMinutes = Number(row.overtimeAheadMinutes ?? 0)
  form.remindTimes = Number(row.remindTimes ?? 0)
  form.remindIntervalMinutes = Number(row.remindIntervalMinutes ?? 5)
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

function overtimeFilled() {
  return form.overtimeStartMinutes > 0 || form.overtimeAheadMinutes > 0 || form.remindTimes > 0
}

function overtimeComplete() {
  return form.overtimeStartMinutes > 0 && form.overtimeAheadMinutes > 0 && form.remindTimes > 0
    && form.remindIntervalMinutes > 0
}

async function validate(): Promise<boolean> {
  const code = form.tableCode.trim()
  if (!code) {
    ElMessage.warning('请输入桌台编码')
    return false
  }
  const name = form.tableName.trim()
  if (!name) {
    ElMessage.warning('请输入桌台名称')
    return false
  }
  if (name.length < 2 || name.length > 20) {
    ElMessage.warning('桌台名称长度需为 2-20 个字')
    return false
  }
  if (!form.areaId) {
    ElMessage.warning('请选择区域')
    return false
  }
  if (!Number.isInteger(Number(form.seatCount)) || Number(form.seatCount) < 1 || Number(form.seatCount) > 99) {
    ElMessage.warning('请输入有效的桌台人数')
    return false
  }
  if (overtimeComplete() && form.overtimeAheadMinutes >= form.overtimeStartMinutes) {
    ElMessage.warning('提前提醒分钟数需小于开始时长')
    return false
  }
  if (overtimeFilled() && !overtimeComplete()) {
    try {
      await ElMessageBox.confirm('超时提醒参数不完整，保存后将不生效，是否继续？', '提示', { type: 'warning' })
    } catch {
      return false
    }
  }
  return true
}

async function save(keepOpen: boolean) {
  if (!(await validate())) return
  saving.value = true
  try {
    const body = {
      storeId: user.currentStoreId,
      tableCode: form.tableCode.trim(),
      tableName: form.tableName.trim(),
      areaId: form.areaId,
      attachFeeId: form.attachFeeId || 0,
      acceptReserve: form.acceptReserve ? 1 : 0,
      seatCount: Number(form.seatCount),
      sortNo: form.sortNo,
      tableTypeId: form.tableTypeId || 0,
      scanOrderMode: form.scanOrderMode,
      overtimeStartMinutes: form.overtimeStartMinutes,
      overtimeAheadMinutes: form.overtimeAheadMinutes,
      remindTimes: form.remindTimes,
      remindIntervalMinutes: form.remindIntervalMinutes
    }
    const data: any = editing.value
      ? await http.put(`/store-tables/${editing.value.id}`, body)
      : await http.post('/store-tables', body)
    if (data?.codeChanged) ElMessage.warning('编码变更，请重新下载二维码')
    if (data?.overtimeWarning) ElMessage.warning(data.overtimeWarning)
    ElMessage.success('保存成功')
    snapshot = JSON.stringify(form)
    await load()
    if (keepOpen && !editing.value) {
      const nextSort = Number(form.sortNo ?? 0) + 1
      form.tableName = ''
      form.sortNo = nextSort
      await fillCode()
      snapshot = JSON.stringify(form)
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

async function saveType() {
  const name = typeName.value.trim()
  if (!name) {
    ElMessage.warning('请输入餐桌类型名称')
    return
  }
  typeSaving.value = true
  try {
    const data: any = await http.post('/table-types', { typeName: name })
    await loadTypes()
    form.tableTypeId = String(data.id)
    typeName.value = ''
    typeDialog.value = false
    ElMessage.success('已新增餐桌类型')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    typeSaving.value = false
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除桌台“${row.tableName}”吗？删除后该桌台档案不可恢复。`, '删除确认',
      { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/store-tables/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除选中的 ${selection.value.length} 个桌台吗？删除后档案不可恢复。`, '批量删除',
      { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/store-tables/batch', {
      data: { ids: selection.value.map((r) => r.id) }
    })
    if (data.failCount > 0) {
      const reasons = (data.failures || []).map((f: any) => `${f.tableName || f.id}：${f.reason}`).join('；')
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
      await ElMessageBox.confirm(`确认停用桌台“${row.tableName}”吗？停用后收银端桌位图不再显示该桌台。`, '停用确认',
        { type: 'warning' })
    } catch {
      return
    }
  }
  try {
    await http.patch(`/store-tables/${row.id}/status`, { status: next })
    ElMessage.success(next === 1 ? '已启用' : '已停用')
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function fileName(row: any) {
  const store = user.displayStore?.storeName || '门店'
  return `${store}_${row.tableName}_${row.tableCode}.png`.replace(/[\\/:*?"<>|]/g, '_')
}

function saveBlob(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  a.click()
  URL.revokeObjectURL(url)
}

async function downloadQr(row: any) {
  try {
    const blob: any = await http.get(`/store-tables/${row.id}/qrcode`, {
      params: { size: 600 },
      responseType: 'blob'
    })
    saveBlob(blob, fileName(row))
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

async function batchDownloadQr() {
  if (!selection.value.length) {
    ElMessage.warning('请先勾选要下载的桌台')
    return
  }
  try {
    const blob: any = await http.post('/store-tables/qrcode/batch', {
      storeId: user.currentStoreId,
      ids: selection.value.map((r) => r.id)
    }, { responseType: 'blob' })
    saveBlob(blob, '桌台二维码.zip')
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function openBatchCreate() {
  bc.areaId = activeArea.value || (areas.value[0] ? String(areas.value[0].id) : '')
  bc.startCode = ''
  bc.count = 5
  bc.seatCount = 4
  bc.tableTypeId = ''
  bc.sortStart = total.value + 1
  bcPreview.value = []
  bcDialog.value = true
  http.get('/store-tables/gen-code', { params: { storeId: user.currentStoreId } })
    .then((data: any) => { bc.startCode = data.tableCode || '' })
    .catch(() => {})
}

function buildPreview() {
  if (!bc.areaId) {
    ElMessage.warning('请选择区域')
    return
  }
  const m = /^([A-Za-z]*)(\d+)$/.exec(bc.startCode.trim())
  if (!m) {
    ElMessage.warning('起始编码需由字母和数字组成，如 A05')
    return
  }
  const prefix = m[1]
  const width = m[2].length
  const start = Number(m[2])
  const list: any[] = []
  for (let i = 0; i < bc.count; i++) {
    const code = prefix + String(start + i).padStart(width, '0')
    list.push({
      tableCode: code,
      tableName: code,
      seatCount: bc.seatCount,
      sortNo: bc.sortStart === undefined ? undefined : Number(bc.sortStart) + i
    })
  }
  bcPreview.value = list
}

async function submitBatchCreate() {
  if (!bcPreview.value.length) {
    ElMessage.warning('请先生成预览')
    return
  }
  for (const item of bcPreview.value) {
    if (!item.tableName || String(item.tableName).trim().length < 2) {
      ElMessage.warning(`桌台 ${item.tableCode} 的名称需为 2-20 个字`)
      return
    }
    if (!item.seatCount || Number(item.seatCount) < 1) {
      ElMessage.warning(`桌台 ${item.tableCode} 的人数需大于 0`)
      return
    }
  }
  bcSaving.value = true
  try {
    const data: any = await http.post('/store-tables/batch-create', {
      storeId: user.currentStoreId,
      areaId: bc.areaId,
      tableTypeId: bc.tableTypeId || 0,
      seatCount: bc.seatCount,
      items: bcPreview.value
    })
    if (data.failCount > 0) {
      const reasons = (data.failures || []).map((f: any) => `${f.tableCode}：${f.reason}`).join('；')
      ElMessage.warning(`成功 ${data.successCount} 条，失败 ${data.failCount} 条。${reasons}`)
    } else {
      ElMessage.success(`成功新增 ${data.successCount} 个桌台`)
    }
    bcDialog.value = false
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    bcSaving.value = false
  }
}

function openBatchUpdate() {
  if (!selection.value.length) {
    ElMessage.warning('请先勾选要修改的桌台')
    return
  }
  bu.areaOn = false
  bu.areaId = activeArea.value || ''
  bu.feeOn = false
  bu.attachFeeId = ''
  bu.reserveOn = false
  bu.acceptReserve = true
  bu.scanOn = false
  bu.scanOrderMode = 'default'
  bu.statusOn = false
  bu.status = 1
  bu.overtimeOn = false
  bu.overtimeStartMinutes = 0
  bu.overtimeAheadMinutes = 0
  bu.remindTimes = 0
  bu.remindIntervalMinutes = 5
  buDialog.value = true
}

async function submitBatchUpdate() {
  const body: any = { storeId: user.currentStoreId, ids: selection.value.map((r) => r.id) }
  if (bu.areaOn) {
    if (!bu.areaId) {
      ElMessage.warning('请选择区域')
      return
    }
    body.areaId = bu.areaId
  }
  if (bu.feeOn) body.attachFeeId = bu.attachFeeId || 0
  if (bu.reserveOn) body.acceptReserve = bu.acceptReserve ? 1 : 0
  if (bu.scanOn) body.scanOrderMode = bu.scanOrderMode
  if (bu.statusOn) body.status = bu.status
  if (bu.overtimeOn) {
    body.overtimeStartMinutes = bu.overtimeStartMinutes
    body.overtimeAheadMinutes = bu.overtimeAheadMinutes
    body.remindTimes = bu.remindTimes
    body.remindIntervalMinutes = bu.remindIntervalMinutes
  }
  if (Object.keys(body).length <= 2) {
    ElMessage.warning('请至少选择一项要修改的字段')
    return
  }
  try {
    await ElMessageBox.confirm(`将覆盖 ${selection.value.length} 个桌台的所选字段，是否继续？`, '批量修改',
      { type: 'warning' })
  } catch {
    return
  }
  buSaving.value = true
  try {
    const data: any = await http.put('/store-tables/batch-update', body)
    if (data.failCount > 0) {
      const reasons = (data.failures || []).map((f: any) => `${f.tableName || f.id}：${f.reason}`).join('；')
      ElMessage.warning(`成功 ${data.successCount} 条，失败 ${data.failCount} 条。${reasons}`)
    } else {
      ElMessage.success(`成功修改 ${data.successCount} 个桌台`)
    }
    buDialog.value = false
    selection.value = []
    load()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    buSaving.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadAreas(), loadTypes(), loadFees()])
  load()
})
</script>

<style scoped>
.table-layout {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: 14px;
  align-items: start;
}
.area-tree {
  padding: 8px 0;
}
.area-tree-title {
  padding: 8px 16px 10px;
  font-weight: 600;
  color: var(--muted);
  font-size: 13px;
}
.area-item {
  padding: 9px 16px;
  cursor: pointer;
  border-left: 3px solid transparent;
  transition: all 0.12s;
}
.area-item:hover {
  background: #fafbfe;
}
.area-item.active {
  background: #fff5f0;
  border-left-color: var(--brand);
  color: var(--brand-dark);
  font-weight: 600;
}
.area-empty {
  padding: 18px 16px;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.6;
}
.table-main {
  padding: 14px 16px 0;
  min-width: 0;
}
.table-toolbar {
  margin-bottom: 12px;
}
.qr-thumb {
  width: 56px;
  height: 56px;
  border: 1px solid var(--line);
  border-radius: 4px;
  display: block;
  margin: 0 auto;
}
.form-group {
  margin-bottom: 18px;
}
.group-title {
  font-weight: 600;
  padding-left: 10px;
  border-left: 3px solid #f56c6c;
  margin-bottom: 14px;
  line-height: 1.2;
}
.hint {
  font-size: 12px;
  line-height: 1.6;
}
.unit {
  margin-left: 8px;
  color: var(--muted);
  font-size: 12px;
}
</style>
