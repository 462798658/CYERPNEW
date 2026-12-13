<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>租户管理</h2>
        <p>平台商户开通、套餐与服务期 · 共 {{ total }} 个租户</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">开通租户</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="租户名称 / 编码" clearable style="width: 240px" @keyup.enter="search" />
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <div class="spacer" />
        <span class="muted">仅平台管理员可访问</span>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="tenant_code" label="租户编码" width="120" />
          <el-table-column prop="tenant_name" label="租户名称" min-width="160" />
          <el-table-column label="业态" width="90">
            <template #default="{ row }">{{ industryName(row.industry_type) }}</template>
          </el-table-column>
          <el-table-column prop="contact_name" label="联系人" width="110" />
          <el-table-column prop="contact_phone" label="联系电话" width="140" />
          <el-table-column label="门店 / 账号" width="120" align="center">
            <template #default="{ row }">{{ row.storeCount }} / {{ row.userCount }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)" effect="plain">{{ statusName(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="expire_at" label="服务到期" width="170" />
          <el-table-column prop="created_at" label="开通时间" width="170" />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无租户" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" layout="total, prev, pager, next" background @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="createDialog" title="开通租户" width="600px" destroy-on-close>
      <el-form label-width="100px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="租户编码" required><el-input v-model="createForm.tenantCode" placeholder="如 XWF002" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="租户名称" required><el-input v-model="createForm.tenantName" placeholder="品牌名称" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业态">
              <el-select v-model="createForm.industryType" style="width: 100%">
                <el-option label="正餐" :value="1" />
                <el-option label="快餐" :value="2" />
                <el-option label="火锅" :value="3" />
                <el-option label="简餐/其他" :value="4" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人"><el-input v-model="createForm.contactName" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话"><el-input v-model="createForm.contactPhone" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="管理员账号"><el-input v-model="createForm.adminUsername" placeholder="默认 admin+编码" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="管理员密码"><el-input v-model="createForm.adminPassword" placeholder="默认 123456" /></el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="create">开通</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editDialog" title="编辑租户" width="520px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="租户名称"><el-input v-model="editForm.tenantName" /></el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editForm.status" style="width: 100%">
            <el-option label="停用" :value="0" />
            <el-option label="正常" :value="1" />
            <el-option label="试用" :value="2" />
            <el-option label="已到期" :value="3" />
            <el-option label="已注销" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="门店上限"><el-input-number v-model="editForm.maxStore" :min="1" :max="999" /></el-form-item>
        <el-form-item label="账号上限"><el-input-number v-model="editForm.maxUser" :min="1" :max="9999" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const loading = ref(false)
const saving = ref(false)
const createDialog = ref(false)
const editDialog = ref(false)
const createForm = reactive<any>({ tenantCode: '', tenantName: '', industryType: 1, contactName: '', contactPhone: '', adminUsername: '', adminPassword: '' })
const editForm = reactive<any>({ id: 0, tenantName: '', status: 1, maxStore: 5, maxUser: 50 })

function industryName(v: any) {
  return { 1: '正餐', 2: '快餐', 3: '火锅', 4: '简餐' }[Number(v)] || '-'
}
function statusName(v: any) {
  return { 0: '停用', 1: '正常', 2: '试用', 3: '已到期', 4: '已注销' }[Number(v)] || '-'
}
function statusType(v: any) {
  return Number(v) === 1 ? 'success' : Number(v) === 2 ? 'warning' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/system/tenants/page', {
      params: { keyword: keyword.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  load()
}

function openCreate() {
  Object.assign(createForm, { tenantCode: '', tenantName: '', industryType: 1, contactName: '', contactPhone: '', adminUsername: '', adminPassword: '' })
  createDialog.value = true
}

async function create() {
  if (!createForm.tenantCode || !createForm.tenantName) {
    ElMessage.warning('租户编码与名称不能为空')
    return
  }
  saving.value = true
  try {
    const data: any = await http.post('/system/tenants', { ...createForm })
    createDialog.value = false
    await ElMessageBox.alert(
      `租户已开通，管理员账号：${data.adminUsername}，初始密码：${createForm.adminPassword || '123456'}`,
      '开通成功',
      { confirmButtonText: '知道了' }
    )
    load()
  } finally {
    saving.value = false
  }
}

function openEdit(row: any) {
  Object.assign(editForm, {
    id: row.id,
    tenantName: row.tenant_name,
    status: Number(row.status ?? 1),
    maxStore: Number(row.max_store ?? 5),
    maxUser: Number(row.max_user ?? 50)
  })
  editDialog.value = true
}

async function saveEdit() {
  saving.value = true
  try {
    await http.put(`/system/tenants/${editForm.id}`, { ...editForm })
    ElMessage.success('已保存')
    editDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
