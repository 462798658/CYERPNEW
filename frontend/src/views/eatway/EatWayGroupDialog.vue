<template>
  <el-dialog :model-value="modelValue" :title="group ? '编辑吃法分组' : '新增吃法分组'" width="420px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <el-form label-width="100px">
      <el-form-item label="吃法分组名称" required>
        <el-input v-model="form.groupName" maxlength="20" show-word-limit placeholder="如 粤菜 / 川菜 / 主食" />
      </el-form-item>
      <el-form-item label="排序号">
        <el-input-number v-model="form.sortNo" :min="0" :precision="0" :controls="false" style="width: 100%" />
        <div class="muted hint">数值越小越靠前，可重复。</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; group: any; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const form = reactive({ groupName: '', sortNo: 0 })
const saving = ref(false)

async function init() {
  if (props.group) {
    form.groupName = props.group.groupName || ''
    form.sortNo = Number(props.group.sortNo || 0)
    return
  }
  form.groupName = ''
  try {
    const data: any = await http.get('/eat-way-groups', { params: { storeId: props.storeId || undefined } })
    form.sortNo = (data || []).reduce((m: number, g: any) => Math.max(m, Number(g.sortNo || 0)), 0) + 1
  } catch {
    form.sortNo = 1
  }
}

async function submit() {
  const name = form.groupName.trim()
  if (!name) {
    ElMessage.warning('请填写吃法分组名称')
    return
  }
  saving.value = true
  try {
    const payload = { groupName: name, sortNo: Number(form.sortNo || 0), storeId: props.storeId || undefined }
    if (props.group) {
      await http.put(`/eat-way-groups/${props.group.id}`, payload)
      ElMessage.success('保存成功')
    } else {
      await http.post('/eat-way-groups', payload)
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
