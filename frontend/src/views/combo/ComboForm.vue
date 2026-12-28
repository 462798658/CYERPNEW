<template>
  <div class="page combo-form">
    <div class="form-head">
      <el-button link :icon="ArrowLeft" @click="emit('back')">返回</el-button>
      <h2>{{ comboId ? '编辑套餐' : '新增套餐' }}</h2>
      <el-tag v-if="comboId && form.storeId === 0" size="small" type="warning" effect="plain">总部下发 · 全部门店通用</el-tag>
      <el-tag v-if="comboId && form.storeId > 0" size="small" type="info" effect="plain">门店自建</el-tag>
    </div>

    <div v-loading="loading" class="form-body">
      <div class="panel section">
        <div class="group-title">套餐信息</div>
        <el-form label-width="100px" label-position="right">
          <div class="form-grid">
            <el-form-item label="套餐名称" required>
              <el-input v-model="form.comboName" maxlength="30" show-word-limit placeholder="2-30 个字，同门店不可重复" />
            </el-form-item>
            <el-form-item label="菜品分类" required>
              <el-tree-select v-model="form.categoryId" :data="categoryOptions" check-strictly filterable
                              :render-after-expand="false" :props="{ label: 'label', children: 'children' }"
                              placeholder="请选择分类" style="width: 100%" />
            </el-form-item>
            <el-form-item label="套餐类型" required>
              <el-select v-model="form.comboType" style="width: 100%" :disabled="!!comboId">
                <el-option label="手动套餐" :value="2" />
                <el-option label="固定套餐" :value="1" />
              </el-select>
            </el-form-item>
            <el-form-item label="价格" required>
              <el-input-number v-model="form.price" :min="0" :precision="2" :controls="false" style="width: 100%"
                               :disabled="form.comboType === 1"
                               :placeholder="form.comboType === 1 ? '按组成菜品自动汇总' : '请输入套餐价格'" />
            </el-form-item>
            <el-form-item label="会员价1">
              <el-input-number v-model="form.memberPrice1" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
            <el-form-item label="会员价2">
              <el-input-number v-model="form.memberPrice2" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
            <el-form-item label="会员价3">
              <el-input-number v-model="form.memberPrice3" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
            <el-form-item label="所属渠道" required>
              <el-select v-model="form.channel" style="width: 100%">
                <el-option v-for="c in options.channels" :key="c.value" :label="c.label" :value="c.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="单位" required>
              <el-select v-model="form.unit" filterable allow-create default-first-option style="width: 100%"
                         placeholder="请选择或输入单位">
                <el-option v-for="u in options.units" :key="u.value" :label="u.label" :value="u.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="点菜宝编码">
              <el-input v-model="form.posCode" maxlength="32" placeholder="用于点菜宝快速录入，需唯一" />
            </el-form-item>
            <el-form-item label="拼音码">
              <el-input v-model="form.pinyinCode" maxlength="64" placeholder="留空按名称自动生成" />
            </el-form-item>
            <el-form-item label="提成方式">
              <div style="display: flex; gap: 8px; width: 100%">
                <el-select v-model="form.commissionType" style="width: 150px">
                  <el-option v-for="c in options.commissionTypes" :key="c.value" :label="c.label"
                             :value="Number(c.value)" />
                </el-select>
                <el-input-number v-if="form.commissionType !== 0" v-model="form.commissionValue" :min="0"
                                 :precision="2" :controls="false" style="flex: 1"
                                 :placeholder="form.commissionType === 2 ? '比例 %' : '固定金额'" />
              </div>
            </el-form-item>
            <el-form-item label="成本价">
              <el-input-number v-model="form.costPrice" :min="0" :precision="2" :controls="false" style="width: 100%" />
            </el-form-item>
            <el-form-item label="每单限点">
              <el-input-number v-model="form.orderLimit" :min="0" :precision="0" :controls="false" style="width: 100%"
                               placeholder="0 表示不限" />
            </el-form-item>
            <el-form-item label="售卖状态">
              <el-radio-group v-model="form.status">
                <el-radio-button :value="1">启用</el-radio-button>
                <el-radio-button :value="2">停用</el-radio-button>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="售卖星期" required class="span-2">
              <el-checkbox-group v-model="form.weekdays">
                <el-checkbox v-for="w in WEEKDAYS" :key="w.value" :value="w.value">{{ w.label }}</el-checkbox>
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="售卖时段" required class="span-2">
              <div class="slot-list">
                <div v-for="(slot, idx) in form.timeSlots" :key="idx" class="slot-row">
                  <el-time-picker v-model="slot.start" format="HH:mm" value-format="HH:mm" placeholder="开始"
                                  style="width: 120px" :clearable="false" />
                  <span class="muted">—</span>
                  <el-time-picker v-model="slot.end" format="HH:mm" value-format="HH:mm" placeholder="结束"
                                  style="width: 120px" :clearable="false" />
                  <el-button link type="danger" :disabled="form.timeSlots.length <= 1"
                             @click="form.timeSlots.splice(idx, 1)">删除</el-button>
                </div>
                <el-button link type="primary" :icon="Plus" @click="form.timeSlots.push({ start: '00:00', end: '23:59' })">
                  添加时段
                </el-button>
                <span class="muted" style="font-size: 12px">时段不可跨天、不可重叠</span>
              </div>
            </el-form-item>
            <el-form-item label="显示端" required class="span-2">
              <el-checkbox-group v-model="form.displayChannels">
                <el-checkbox v-for="c in options.displayChannels" :key="c.value" :value="c.value">{{ c.label }}</el-checkbox>
              </el-checkbox-group>
            </el-form-item>
            <el-form-item label="售卖图片">
              <div class="upload-box">
                <el-image v-if="form.imageUrl" :src="form.imageUrl" fit="cover" class="upload-thumb"
                          :preview-src-list="[form.imageUrl]" preview-teleported />
                <div v-else class="upload-empty">800×800</div>
                <div class="upload-actions">
                  <el-button size="small" :disabled="!canImage" @click="pickFile('imageUrl')">上传图片</el-button>
                  <el-button v-if="form.imageUrl" link type="danger" @click="form.imageUrl = ''">移除</el-button>
                </div>
              </div>
            </el-form-item>
            <el-form-item label="平板大图">
              <div class="upload-box">
                <el-image v-if="form.bannerUrl" :src="form.bannerUrl" fit="cover" class="upload-thumb wide"
                          :preview-src-list="[form.bannerUrl]" preview-teleported />
                <div v-else class="upload-empty wide">1920×1200</div>
                <div class="upload-actions">
                  <el-button size="small" :disabled="!canImage" @click="pickFile('bannerUrl')">上传大图</el-button>
                  <el-button v-if="form.bannerUrl" link type="danger" @click="form.bannerUrl = ''">移除</el-button>
                </div>
              </div>
            </el-form-item>
          </div>
        </el-form>
        <input ref="fileInput" type="file" accept="image/jpeg,image/png,image/webp" style="display: none"
               @change="onFileChange" />
      </div>

      <div class="panel section">
        <div class="group-title">套餐属性</div>
        <div class="attr-grid">
          <div class="attr-item">
            <span>可折扣</span>
            <el-switch v-model="form.discountable" />
          </div>
          <div class="attr-item">
            <span>计低消</span>
            <el-switch v-model="form.minConsume" />
          </div>
          <div class="attr-item">
            <span>积分</span>
            <el-switch v-model="form.point" />
          </div>
          <div class="attr-item">
            <span>可赠送</span>
            <el-switch v-model="form.giftable" />
          </div>
          <div class="attr-item">
            <span>推荐菜</span>
            <el-switch v-model="form.recommend" />
          </div>
          <div class="attr-item">
            <span>赠金结账</span>
            <el-switch v-model="form.giftBalance" />
          </div>
        </div>
      </div>

      <div class="panel section">
        <div class="group-title">套餐组成</div>
        <div v-for="(group, gi) in groups" :key="gi" class="group-card">
          <div class="group-head">
            <el-input v-model="group.groupName" maxlength="30" placeholder="分组名称" style="width: 160px" />
            <span class="group-label">必选</span>
            <el-input-number v-model="group.selectCount" :min="0" :precision="0" :controls="false" style="width: 70px"
                             :disabled="form.comboType === 1" />
            <span class="group-label">份</span>
            <span class="group-label">相同菜品可重复选择</span>
            <el-switch v-model="group.repeatAllowed" />
            <span class="group-label">选菜方式</span>
            <el-select v-model="group.selectMode" style="width: 110px" disabled>
              <el-option label="按数量" value="qty" />
            </el-select>
            <div class="spacer" />
            <el-button link type="primary" :icon="Plus" @click="openPicker(gi)">选择菜品</el-button>
            <el-button link type="danger" :disabled="groups.length <= 1" @click="removeGroup(gi)">删除分组</el-button>
          </div>
          <el-table :data="group.items" size="small" class="group-table">
            <el-table-column type="index" label="序号" width="56" />
            <el-table-column label="操作" width="130">
              <template #default="{ row, $index }">
                <el-button link type="primary" @click="changeQty(row, 1)">+</el-button>
                <el-button link type="primary" @click="changeQty(row, -1)">-</el-button>
                <el-button link type="danger" @click="group.items.splice($index, 1)">删除</el-button>
              </template>
            </el-table-column>
            <el-table-column prop="dishCode" label="菜品编码" width="100" />
            <el-table-column prop="dishName" label="菜品名称" min-width="140">
              <template #default="{ row }">
                <span>{{ row.dishName }}</span>
                <el-tag v-if="row.invalid" size="small" type="danger" effect="plain" style="margin-left: 6px">已失效</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="规格" width="130">
              <template #default="{ row }">
                <el-select v-model="row.specId" style="width: 100%" size="small" placeholder="默认规格"
                           @change="onSpecChange(row)">
                  <el-option label="默认规格" :value="0" />
                  <el-option v-for="s in row.specs || []" :key="s.id" :label="s.specName" :value="Number(s.id)" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.quantity" :min="1" :precision="0" :controls="false" size="small"
                                 style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column prop="unit" label="单位" width="66" />
            <el-table-column label="价格" width="90" align="right">
              <template #default="{ row }">¥{{ money(row.price) }}</template>
            </el-table-column>
            <el-table-column label="加价" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.addPrice" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" :disabled="form.comboType === 1" />
              </template>
            </el-table-column>
            <el-table-column label="减价" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.reducePrice" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" :disabled="form.comboType === 1" />
              </template>
            </el-table-column>
            <el-table-column label="是否必选" width="86" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.required" size="small" :disabled="form.comboType === 1" />
              </template>
            </el-table-column>
            <template #empty><el-empty description="请点击「选择菜品」添加" :image-size="60" /></template>
          </el-table>
        </div>
        <el-button class="add-group" :icon="Plus" @click="addGroup">添加一行分组</el-button>
        <div class="summary">
          <span>菜品 <b>{{ itemCount }}</b> 份 · 组成售价合计 <b>¥{{ money(fixedSum) }}</b> · 成本合计 <b>¥{{ money(costSum) }}</b></span>
          <span v-if="form.comboType === 1" class="muted">固定套餐价格与成本按组成自动汇总</span>
        </div>
      </div>
    </div>

    <div class="form-foot">
      <el-button @click="emit('back')">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </div>

    <ComboDishPicker v-model="pickerVisible" :categories="options.categories" @confirm="onDishesPicked" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Plus } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import ComboDishPicker from './ComboDishPicker.vue'

