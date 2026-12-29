<template>
  <el-dialog :model-value="modelValue" title="吃法排序" width="720px" :close-on-click-modal="false"
             destroy-on-close @update:model-value="close" @open="init">
    <el-tabs v-model="tab">
      <el-tab-pane label="分组排序" name="group">
        <el-table :data="groupRows" size="small" height="360" stripe>
          <el-table-column label="序号" width="70" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column prop="groupName" label="吃法分组" />
          <el-table-column prop="eatWayCount" label="吃法数" width="90" align="center" />
          <el-table-column label="调整" width="220">
            <template #default="{ $index }">
              <el-button link type="primary" :disabled="$index === 0" @click="move('group', $index, -1)">上移</el-button>
              <el-button link type="primary" :disabled="$index === groupRows.length - 1"
                         @click="move('group', $index, 1)">下移</el-button>
              <el-button link type="primary" :disabled="$index === 0" @click="toTop('group', $index)">置顶</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="全部吃法排序" name="global">
        <el-table :data="allRows" size="small" height="360" stripe>
          <el-table-column label="序号" width="70" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column prop="eatWayName" label="吃法名称" />
          <el-table-column prop="groupName" label="吃法分组" width="140" />
          <el-table-column prop="addTypeName" label="加价类型" width="110" />
          <el-table-column label="调整" width="220">
            <template #default="{ $index }">
              <el-button link type="primary" :disabled="$index === 0" @click="move('global', $index, -1)">上移</el-button>
              <el-button link type="primary" :disabled="$index === allRows.length - 1"
                         @click="move('global', $index, 1)">下移</el-button>
              <el-button link type="primary" :disabled="$index === 0" @click="toTop('global', $index)">置顶</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="组内吃法排序" name="inGroup">
        <div class="toolbar">
          <el-select v-model="sortGroupId" placeholder="请选择吃法分组" style="width: 220px"
                     @change="loadGroupRows">
            <el-option v-for="g in groupRows" :key="g.id" :label="g.groupName" :value="g.id" />
          </el-select>
          <span class="muted" style="font-size: 12px">拖动顺序仅影响该分组内的吃法展示</span>
        </div>
        <el-table :data="groupWayRows" size="small" height="320" stripe>
          <el-table-column label="序号" width="70" align="center">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column prop="eatWayName" label="吃法名称" />
          <el-table-column prop="addTypeName" label="加价类型" width="110" />
          <el-table-column prop="status" label="状态" width="90" align="center">
            <template #default="{ row }">{{ row.status === 1 ? '启用' : '停用' }}</template>
          </el-table-column>
          <el-table-column label="调整" width="220">
            <template #default="{ $index }">
              <el-button link type="primary" :disabled="$index === 0" @click="move('inGroup', $index, -1)">上移</el-button>
              <el-button link type="primary" :disabled="$index === groupWayRows.length - 1"
                         @click="move('inGroup', $index, 1)">下移</el-button>
              <el-button link type="primary" :disabled="$index === 0" @click="toTop('inGroup', $index)">置顶</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="saveCurrent">保存当前页签排序</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; groups: any[]; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const tab = ref('group')
const groupRows = ref<any[]>([])
const allRows = ref<any[]>([])
const groupWayRows = ref<any[]>([])
const sortGroupId = ref('')
const saving = ref(false)

async function init() {
  tab.value = 'group'
  sortGroupId.value = ''
  groupWayRows.value = []
  await Promise.all([loadGroups(), loadAllRows()])
}

async function loadGroups() {
  try {
    const data: any = await http.get('/eat-way-groups', { params: { storeId: props.storeId || undefined } })
    groupRows.value = data || []
  } catch {
    groupRows.value = []
  }
}

async function loadAllRows() {
  const list: any[] = []
  try {
    for (let page = 1; page <= 20; page += 1) {
      const data: any = await http.get('/eat-ways', {
        params: { storeId: props.storeId || undefined, status: -1, page, size: 200 }
      })
      list.push(...(data.records || []))
      if (page * 200 >= Number(data.total || 0)) break
    }
  } catch {
    /* 已提示 */
  }
  allRows.value = list
}

async function loadGroupRows() {
  if (!sortGroupId.value) {
    groupWayRows.value = []
    return
  }
  const list: any[] = []
  try {
    for (let page = 1; page <= 20; page += 1) {
      const data: any = await http.get('/eat-ways', {
        params: { groupId: sortGroupId.value, status: -1, page, size: 200 }
      })
      list.push(...(data.records || []))
      if (page * 200 >= Number(data.total || 0)) break
    }
  } catch {
    /* 已提示 */
  }
  groupWayRows.value = list
}

type SortKey = 'group' | 'global' | 'inGroup'

function targetOf(key: SortKey) {
  return key === 'group' ? groupRows : key === 'global' ? allRows : groupWayRows
}

function move(key: SortKey, index: number, delta: number) {
  const ref = targetOf(key)
  const next = index + delta
  if (next < 0 || next >= ref.value.length) return
  const copy = [...ref.value]
  const [item] = copy.splice(index, 1)
  copy.splice(next, 0, item)
  ref.value = copy
}

function toTop(key: SortKey, index: number) {
  if (index === 0) return
  const ref = targetOf(key)
  const copy = [...ref.value]
  const [item] = copy.splice(index, 1)
  copy.unshift(item)
  ref.value = copy
}

async function saveCurrent() {
  saving.value = true
  try {
    if (tab.value === 'group') {
      await http.put('/eat-way-groups/sort', { ids: groupRows.value.map((r) => r.id) })
    } else if (tab.value === 'global') {
      await http.put('/eat-ways/global-sort', { ids: allRows.value.map((r) => r.id) })
    } else {
      if (!sortGroupId.value) {
        ElMessage.warning('请选择吃法分组')
        return
      }
      await http.put('/eat-ways/group-sort', {
        groupId: sortGroupId.value,
        ids: groupWayRows.value.map((r) => r.id)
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
.toolbar { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
</style>
