<template>
  <ComboForm v-if="formVisible" :combo-id="editingId" @back="closeForm" @saved="onSaved" />
  <div v-else class="page">
    <div class="page-head">
      <div>
        <h2>套餐设置</h2>
        <p>共 {{ total }} 个套餐 · 维护套餐信息、售卖规则与套餐组成，收银端按售卖时间取数</p>
      </div>
    </div>

    <section class="panel">
      <div class="toolbar row-one">
        <el-button type="primary" :icon="Plus" :disabled="!canCreate" @click="openCreate">新增套餐</el-button>
        <el-button :icon="Delete" :disabled="!canDelete || !selection.length" @click="batchRemove">删除</el-button>
        <div class="spacer" />
        <el-select v-if="!user.isStoreScoped" v-model="storeId" clearable filterable placeholder="全部门店"
                   style="width: 170px" @change="search">
          <el-option v-for="s in stores" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-select v-model="saleStatus" style="width: 120px" @change="search">
          <el-option label="全部状态" :value="-1" />
          <el-option label="未开始" :value="0" />
          <el-option label="进行中" :value="1" />
          <el-option label="已停用" :value="2" />
        </el-select>
      </div>
      <div class="toolbar row-two">
        <el-input v-model="keyword" placeholder="输入套餐名称查询" clearable style="width: 260px"
                  @keyup.enter="search" />
        <el-button type="primary" :icon="Search" @click="search">查询</el-button>
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="muted" style="font-size: 12px">已选 {{ selection.length }} 项</span>
      </div>

      <div class="table-wrap">
        <el-table ref="tableRef" v-loading="loading" :data="rows" stripe row-key="id"
                  @selection-change="(s: any[]) => (selection = s)" @sort-change="onSortChange">
          <el-table-column type="selection" width="46" fixed="left" />
          <el-table-column label="序号" width="60" fixed="left">
            <template #default="{ $index }">{{ (pageNum - 1) * pageSize + $index + 1 }}</template>
          </el-table-column>
          <el-table-column prop="comboName" label="套餐名称" min-width="210" sortable="custom">
            <template #default="{ row }">
              <div class="name-cell">
                <span class="combo-name">{{ row.comboName }}</span>
                <el-tag v-if="row.storeId === 0" size="small" effect="plain" type="warning">总部通用</el-tag>
                <el-tag v-else size="small" effect="plain" type="info">{{ row.storeName || '门店自建' }}</el-tag>
              </div>
              <div v-if="row.pinyinCode" class="muted desc-line">{{ row.pinyinCode }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="categoryName" label="菜品分类" width="120" sortable="custom">
            <template #default="{ row }">{{ row.categoryName || '—' }}</template>
          </el-table-column>
          <el-table-column prop="price" label="价格" width="100" align="right" sortable="custom">
            <template #default="{ row }"><span class="price">¥{{ money(row.price) }}</span></template>
          </el-table-column>
          <el-table-column prop="memberPrice1" label="会员价1" width="100" align="right" sortable="custom">
            <template #default="{ row }">¥{{ money(row.memberPrice1) }}</template>
          </el-table-column>
          <el-table-column prop="unit" label="单位" width="70" sortable="custom">
            <template #default="{ row }">{{ row.unit || '—' }}</template>
          </el-table-column>
          <el-table-column prop="comboType" label="套餐类型" width="100" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="row.comboType === 1 ? 'danger' : 'primary'" size="small" effect="plain">
                {{ row.comboTypeName }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="channel" label="所属渠道" width="110" sortable="custom">
            <template #default="{ row }">{{ row.channelName }}</template>
          </el-table-column>
          <el-table-column prop="discountable" label="是否可折" width="96" sortable="custom" align="center">
            <template #default="{ row }">
              <el-tag :type="row.discountable ? 'success' : 'info'" size="small" effect="plain">
                {{ row.discountable ? '是' : '否' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="posCode" label="点菜宝编码" width="120" sortable="custom">
            <template #default="{ row }">{{ row.posCode || '—' }}</template>
          </el-table-column>
          <el-table-column prop="saleStatus" label="状态" width="100" sortable="custom">
            <template #default="{ row }">
              <el-tag :type="statusTag(row.saleStatus)" effect="light">{{ statusText(row.saleStatus) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" :disabled="!canUpdate || row.readOnly" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" :disabled="!canDelete || row.readOnly" @click="removeOne(row)">删除</el-button>
              <el-button link :type="row.status === 2 ? 'success' : 'warning'" :disabled="!canStatus || row.readOnly"
                         @click="toggleStatus(row)">{{ row.status === 2 ? '启用' : '停用' }}</el-button>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无套餐" :image-size="80" /></template>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper"
                       background @size-change="load" @current-change="load" />
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import ComboForm from './combo/ComboForm.vue'

const user = useUserStore()
const rows = ref<any[]>([])
const total = ref(0)
const loading = ref(false)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const storeId = ref('')
const saleStatus = ref(1)
const sortField = ref('')
const sortOrder = ref('')
const selection = ref<any[]>([])
const stores = ref<any[]>([])
const formVisible = ref(false)
const editingId = ref<number | null>(null)
const tableRef = ref<any>(null)

const canCreate = computed(() => user.hasPerm('basic:combo:create'))
const canUpdate = computed(() => user.hasPerm('basic:combo:update'))
const canDelete = computed(() => user.hasPerm('basic:combo:delete'))
const canStatus = computed(() => user.hasPerm('basic:combo:status'))

function money(v: any) {
  return Number(v || 0).toFixed(2)
}

function statusText(status: number) {
  return status === 1 ? '进行中' : status === 0 ? '未开始' : '已停用'
}

function statusTag(status: number) {
  return status === 1 ? 'success' : status === 0 ? 'primary' : 'info'
}

async function load() {
  loading.value = true
  try {
    const data: any = await http.get('/combos', {
      params: {
        storeId: storeId.value || undefined,
        saleStatus: saleStatus.value < 0 ? undefined : saleStatus.value,
        keyword: keyword.value.trim() || undefined,
        sortField: sortField.value || undefined,
        sortOrder: sortOrder.value || undefined,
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

async function loadStores() {
  if (user.isStoreScoped) return
  try {
    const data: any = await http.get('/combos/options')
    stores.value = data.stores || []
  } catch {
    stores.value = []
  }
}

function search() {
  pageNum.value = 1
  load()
}

function reset() {
  keyword.value = ''
  storeId.value = ''
  saleStatus.value = 1
  sortField.value = ''
  sortOrder.value = ''
  search()
}

function onSortChange({ prop, order }: any) {
  if (!order) {
    sortField.value = ''
    sortOrder.value = ''
  } else {
    sortField.value = prop
    sortOrder.value = order === 'ascending' ? 'asc' : 'desc'
  }
  search()
}

function openCreate() {
  editingId.value = null
  formVisible.value = true
}

function openEdit(row: any) {
  editingId.value = Number(row.id)
  formVisible.value = true
}

function closeForm() {
  formVisible.value = false
  editingId.value = null
}

function onSaved() {
  closeForm()
  load()
}

async function toggleStatus(row: any) {
  const next = row.status === 2 ? 1 : 2
  try {
    await ElMessageBox.confirm(next === 2 ? `确认停用「${row.comboName}」？停用后收银端不再展示。`
      : `确认启用「${row.comboName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.patch(`/combos/${row.id}/status`, { status: next })
    ElMessage.success(next === 2 ? '已停用' : '已启用')
    load()
  } catch {
    /* 已提示 */
  }
}

async function removeOne(row: any) {
  try {
    await ElMessageBox.confirm(`确认删除套餐「${row.comboName}」？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    await http.delete(`/combos/${row.id}`)
    ElMessage.success('删除成功')
    load()
  } catch {
    /* 已提示 */
  }
}

async function batchRemove() {
  if (!selection.value.length) return
  try {
    await ElMessageBox.confirm(`确认删除所选 ${selection.value.length} 个套餐？`, '提示', { type: 'warning' })
  } catch {
    return
  }
  try {
    const data: any = await http.delete('/combos/batch', { data: { ids: selection.value.map((r) => r.id) } })
    if (data.failCount > 0) {
      const lines = (data.failures || []).map((f: any) => `${f.comboName || f.id}：${f.reason}`).join('\n')
      await ElMessageBox.alert(`成功删除 ${data.successCount} 个，失败 ${data.failCount} 个\n${lines}`, '删除结果')
    } else {
      ElMessage.success(`已删除 ${data.successCount} 个套餐`)
    }
    selection.value = []
    load()
  } catch {
    /* 已提示 */
  }
}

onMounted(() => {
  loadStores()
  load()
})
</script>

<style scoped>
.row-one, .row-two { margin-bottom: 10px; }
.name-cell { display: flex; align-items: center; gap: 6px; }
.combo-name { font-weight: 500; }
.desc-line { font-size: 12px; margin-top: 2px; }
.price { color: var(--brand); font-weight: 600; }
</style>