const props = defineProps<{ comboId: number | null }>()
const emit = defineEmits<{ (e: 'back'): void; (e: 'saved'): void }>()

const user = useUserStore()
const WEEKDAYS = [
  { value: 1, label: '周一' }, { value: 2, label: '周二' }, { value: 3, label: '周三' },
  { value: 4, label: '周四' }, { value: 5, label: '周五' }, { value: 6, label: '周六' },
  { value: 7, label: '周日' }
]

const loading = ref(false)
const saving = ref(false)
const pickerVisible = ref(false)
const pickerGroup = ref(0)
const fileInput = ref<any>(null)
const uploadField = ref<'imageUrl' | 'bannerUrl'>('imageUrl')

const options = reactive<any>({ categories: [], units: [], channels: [], displayChannels: [], commissionTypes: [] })
const form = reactive<any>({
  storeId: 0,
  comboName: '',
  categoryId: '',
  comboType: 2,
  price: 0,
  memberPrice1: 0,
  memberPrice2: 0,
  memberPrice3: 0,
  unit: '份',
  channel: 'offline',
  posCode: '',
  pinyinCode: '',
  commissionType: 0,
  commissionValue: 0,
  costPrice: 0,
  orderLimit: 0,
  weekdays: [1, 2, 3, 4, 5, 6, 7],
  timeSlots: [{ start: '00:00', end: '23:59' }],
  displayChannels: ['pos', 'scan', 'pad', 'staff'],
  imageUrl: '',
  bannerUrl: '',
  discountable: true,
  minConsume: true,
  point: true,
  giftable: true,
  recommend: false,
  giftBalance: true,
  status: 1
})
const groups = ref<any[]>([])

