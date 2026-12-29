<template>
  <el-dialog :model-value="modelValue" :title="eatWay ? '吃法设置-编辑' : '吃法设置-新增'" width="560px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <el-form label-width="90px">
      <el-form-item label="吃法分组" required>
        <el-select v-model="form.groupId" placeholder="请选择吃法分组" filterable style="width: 100%">
          <el-option v-for="g in groupOptions" :key="g.id" :label="g.groupName" :value="g.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="吃法名称" required>
        <el-input v-model="form.eatWayName" maxlength="20" show-word-limit placeholder="如 清淡 / 去盐 / 清蒸" />
      </el-form-item>
      <el-form-item label="出品档口">
        <el-select v-model="form.outputStationId" placeholder="请选择出品档口" clearable style="width: 100%">
          <el-option v-for="s in stations" :key="s.id" :label="s.label" :value="s.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="加价类型">
        <el-select v-model="form.addType" style="width: 100%">
          <el-option label="不加" value="none" />
          <el-option label="整份加" value="whole" />
          <el-option label="按数量加" value="quantity" />
        </el-select>
      </el-form-item>
      <el-form-item label="加价金额">
        <el-input-number v-model="form.addAmount" :min="0" :precision="2" :step="1" :disabled="form.addType === 'none'"
                         controls-position="right" style="width: 100%" />
        <div class="muted hint">
          <template v-if="form.addType === 'none'">「不加」时金额固定为 0，不可编辑。</template>
          <template v-else-if="form.addType === 'whole'">整份加：对整份菜品固定加收该金额，与数量无关。</template>
          <template v-else>按数量加：加价金额 × 选择份数累计。</template>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{
  modelValue: boolean
  eatWay: any
  groups: any[]
  defaultGroupId?: string
  stations: any[]
  storeId?: string
}>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const form = reactive({
  groupId: '',
  eatWayName: '',
  outputStationId: '',
  addType: 'none',
  addAmount: 0
})
const saving = ref(false)

const groupOptions = computed(() => {
  const list = (props.groups || []).filter((g) => g.status === 1 || g.id === form.groupId)
  return list
})

function init() {
  if (props.eatWay) {
    form.groupId = String(props.eatWay.groupId || '')
    form.eatWayName = props.eatWay.eatWayName || ''
    form.outputStationId = props.eatWay.outputStationId && props.eatWay.outputStationId !== '0'
      ? String(props.eatWay.outputStationId) : ''
    form.addType = props.eatWay.addType || 'none'
    form.addAmount = Number(props.eatWay.addAmount || 0)
    return
  }
  form.groupId = props.defaultGroupId ? String(props.defaultGroupId) : ''
  form.eatWayName = ''
  form.outputStationId = ''
  form.addType = 'none'
  form.addAmount = 0
}

watch(() => form.addType, (val) => {
  if (val === 'none') form.addAmount = 0
})

async function submit() {
  if (!form.groupId) {
    ElMessage.warning('请选择吃法分组')
    return
  }
  const name = form.eatWayName.trim()
  if (!name) {
    ElMessage.warning('请填写吃法名称')
    return
  }
  if (name.length > 20) {
    ElMessage.warning('吃法名称最多 20 个字')
    return
  }
  if (form.addType !== 'none' && Number(form.addAmount) <= 0) {
    ElMessage.warning('整份加 / 按数量加必须填写大于 0 的加价金额')
    return
  }
  saving.value = true
  try {
    const payload = {
      groupId: form.groupId,
      eatWayName: name,
      outputStationId: form.outputStationId || undefined,
      addType: form.addType,
      addAmount: form.addType === 'none' ? 0 : Number(form.addAmount),
      storeId: props.storeId || undefined
    }
    if (props.eatWay) {
      await http.put(`/eat-ways/${props.eatWay.id}`, payload)
      ElMessage.success('保存成功')
    } else {
      await http.post('/eat-ways', payload)
      ElMessage.success('保存成功')
    }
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
.hint { font-size: 12px; line-height: 1.6; margin-top: 2px; }
</style>
