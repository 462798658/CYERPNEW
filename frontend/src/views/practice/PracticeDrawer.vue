<template>
  <el-drawer :model-value="modelValue" :title="practice ? '做法设置-编辑' : '做法设置-新增'" size="880px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <div class="toolbar">
      <el-button v-if="!practice" type="primary" plain :icon="Plus" @click="addRow">新增一行做法</el-button>
      <div class="spacer" />
      <span class="muted" style="font-size: 12px">做法分组</span>
      <el-select v-model="batchGroupId" filterable placeholder="应用到所有行" style="width: 180px"
                 @change="applyGroup">
        <el-option v-for="g in writableGroups" :key="g.id" :label="g.groupName" :value="String(g.id)" />
      </el-select>
    </div>

    <el-table :data="rows" border size="small">
      <el-table-column label="序号" type="index" width="56" />
      <el-table-column label="做法分组" width="180">
        <template #default="{ row }">
          <el-select v-model="row.groupId" filterable size="small" placeholder="请选择分组" style="width: 100%">
            <el-option v-for="g in writableGroups" :key="g.id" :label="g.groupName" :value="String(g.id)" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="做法名称" min-width="150">
        <template #default="{ row }">
          <el-input v-model="row.practiceName" size="small" maxlength="20" placeholder="必填，同组内唯一" />
        </template>
      </el-table-column>
      <el-table-column label="加价类型" width="120">
        <template #default="{ row }">
          <el-select v-model="row.addType" size="small" @change="() => onTypeChange(row)">
            <el-option label="不加" :value="0" />
            <el-option label="加价" :value="1" />
            <el-option label="减价" :value="2" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="加价金额" width="130">
        <template #default="{ row }">
          <el-input-number v-model="row.addAmount" size="small" :min="0" :max="99999.99" :precision="2"
                           :controls="false" :disabled="row.addType === 0" style="width: 100%" />
        </template>
      </el-table-column>
      <el-table-column label="点菜宝编码" width="140">
        <template #default="{ row }">
          <el-input v-model="row.posCode" size="small" maxlength="32" placeholder="选填" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="70" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" :disabled="!!practice" :icon="Delete" @click="removeRow($index)" />
        </template>
      </el-table-column>
      <template #empty><el-empty description="请点击「新增一行做法」" :image-size="60" /></template>
    </el-table>

    <div class="drawer-foot">
      <el-checkbox v-model="syncDishAmount" :disabled="!practice">
        同步菜品私有做法金额
        <el-tooltip content="勾选后，金额变更会覆盖所有已引用该做法的菜品私有做法金额；不勾选只改公共库" placement="top">
          <el-icon class="tip-icon"><QuestionFilled /></el-icon>
        </el-tooltip>
      </el-checkbox>
      <div class="spacer" />
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, QuestionFilled } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{
  modelValue: boolean
  practice: any
  groups: any[]
  defaultGroupId: string
  storeId?: string
}>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const rows = ref<any[]>([])
const batchGroupId = ref('')
const syncDishAmount = ref(false)
const saving = ref(false)

const writableGroups = computed(() => (props.groups || []).filter((g) => !g.readOnly
  && (g.status === 1 || (props.practice && String(props.practice.groupId) === String(g.id)))))

function firstGroupId() {
  const wanted = props.defaultGroupId
  if (wanted && writableGroups.value.some((g) => String(g.id) === wanted)) return wanted
  return writableGroups.value.length ? String(writableGroups.value[0].id) : ''
}

function emptyRow() {
  return { groupId: firstGroupId(), practiceName: '', addType: 0, addAmount: 0, posCode: '' }
}

function init() {
  syncDishAmount.value = false
  batchGroupId.value = ''
  if (props.practice) {
    rows.value = [{
      groupId: String(props.practice.groupId || firstGroupId()),
      practiceName: props.practice.practiceName || '',
      addType: Number(props.practice.addType || 0),
      addAmount: Number(props.practice.addAmount || 0),
      posCode: props.practice.posCode || ''
    }]
  } else {
    rows.value = [emptyRow()]
  }
}

function addRow() {
  rows.value.push(emptyRow())
}

function removeRow(index: number) {
  rows.value.splice(index, 1)
}

function onTypeChange(row: any) {
  if (row.addType === 0) row.addAmount = 0
}

function applyGroup(groupId: string) {
  if (!groupId) return
  rows.value.forEach((r) => (r.groupId = groupId))
}

async function save() {
  const items: any[] = []
  for (let i = 0; i < rows.value.length; i++) {
    const r = rows.value[i]
    const name = String(r.practiceName || '').trim()
    if (!name && !r.posCode) continue
    if (!r.groupId) {
      ElMessage.warning(`第 ${i + 1} 行请选择做法分组`)
      return
    }
    if (!name) {
      ElMessage.warning(`第 ${i + 1} 行请填写做法名称`)
      return
    }
    if (Number(r.addType) !== 0 && !(Number(r.addAmount) > 0)) {
      ElMessage.warning(`第 ${i + 1} 行加价/减价金额必须大于 0`)
      return
    }
    items.push({
      groupId: r.groupId,
      practiceName: name,
      addType: Number(r.addType || 0),
      addAmount: Number(r.addAmount || 0),
      posCode: String(r.posCode || '').trim()
    })
  }
  if (!items.length) {
    ElMessage.warning('请至少填写一行做法')
    return
  }

  saving.value = true
  try {
    if (props.practice) {
      await http.put(`/practices/${props.practice.id}`, { ...items[0], syncDishAmount: syncDishAmount.value })
      ElMessage.success('保存成功')
      emit('saved')
      close(false)
      return
    }
    const data: any = await http.post('/practices/batch', {
      items,
      storeId: props.storeId || undefined,
      syncDishAmount: false
    })
    if (data.failCount > 0) {
      const lines = (data.failures || []).map((f: any) => `第 ${f.row} 行「${f.practiceName || ''}」：${f.reason}`)
      await ElMessageBox.alert(`成功 ${data.successCount} 条，失败 ${data.failCount} 条\n${lines.join('\n')}`, '保存结果')
      emit('saved')
      const failedRows: any[] = []
      ;(data.failures || []).forEach((f: any) => {
        const src = rows.value[Number(f.row) - 1]
        if (src) failedRows.push(src)
      })
      rows.value = failedRows.length ? failedRows : [emptyRow()]
    } else {
      ElMessage.success(`已保存 ${data.successCount} 条做法`)
      emit('saved')
      close(false)
    }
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
.drawer-foot { display: flex; align-items: center; gap: 10px; margin-top: 16px; }
.tip-icon { margin-left: 4px; color: var(--muted); }
</style>