const canImage = computed(() => user.hasPerm('basic:combo:image'))

const categoryOptions = computed(() => {
  const build = (nodes: any[]): any[] => (nodes || []).map((n) => ({
    value: String(n.id),
    label: n.categoryName,
    children: n.children?.length ? build(n.children) : undefined
  }))
  return build(options.categories)
})

const fixedSum = computed(() => groups.value.reduce((sum, g) => sum + (g.items || [])
  .reduce((s: number, i: any) => s + Number(i.price || 0) * Number(i.quantity || 0), 0), 0))
const costSum = computed(() => groups.value.reduce((sum, g) => sum + (g.items || [])
  .reduce((s: number, i: any) => s + Number(i.costPrice || 0) * Number(i.quantity || 0), 0), 0))
const itemCount = computed(() => groups.value.reduce((sum, g) => sum + (g.items || [])
  .reduce((s: number, i: any) => s + Number(i.quantity || 0), 0), 0))

function money(v: any) {
  return Number(v || 0).toFixed(2)
}

function emptyGroup(index: number) {
  return { groupName: `分组${index}`, selectCount: 1, repeatAllowed: false, selectMode: 'qty', items: [] }
}

function addGroup() {
  groups.value.push(emptyGroup(groups.value.length + 1))
}

async function removeGroup(index: number) {
  if (groups.value.length <= 1) {
    ElMessage.warning('至少保留一个分组')
    return
  }
  try {
    await ElMessageBox.confirm('删除该分组及其全部菜品？', '提示', { type: 'warning' })
    groups.value.splice(index, 1)
  } catch {
    /* 取消 */
  }
}

