<template>
  <el-drawer :model-value="modelValue" :title="unit ? '单位设置-编辑' : '单位设置-新增'" size="460px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <el-form label-width="90px">
      <el-form-item label="单位名称" required>
        <el-input v-model="form.unitName" maxlength="10" show-word-limit placeholder="如 份 / 瓶 / 打" />
      </el-form-item>
      <el-form-item label="排序号">
        <el-input-number v-model="form.sortNo" :min="0" :precision="0" :controls="false" style="width: 100%"
                         placeholder="数值越小越靠前" />
        <div class="muted hint">用于控制下拉与选择弹窗中的展示顺序，数值越小越靠前，可重复。</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-if="!unit" type="primary" :loading="saving" @click="submit(true)">保存继续</el-button>
      <el-button type="primary" :loading="saving" @click="submit(false)">保存</el-button>
      <el-button @click="close(false)">取消</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; unit: any; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const form = reactive({ unitName: '', sortNo: 0 })
const saving = ref(false)

async function init() {
  if (props.unit) {
    form.unitName = props.unit.unitName || ''
    form.sortNo = Number(props.unit.sortNo || 0)
    return
  }
  form.unitName = ''
  try {
    const data: any = await http.get('/units/next-sort', { params: { storeId: props.storeId || undefined } })
    form.sortNo = Number(data.sortNo || 1)
  } catch {
    form.sortNo = 1
  }
}

async function submit(continueNext: boolean) {
  const name = form.unitName.trim()
  if (!name) {
    ElMessage.warning('请填写单位名称')
    return
  }
  saving.value = true
  try {
    if (props.unit) {
      await http.put(`/units/${props.unit.id}`, { unitName: name, sortNo: Number(form.sortNo || 0) })
      ElMessage.success('保存成功')
      emit('saved')
      close(false)
      return
    }
    const data: any = await http.post('/units', {
      unitName: name,
      sortNo: Number(form.sortNo || 0),
      storeId: props.storeId || undefined
    })
    emit('saved')
    if (continueNext) {
      ElMessage.success('保存成功，可继续录入')
      form.unitName = ''
      form.sortNo = Number(data.sortNo || 0) + 1
    } else {
      ElMessage.success('保存成功')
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
.hint { font-size: 12px; line-height: 1.6; margin-top: 4px; }
</style>
