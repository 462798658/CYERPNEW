<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>员工管理</h2>
        <p>账号、岗位、所属门店与角色授权 · 共 {{ total }} 个账号</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增员工</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-input v-model="keyword" placeholder="账号 / 姓名 / 工号" clearable style="width: 220px" @keyup.enter="search" />
        <el-select v-if="!storeScoped" v-model="storeId" placeholder="全部门店" clearable filterable style="width: 180px">
          <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="search">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <div class="spacer" />
        <span class="muted">数据范围：{{ scopeLabel }}</span>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="employee_no" label="工号" width="110" />
          <el-table-column prop="username" label="登录账号" width="140" />
          <el-table-column prop="real_name" label="姓名" width="110" />
          <el-table-column prop="position" label="岗位" width="120" />
          <el-table-column prop="storeName" label="所属门店" min-width="140" />
          <el-table-column label="角色" min-width="180">
            <template #default="{ row }">
              <el-tag v-for="n in row.roleNames" :key="n" size="small" effect="plain" style="margin-right: 4px">{{ n }}</el-tag>
              <span v-if="!row.roleNames?.length" class="muted">未分配</span>
            </template>
          </el-table-column>
          <el-table-column prop="phone_cipher" label="手机号" width="130" />
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="last_login_at" label="最后登录" width="170" />
          <el-table-column label="操作" width="200" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button link type="warning" @click="resetPassword(row)">重置密码</el-button>
              <el-button v-if="!row.is_platform_admin" link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无员工" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background @size-change="load" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialog" :title="editing ? '编辑员工' : '新增员工'" width="640px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="登录账号" required>
              <el-input v-model="form.username" :disabled="!!editing" placeholder="登录账号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" required><el-input v-model="form.realName" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工号"><el-input v-model="form.employeeNo" placeholder="留空自动生成" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="岗位"><el-input v-model="form.position" placeholder="如 店长 / 收银员" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属门店">
              <el-select v-model="form.storeId" placeholder="总部/不限" clearable filterable style="width: 100%" :disabled="storeScoped">
                <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="正常" inactive-text="停用" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="初始密码" v-if="!editing">
              <el-input v-model="form.password" placeholder="默认 123456" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="分配角色">
              <el-select v-model="form.roleIds" multiple filterable placeholder="请选择角色" style="width: 100%">
                <el-option v-for="r in roles" :key="r.id" :label="r.role_name" :value="Number(r.id)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore() as any
const rows = ref<any[]>([])
const roles = ref<any[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const keyword = ref('')
const storeId = ref<number | undefined>()
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const editing = ref<any>(null)
const form = reactive<any>({ username: '', realName: '', employeeNo: '', position: '', phone: '', storeId: undefined, status: 1, password: '', roleIds: [], remark: '' })

const storeScoped = computed(() => Number(user.user?.dataScope ?? 5) === 5)
const scopeLabel = computed(() => {
  if (user.isPlatform) return '平台全部数据'
  if (storeScoped.value) return '本门店'
  if (storeId.value) return user.stores.find((s: any) => Number(s.id) === storeId.value)?.storeName || '指定门店'
  return '总部 / 全部门店'
})

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/system/users/page', {
      params: { keyword: keyword.value || undefined, storeId: storeId.value, pageNum: pageNum.value, pageSize: pageSize.value }
    })
    rows.value = data.records || []
    total.value = Number(data.total || 0)
  } finally {
    loading.value = false
  }
}

async function loadRoles() {
  roles.value = (await http.get('/system/roles')) as any
}

function search() {
  pageNum.value = 1
  load()
}

function resetQuery() {
  keyword.value = ''
  storeId.value = undefined
  search()
}

function openCreate() {
  editing.value = null
  Object.assign(form, { username: '', realName: '', employeeNo: '', position: '', phone: '', storeId: undefined, status: 1, password: '', roleIds: [], remark: '' })
  dialog.value = true
}

function openEdit(row: any) {
  editing.value = row
  Object.assign(form, {
    username: row.username,
    realName: row.real_name,
    employeeNo: row.employee_no,
    position: row.position,
    phone: row.phone_cipher,
    storeId: row.store_id ? Number(row.store_id) : undefined,
    status: Number(row.status ?? 1),
    password: '',
    roleIds: (row.roleIds || []).map((x: any) => Number(x)),
    remark: ''
  })
  dialog.value = true
}

async function save() {
  if (!form.username || !form.realName) {
    ElMessage.warning('账号与姓名不能为空')
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await http.put(`/system/users/${editing.value.id}`, { ...form })
    } else {
      await http.post('/system/users', { ...form })
    }
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function resetPassword(row: any) {
  await ElMessageBox.confirm(`确认将 ${row.real_name} 的密码重置为 123456？`, '重置密码', { type: 'warning' })
  await http.post(`/system/users/${row.id}/reset-password`)
  ElMessage.success('密码已重置为 123456')
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除员工 ${row.real_name}？`, '删除确认', { type: 'warning' })
  await http.delete(`/system/users/${row.id}`)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  await loadRoles()
  load()
})
</script>