function openPicker(index: number) {
  pickerGroup.value = index
  pickerVisible.value = true
}

function onDishesPicked(dishes: any[]) {
  const group = groups.value[pickerGroup.value]
  if (!group) return
  for (const d of dishes) {
    group.items.push({
      dishId: Number(d.id),
      dishCode: d.dishCode,
      dishName: d.dishName,
      specs: d.specs || [],
      specId: 0,
      specName: '',
      quantity: 1,
      unit: d.unitName || '',
      price: Number(d.price || 0),
      originalPrice: Number(d.price || 0),
      costPrice: Number(d.costPrice || 0),
      addPrice: 0,
      reducePrice: 0,
      required: false,
      invalid: false
    })
  }
}

function onSpecChange(row: any) {
  const spec = (row.specs || []).find((s: any) => Number(s.id) === Number(row.specId))
  if (spec) {
    row.price = Number(spec.price || 0)
    row.specName = spec.specName
  } else {
    row.price = Number(row.originalPrice ?? row.price ?? 0)
    row.specName = ''
  }
}

function changeQty(row: any, delta: number) {
  const next = Number(row.quantity || 0) + delta
  row.quantity = next < 1 ? 1 : next
}

function pickFile(field: 'imageUrl' | 'bannerUrl') {
  uploadField.value = field
  fileInput.value?.click()
}

