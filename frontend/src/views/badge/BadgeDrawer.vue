<template>
  <el-drawer :model-value="modelValue" :title="badge ? '菜品角标-编辑' : '菜品角标-新增'" size="480px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <el-form label-width="90px">
      <el-form-item label="角标名称" required>
        <el-input v-model="form.badgeName" maxlength="4" show-word-limit placeholder="如 招牌菜 / 新菜（最多 4 个字）" />
      </el-form-item>
      <el-form-item label="展示风格" required>
        <el-radio-group v-model="form.displayType">
          <el-radio :value="1">图片</el-radio>
          <el-radio :value="2">文本</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item v-if="form.displayType === 1" label="角标图片" required>
        <div class="upload-block">
          <div class="preview">
            <img v-if="form.imageUrl" :src="form.imageUrl" alt="" class="preview-img" />
            <div v-else class="preview-empty">暂无图片</div>
          </div>
          <div class="upload-actions">
            <el-button size="small" :loading="uploading" @click="pickFile">上传图片</el-button>
            <el-button v-if="form.imageUrl" size="small" link type="danger" @click="form.imageUrl = ''">移除</el-button>
            <div v-if="imageError" class="err">{{ imageError }}</div>
            <div v-else class="muted hint">建议 148×40 像素，支持 JPG/PNG/JPEG，单张不超过 2MB</div>
          </div>
          <input ref="fileInput" type="file" accept=".jpg,.jpeg,.png" hidden @change="onFileChange" />
        </div>
      </el-form-item>
      <el-form-item v-else label="角标预览">
        <span class="badge-pill">{{ form.badgeName || '角标' }}</span>
        <span class="muted hint" style="margin-left: 8px">文本风格使用系统统一角标样式</span>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button v-if="!badge" type="primary" :loading="saving" @click="submit(true)">保存继续</el-button>
      <el-button type="primary" :loading="saving" @click="submit(false)">保存</el-button>
      <el-button @click="close(false)">取消</el-button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const props = defineProps<{ modelValue: boolean; badge: any; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const form = reactive({ badgeName: '', displayType: 1, imageUrl: '' })
const saving = ref(false)
const uploading = ref(false)
const imageError = ref('')
const fileInput = ref<HTMLInputElement>()

function init() {
  imageError.value = ''
  if (props.badge) {
    form.badgeName = props.badge.badgeName || ''
    form.displayType = Number(props.badge.displayType || 1)
    form.imageUrl = props.badge.imageUrl || ''
    return
  }
  form.badgeName = ''
  form.displayType = 1
  form.imageUrl = ''
}

function pickFile() {
  fileInput.value?.click()
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  const ext = (file.name.split('.').pop() || '').toLowerCase()
  if (!['jpg', 'jpeg', 'png'].includes(ext)) {
    ElMessage.warning('仅支持 jpg/png/jpeg 图片')
    return
  }
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.warning('单张图片不能超过 2MB')
    return
  }
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    const data: any = await http.post('/dish-badges/image', fd)
    form.imageUrl = data.url
    imageError.value = ''
    ElMessage.success('图片已上传')
  } catch {
    /* 已提示 */
  } finally {
    uploading.value = false
  }
}

async function submit(continueNext: boolean) {
  const name = form.badgeName.trim()
  if (!name) {
    ElMessage.warning('请填写角标名称')
    return
  }
  if (name.length > 4) {
    ElMessage.warning('角标名称最多 4 个字')
    return
  }
  if (form.displayType === 1 && !form.imageUrl) {
    imageError.value = '请上传角标图片，或切换为文本风格'
    ElMessage.warning('图片风格必须上传角标图片')
    return
  }
  imageError.value = ''
  saving.value = true
  try {
    const payload = {
      badgeName: name,
      displayType: form.displayType,
      imageUrl: form.displayType === 1 ? form.imageUrl : '',
      storeId: props.storeId || undefined
    }
    if (props.badge) {
      await http.put(`/dish-badges/${props.badge.id}`, payload)
      ElMessage.success('保存成功')
      emit('saved')
      close(false)
      return
    }
    await http.post('/dish-badges', payload)
    emit('saved')
    if (continueNext) {
      ElMessage.success('保存成功，可继续录入')
      form.badgeName = ''
      form.imageUrl = ''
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

watch(() => form.displayType, () => {
  imageError.value = ''
})

function close(v = false) {
  emit('update:modelValue', v)
}
</script>

<style scoped>
.upload-block { display: flex; flex-direction: column; gap: 8px; width: 100%; }
.preview {
  width: 148px;
  height: 40px;
  border: 1px dashed var(--el-border-color);
  border-radius: 4px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--el-fill-color-lighter);
}
.preview-img { width: 148px; height: 40px; object-fit: cover; border-radius: 4px; }
.preview-empty { font-size: 12px; color: var(--el-text-color-secondary); }
.upload-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.hint { font-size: 12px; line-height: 1.5; }
.err { font-size: 12px; color: var(--el-color-danger); line-height: 1.5; }
.badge-pill {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 4px;
  background: linear-gradient(90deg, #ff7a45, #fa541c);
  color: #fff;
  font-size: 12px;
  line-height: 20px;
}
</style>
