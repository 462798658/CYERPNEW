<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>角色管理</h2>
        <p>角色类型、数据范围与菜单按钮授权 · 共 {{ rows.length }} 个角色</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="openCreate">新增角色</el-button>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" stripe>
          <el-table-column prop="role_name" label="角色名称" min-width="150" />
          <el-table-column prop="role_code" label="角色编码" min-width="150" />
          <el-table-column label="角色类型" width="110">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ roleTypeName(row.role_type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="数据范围" width="120">
            <template #default="{ row }">{{ scopeName(row.data_scope) }}</template>
          </el-table-column>
          <el-table-column label="账号数" width="90" align="right">
            <template #default="{ row }">{{ row.user_count }}</template>
          </el-table-column>
          <el-table-column label="授权菜单" width="100" align="right">
            <template #default="{ row }">{{ row.menuCount }}</template>
          </el-table-column>
          <el-table-column label="类型" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="row.is_system === 1 ? 'warning' : 'info'" effect="plain">{{ row.is_system === 1 ? '内置' : '自定义' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="openAuth(row)">分配权限</el-button>
              <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.is_system !== 1" link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无角色" :image-size="80" /></template>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="dialog" :title="editing ? '编辑角色' : '新增角色'" width="560px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="角色名称" required><el-input v-model="form.roleName" /></el-form-item>
        <el-form-item label="角色编码">
          <el-input v-model="form.roleCode" placeholder="留空自动生成" />
        </el-form-item>
        <el-form-item label="角色类型" required>
          <el-select v-model="form.roleType" style="width: 100%">
            <el-option label="总部角色" :value="2" />
            <el-option label="门店角色" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据范围" required>
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option label="全部门店（租户级）" :value="2" />
            <el-option label="指定区域" :value="3" />
            <el-option label="指定门店" :value="4" />
            <el-option label="本门店" :value="5" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="authDialog" :title="`分配权限 · ${authRole?.role_name || ''}`" width="720px" destroy-on-close>
      <div class="toolbar" style="margin-bottom: 10px">
        <el-radio-group v-model="clientType" @change="loadTree">
          <el-radio-button :value="1">总部端菜单</el-radio-button>
          <el-radio-button :value="2">门店端菜单</el-radio-button>
        </el-radio-group>
        <div class="spacer" />
        <el-checkbox v-model="expandAll" @change="toggleExpand">展开全部</el-checkbox>
      </div>
      <div style="max-height: 52vh; overflow: auto; border: 1px solid var(--el-border-color-light); border-radius: 6px; padding: 8px">
        <el-tree
          ref="treeRef"
          :data="tree"
          node-key="id"
          show-checkbox
          default-expand-all
          :props="{ label: 'name', children: 'children' }"
          :empty-text="'暂无菜单'"
        >
          <template #default="{ data }">
            <span>
              {{ data.name }}
              <el-tag v-if="data.type === 3" size="small" type="info" effect="plain" style="margin-left: 6px">按钮</el-tag>
              <span v-if="data.perm" class="muted" style="margin-left: 6px; font-size: 12px">{{ data.perm }}</span>
            </span>
          </template>
        </el-tree>
      </div>
      <template #footer>
        <el-button @click="authDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAuth">保存授权</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import http from '@/api/http'

const rows = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const dialog = ref(false)
const authDialog = ref(false)
const editing = ref<any>(null)
const authRole = ref<any>(null)
const tree = ref<any[]>([])
const treeRef = ref<any>()
const clientType = ref(1)
const expandAll = ref(true)
let roleMenuIds: string[] = []
const form = reactive<any>({ roleName: '', roleCode: '', roleType: 2, dataScope: 2, remark: '' })

function roleTypeName(t: any) {
  return { 1: '平台', 2: '总部', 3: '门店' }[Number(t)] || '-'
}
function scopeName(s: any) {
  return { 1: '平台', 2: '全部门店', 3: '指定区域', 4: '指定门店', 5: '本门店' }[Number(s)] || '-'
}

async function load() {
  loading.value = true
  try {
    rows.value = (await http.get('/system/roles')) as any
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, { roleName: '', roleCode: '', roleType: 2, dataScope: 2, remark: '' })
  dialog.value = true
}

function openEdit(row: any) {
  editing.value = row
  Object.assign(form, {
    roleName: row.role_name,
    roleCode: row.role_code,
    roleType: Number(row.role_type),
    dataScope: Number(row.data_scope),
    remark: row.remark || ''
  })
  dialog.value = true
}

async function save() {
  if (!form.roleName) {
    ElMessage.warning('请填写角色名称')
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await http.put(`/system/roles/${editing.value.id}`, { ...form })
    } else {
      await http.post('/system/roles', { ...form })
    }
    ElMessage.success('保存成功')
    dialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除角色 ${row.role_name}？`, '删除确认', { type: 'warning' })
  await http.delete(`/system/roles/${row.id}`)
  ElMessage.success('已删除')
  load()
}

async function openAuth(row: any) {
  authRole.value = row
  clientType.value = Number(row.role_type) === 3 ? 2 : 1
  roleMenuIds = ((await http.get(`/system/roles/${row.id}/menus`)) as any).map((x: any) => String(x))
  authDialog.value = true
  await loadTree()
}

function collectLeafIds(nodes: any[], out: Set<string>) {
  for (const n of nodes) {
    if (n.children?.length) collectLeafIds(n.children, out)
    else out.add(String(n.id))
  }
}

async function loadTree() {
  tree.value = (await http.get('/system/menus', { params: { clientType: clientType.value } })) as any
  await nextTick()
  const leaves = new Set<string>()
  collectLeafIds(tree.value, leaves)
  const checked = roleMenuIds.filter((id) => leaves.has(id))
  treeRef.value?.setCheckedKeys(checked)
}

function toggleExpand(v: any) {
  const nodes = treeRef.value?.store?.nodesMap || {}
  Object.values(nodes).forEach((n: any) => (n.expanded = v))
}

async function saveAuth() {
  const checked: string[] = treeRef.value?.getCheckedKeys() || []
  const half: string[] = treeRef.value?.getHalfCheckedKeys() || []
  const treeIds = new Set<string>()
  const walk = (nodes: any[]) => nodes.forEach((n) => { treeIds.add(String(n.id)); if (n.children?.length) walk(n.children) })
  walk(tree.value)
  const others = roleMenuIds.filter((id) => !treeIds.has(id))
  const menuIds = Array.from(new Set([...checked, ...half, ...others])).map((x) => Number(x))
  saving.value = true
  try {
    await http.put(`/system/roles/${authRole.value.id}`, {
      roleName: authRole.value.role_name,
      roleCode: authRole.value.role_code,
      roleType: Number(authRole.value.role_type),
      dataScope: Number(authRole.value.data_scope),
      remark: authRole.value.remark || '',
      menuIds
    })
    ElMessage.success('授权已保存')
    authDialog.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>