async function onFileChange(event: any) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.error('单张图片不能超过 2MB')
    return
  }
  const data = new FormData()
  data.append('file', file)
  try {
    const res: any = await http.post('/combos/image', data, { headers: { 'Content-Type': 'multipart/form-data' } })
    form[uploadField.value] = res.url
    ElMessage.success('图片已上传')
  } catch {
    /* 已提示 */
  }
}

async function loadOptions() {
  const data: any = await http.get('/combos/options')
  Object.assign(options, data)
  if (!form.unit && options.units?.length) form.unit = options.units[0].value
}

async function loadDetail() {
  if (!props.comboId) {
    groups.value = [emptyGroup(1)]
    return
  }
  loading.value = true
  try {
    const data: any = await http.get(`/combos/${props.comboId}`)
    Object.assign(form, {
      storeId: Number(data.storeId || 0),
      comboName: data.comboName,
      categoryId: String(data.categoryId || ''),
      comboType: Number(data.comboType || 2),
      price: Number(data.price || 0),
      memberPrice1: Number(data.memberPrice1 || 0),
      memberPrice2: Number(data.memberPrice2 || 0),
      memberPrice3: Number(data.memberPrice3 || 0),
      unit: data.unit || '份',
      channel: data.channel || 'offline',
      posCode: data.posCode || '',
      pinyinCode: data.pinyinCode || '',
      commissionType: Number(data.commissionType || 0),
      commissionValue: Number(data.commissionValue || 0),
      costPrice: Number(data.costPrice || 0),
      orderLimit: Number(data.orderLimit || 0),
      weekdays: data.weekdays?.length ? data.weekdays : [1, 2, 3, 4, 5, 6, 7],
      timeSlots: data.timeSlots?.length ? data.timeSlots : [{ start: '00:00', end: '23:59' }],
      displayChannels: data.displayChannels?.length ? data.displayChannels : ['pos'],
      imageUrl: data.imageUrl || '',
      bannerUrl: data.bannerUrl || '',
      discountable: !!data.discountable,
      minConsume: !!data.minConsume,
      point: !!data.point,
      giftable: !!data.giftable,
      recommend: !!data.recommend,
      giftBalance: !!data.giftBalance,
      status: Number(data.status || 1)
    })
    groups.value = (data.groups || []).map((g: any) => ({
      groupName: g.groupName,
      selectCount: Number(g.selectCount || 1),
      repeatAllowed: !!g.repeatAllowed,
      selectMode: g.selectMode || 'qty',
      items: (g.items || []).map((i: any) => ({
        dishId: Number(i.dishId),
        dishCode: i.dishCode,
        dishName: i.dishName,
        specs: [],
        specId: Number(i.specId || 0),
        specName: i.specName || '',
        quantity: Number(i.quantity || 1),
        unit: i.unit || '',
        price: Number(i.price || 0),
        originalPrice: Number(i.price || 0),
        costPrice: 0,
        addPrice: Number(i.addPrice || 0),
        reducePrice: Math.abs(Number(i.reducePrice || 0)),
        required: !!i.required,
        invalid: !!i.invalid
      }))
    }))
    if (!groups.value.length) groups.value = [emptyGroup(1)]
  } finally {
    loading.value = false
  }
}

watch([fixedSum, costSum, () => form.comboType], () => {
  if (form.comboType === 1) {
    form.price = Number(fixedSum.value.toFixed(2))
    if (costSum.value > 0) form.costPrice = Number(costSum.value.toFixed(2))
  }
})

