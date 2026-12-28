<template>
  <el-dialog :model-value="modelValue" :title="group ? '编辑做法分组' : '新增做法分组'" width="520px"
             :close-on-click-modal="false" @update:model-value="close" @open="init">
    <el-form label-width="120px">
      <el-form-item label="做法分组名称" required>
        <el-input v-model="form.groupName" maxlength="20" show-word-limit placeholder="请输入做法分组名称" />
      </el-form-item>
      <el-form-item label="可修改做法数量">
        <el-checkbox v-model="form.allowModifyQty">允许点餐时调整该组做法的份数</el-checkbox>
      </el-form-item>
      <el-form-item label="效果预览">
        <div class="preview">
          <span class="preview-chip active">做法 1</span>
          <span class="preview-chip">做法 2</span>
          <span class="muted preview-tip">仅示意点餐端选中/未选中样式，不参与保存</span>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; group: any; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const form = reactive({ groupName: '', allowModifyQty: false })
const saving = ref(false)

function init() {
  form.groupName = props.group?.groupName || ''
  form.allowModifyQty = !!props.group?.allowModifyQty
}

async function save() {
  const name = form.groupName.trim()
  if (!name) {
    ElMessage.warning('请填写做法分组名称')
    return
  }
  saving.value = true
  try {
    if (props.group) {
      await http.put(`/practice-groups/${props.group.id}`, { groupName: name, allowModifyQty: form.allowModifyQty })
    } else {
      await http.post('/practice-groups', {
        groupName: name,
        allowModifyQty: form.allowModifyQty,
        storeId: props.storeId || undefined
      })
    }
    ElMessage.success('保存成功')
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
.preview { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.preview-chip {
  padding: 4px 12px; border-radius: 14px; border: 1px solid var(--line); font-size: 12px; color: var(--text);
  background: #f7f8fb;
}
.preview-chip.active { border-color: var(--brand); color: var(--brand); background: #fff1e8; font-weight: 600; }
.preview-tip { font-size: 12px; }
</style>
