<template>
  <el-dialog :model-value="modelValue" title="做法导入" width="520px" :close-on-click-modal="false"
             @update:model-value="close" @open="reset">
    <div class="import-body">
      <input ref="inputRef" type="file" accept=".xls,.xlsx" style="display: none" @change="onFileChange" />
      <el-button :icon="Document" @click="downloadTemplate" :loading="templateLoading">下载导入模板</el-button>
      <div class="pick-line">
        <el-button type="primary" plain :icon="FolderOpened" @click="inputRef?.click()">选择文件</el-button>
        <span class="muted file-label">{{ fileLabel || '支持 .xls/.xlsx，文件不超过 5MB' }}</span>
      </div>
      <div class="muted tip">分组不存在时自动创建分组；逐行校验，失败行会列出行号与原因。</div>
    </div>
    <template #footer>
      <el-button @click="close(false)">取消</el-button>
      <el-button type="primary" :disabled="!file" :loading="importing" @click="doImport">导入</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, FolderOpened } from '@element-plus/icons-vue'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const inputRef = ref<HTMLInputElement | null>(null)
const file = ref<File | null>(null)
const fileLabel = ref('')
const importing = ref(false)
const templateLoading = ref(false)

function reset() {
  file.value = null
  fileLabel.value = ''
  if (inputRef.value) inputRef.value.value = ''
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const picked = input.files?.[0]
  if (!picked) return
  if (!picked.name.toLowerCase().endsWith('.xls') && !picked.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.warning('请上传 .xls 或 .xlsx 文件')
    input.value = ''
    return
  }
  if (picked.size > 5 * 1024 * 1024) {
    ElMessage.warning('文件不能超过 5MB')
    input.value = ''
    return
  }
  file.value = picked
  fileLabel.value = picked.name
}

async function downloadTemplate() {
  templateLoading.value = true
  try {
    const blob: any = await http.get('/practices/import-template', { responseType: 'blob' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = '做法导入模板.xlsx'
    a.click()
    URL.revokeObjectURL(url)
  } catch {
    /* 已提示 */
  } finally {
    templateLoading.value = false
  }
}

async function doImport() {
  if (!file.value) return
  importing.value = true
  try {
    const fd = new FormData()
    fd.append('file', file.value)
    const query = props.storeId ? `?storeId=${props.storeId}` : ''
    const data: any = await http.post(`/practices/import${query}`, fd)
    if (data.failCount > 0) {
      const lines = (data.failures || []).map((f: any) => `第 ${f.row} 行「${f.practiceName || ''}」：${f.reason}`)
      await ElMessageBox.alert(`成功 ${data.successCount} 条，失败 ${data.failCount} 条\n${lines.join('\n')}`, '导入结果')
    } else {
      ElMessage.success(`导入成功 ${data.successCount} 条`)
    }
    emit('saved')
    close(false)
  } catch {
    /* 已提示 */
  } finally {
    importing.value = false
  }
}

function close(v = false) {
  emit('update:modelValue', v)
}
</script>

<style scoped>
.import-body { display: flex; flex-direction: column; gap: 14px; }
.pick-line { display: flex; align-items: center; gap: 10px; }
.file-label { font-size: 12px; }
.tip { font-size: 12px; line-height: 1.7; }
</style>