async function save() {
  if (!form.comboName || form.comboName.trim().length < 2) {
    ElMessage.warning('请输入 2-30 字的套餐名称')
    return
  }
  if (!form.categoryId) {
    ElMessage.warning('请选择菜品分类')
    return
  }
  if (!form.unit) {
    ElMessage.warning('请选择套餐单位')
    return
  }
  if (!form.weekdays.length) {
    ElMessage.warning('请至少选择一个售卖星期')
    return
  }
  if (!form.timeSlots.length) {
    ElMessage.warning('请至少设置一个售卖时段')
    return
  }
  for (const slot of form.timeSlots) {
    if (!slot.start || !slot.end) {
      ElMessage.warning('请完善售卖时段')
      return
    }
    if (slot.start >= slot.end) {
      ElMessage.warning('售卖时段的结束时间必须晚于开始时间')
      return
    }
  }
  if (!form.displayChannels.length) {
    ElMessage.warning('显示端至少勾选一个')
    return
  }
  if (!groups.value.length || groups.value.some((g) => !g.items?.length)) {
    ElMessage.warning('每个分组至少需要一个菜品')
    return
  }
  const payload = {
    ...form,
    categoryId: Number(form.categoryId),
    groups: groups.value.map((g) => ({
      groupName: g.groupName,
      selectCount: Number(g.selectCount || 1),
      repeatAllowed: !!g.repeatAllowed,
      selectMode: g.selectMode,
      items: (g.items || []).map((i: any) => ({
        dishId: i.dishId,
        specId: i.specId,
        quantity: i.quantity,
        addPrice: form.comboType === 1 ? 0 : i.addPrice,
        reducePrice: form.comboType === 1 ? 0 : -Math.abs(Number(i.reducePrice || 0)),
        required: form.comboType === 1 ? true : i.required
      }))
    }))
  }
  saving.value = true
  try {
    if (props.comboId) {
      await http.put(`/combos/${props.comboId}`, payload)
    } else {
      await http.post('/combos', payload)
    }
    ElMessage.success('保存成功')
    emit('saved')
  } catch {
    /* 已提示 */
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await loadOptions()
  await loadDetail()
})
</script>

<style scoped>
.combo-form { padding-bottom: 0; position: relative; }
.form-head { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.form-head h2 { margin: 0; font-size: 20px; font-weight: 650; }
.form-body { padding-bottom: 74px; }
.section { padding: 14px 18px 18px; margin-bottom: 14px; }
.group-title { font-size: 14px; font-weight: 600; margin: 0 0 14px; padding-left: 9px; position: relative; }
.group-title::before {
  content: ''; position: absolute; left: 0; top: 2px; width: 3px; height: 14px; border-radius: 2px;
  background: var(--brand);
}
.form-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0 18px; }
.form-grid :deep(.span-2) { grid-column: span 2; }
.slot-list { display: flex; flex-direction: column; gap: 8px; width: 100%; }
.slot-row { display: flex; align-items: center; gap: 8px; }
.attr-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 12px; }
.attr-item { display: flex; align-items: center; gap: 10px; font-size: 13px; }
.group-card { border: 1px solid var(--line); border-radius: 8px; padding: 10px 12px 4px; margin-bottom: 12px; }
.group-head { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-bottom: 8px; }
.group-label { font-size: 13px; color: var(--muted); }
.group-table { width: 100%; }
.add-group { margin-bottom: 10px; }
.summary { display: flex; gap: 16px; font-size: 13px; color: var(--muted); }
.summary b { color: var(--text); }
.upload-box { display: flex; align-items: center; gap: 10px; }
.upload-thumb { width: 72px; height: 72px; border-radius: 8px; border: 1px solid var(--line); }
.upload-thumb.wide { width: 120px; height: 68px; }
.upload-empty {
  display: grid; place-items: center; width: 72px; height: 72px; border-radius: 8px; background: #f4f6fa;
  color: var(--muted); font-size: 11px;
}
.upload-empty.wide { width: 120px; height: 68px; }
.upload-actions { display: flex; flex-direction: column; gap: 4px; align-items: flex-start; }
.form-foot {
  position: sticky; bottom: 0; display: flex; justify-content: flex-end; gap: 10px; padding: 12px 22px;
  background: #fff; border-top: 1px solid var(--line); margin: 0 -22px; z-index: 5;
}
</style>
