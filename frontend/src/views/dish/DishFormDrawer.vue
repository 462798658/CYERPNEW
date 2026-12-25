<template>
  <el-drawer :model-value="modelValue" :title="dishId ? '菜品资料-修改' : '菜品资料-新增'" size="960px"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="onOpen">
    <div v-loading="loading" class="drawer-body">
      <el-alert v-if="readOnly" type="info" show-icon :closable="false" style="margin-bottom: 12px"
                title="总部已锁定该菜品，门店仅可查看" />
      <el-alert v-else-if="storeLimited" type="warning" show-icon :closable="false" style="margin-bottom: 12px"
                title="总部下发的菜品，门店仅可修改售价、会员价与售卖状态"
                description="菜名、分类、单位、做法与规格等信息由总部统一维护" />

      <el-tabs v-model="activeTab" class="dish-tabs">
        <el-tab-pane label="基本信息" name="basic">
          <div class="group-title">菜品信息</div>
          <el-form label-width="100px" label-position="right" :disabled="readOnly">
            <div class="form-grid">
              <el-form-item label="菜品编码" required>
                <el-input v-model="form.dishCode" maxlength="32" placeholder="字母数字，可点击生成" :disabled="storeLimited">
                  <template #append>
                    <el-button :disabled="storeLimited" @click="genCode">生成</el-button>
                  </template>
                </el-input>
              </el-form-item>
              <el-form-item label="拼音码">
                <el-input v-model="form.pinyinCode" maxlength="20" placeholder="留空自动按名称生成"
                          :disabled="storeLimited" @blur="autoPinyin" />
              </el-form-item>
              <el-form-item label="菜品名称" required>
                <el-input v-model="form.dishName" maxlength="30" show-word-limit placeholder="请输入菜品名称"
                          :disabled="storeLimited" @blur="autoPinyin" />
              </el-form-item>
              <el-form-item label="菜品类型" required>
                <el-select v-model="form.dishType" style="width: 100%" :disabled="storeLimited || !!dishId">
                  <el-option label="普通菜品" :value="1" />
                  <el-option label="套餐" :value="2" />
                  <el-option label="押金/虚拟商品" :value="3" />
                  <el-option label="称重菜" :value="4" />
                </el-select>
              </el-form-item>
              <el-form-item label="菜品分类" required>
                <el-tree-select v-model="form.categoryId" :data="categoryOptions" check-strictly filterable
                                :render-after-expand="false" placeholder="请选择分类" style="width: 100%"
                                :disabled="storeLimited" />
              </el-form-item>
              <el-form-item label="菜品单位" required>
                <div style="display: flex; gap: 8px; width: 100%">
                  <el-input v-model="form.unitName" maxlength="10" placeholder="如 份 / 斤" :disabled="storeLimited"
                            style="flex: 1" />
                  <el-select v-model="form.unitId" placeholder="常用单位" style="width: 120px" :disabled="storeLimited"
                             @change="onUnitPick">
                    <el-option v-for="u in units" :key="u.id" :label="u.label" :value="String(u.id)" />
                  </el-select>
                </div>
              </el-form-item>
              <el-form-item label="菜品售价" :required="!form.marketPrice">
                <el-input-number v-model="form.salePrice" :min="0" :precision="2" :controls="false"
                                 style="width: 100%" :placeholder="form.marketPrice ? '时价菜可留空' : '请输入售价'" />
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
              <el-form-item label="成本">
                <el-input-number v-model="form.costPrice" :min="0" :precision="4" :controls="false" style="width: 100%" />
              </el-form-item>
              <el-form-item label="菜品条码">
                <el-input v-model="form.barcode" maxlength="32" placeholder="扫码枪录入" :disabled="storeLimited" />
              </el-form-item>
              <el-form-item label="起售份数" required>
                <el-input-number v-model="form.minQty" :min="0" :step="0.5" :precision="2" :controls="false"
                                 style="width: 100%" />
              </el-form-item>
              <el-form-item label="增量售卖数" required>
                <el-input-number v-model="form.stepQty" :min="0.5" :step="0.5" :precision="2" :controls="false"
                                 style="width: 100%" />
              </el-form-item>
              <el-form-item label="提成方式">
                <el-select v-model="form.commissionType" style="width: 100%" :disabled="storeLimited">
                  <el-option label="无" :value="0" />
                  <el-option label="按金额提成" :value="1" />
                  <el-option label="按比例提成" :value="2" />
                </el-select>
              </el-form-item>
              <el-form-item label="提成值">
                <el-input-number v-model="form.commissionValue" :min="0" :precision="2" :controls="false"
                                 style="width: 100%" :disabled="storeLimited || form.commissionType === 0" />
              </el-form-item>
              <el-form-item label="每单限点">
                <el-input-number v-model="form.orderLimitQty" :min="0" :precision="0" :controls="false"
                                 style="width: 100%" :disabled="storeLimited" />
              </el-form-item>
              <el-form-item label="出品方案">
                <el-select v-model="form.planId" style="width: 100%" :disabled="storeLimited">
                  <el-option label="无" :value="0" />
                  <el-option label="标准出品" :value="1" />
                  <el-option label="单独出品" :value="2" />
                </el-select>
              </el-form-item>
              <el-form-item label="收打包费">
                <el-select v-model="form.packFeeType" style="width: 100%" :disabled="storeLimited">
                  <el-option label="统一收取" :value="1" />
                  <el-option label="不收取" :value="0" />
                  <el-option label="按份收取" :value="2" />
                </el-select>
              </el-form-item>
              <el-form-item label="财务分类">
                <el-input v-model="form.financeCategory" maxlength="32" placeholder="选填" :disabled="storeLimited" />
              </el-form-item>
              <el-form-item label="菜品描述">
                <el-input v-model="form.description" maxlength="20" show-word-limit placeholder="扫码点餐小程序展示"
                          :disabled="storeLimited" />
              </el-form-item>
              <el-form-item label="售卖日期">
                <div style="width: 100%">
                  <el-radio-group v-model="form.saleDateType" :disabled="storeLimited">
                    <el-radio-button :value="0">不限</el-radio-button>
                    <el-radio-button :value="1">指定时间</el-radio-button>
                  </el-radio-group>
                  <div v-if="form.saleDateType === 1" style="display: flex; gap: 8px; margin-top: 8px">
                    <el-date-picker v-model="form.saleStart" type="datetime" placeholder="开始时间"
                                    value-format="YYYY-MM-DD HH:mm:ss" style="flex: 1" />
                    <el-date-picker v-model="form.saleEnd" type="datetime" placeholder="结束时间"
                                    value-format="YYYY-MM-DD HH:mm:ss" style="flex: 1" />
                  </div>
                </div>
              </el-form-item>
            </div>

            <div class="group-title">菜品图片</div>
            <div class="image-row">
              <div class="image-card">
                <div class="image-label">菜品图片 <span class="muted">1:1，≤2MB</span></div>
                <div class="image-box" :class="{ disabled: storeLimited }">
                  <el-image v-if="form.imageUrl" :src="form.imageUrl" fit="cover" :preview-src-list="[form.imageUrl]"
                            preview-teleported style="width: 100%; height: 100%" />
                  <div v-else class="image-empty">点击上传</div>
                  <input ref="dishInput" type="file" accept="image/jpeg,image/png,image/webp" class="image-input"
                         @change="(e) => onImageChange(e, 'dish')" />
                  <div v-if="form.imageUrl && !storeLimited" class="image-actions">
                    <el-button size="small" @click.stop="dishInput?.click()">替换</el-button>
                    <el-button size="small" type="danger" @click.stop="form.imageUrl = ''">删除</el-button>
                  </div>
                </div>
              </div>
              <div class="image-card">
                <div class="image-label">平板大图 <span class="muted">16:9，≤2MB</span></div>
                <div class="image-box banner" :class="{ disabled: storeLimited }">
                  <el-image v-if="form.bannerImageUrl" :src="form.bannerImageUrl" fit="cover"
                            :preview-src-list="[form.bannerImageUrl]" preview-teleported
                            style="width: 100%; height: 100%" />
                  <div v-else class="image-empty">点击上传</div>
                  <input ref="bannerInput" type="file" accept="image/jpeg,image/png,image/webp" class="image-input"
                         @change="(e) => onImageChange(e, 'banner')" />
                  <div v-if="form.bannerImageUrl && !storeLimited" class="image-actions">
                    <el-button size="small" @click.stop="bannerInput?.click()">替换</el-button>
                    <el-button size="small" type="danger" @click.stop="form.bannerImageUrl = ''">删除</el-button>
                  </div>
                </div>
              </div>
            </div>

            <div class="group-title">显示端</div>
            <div class="channel-grid">
              <div v-for="c in channels" :key="c.key" class="channel-item">
                <span>{{ c.label }}</span>
                <el-radio-group v-model="form[c.key]" :disabled="storeLimited" size="small">
                  <el-radio-button :value="true">是</el-radio-button>
                  <el-radio-button :value="false">否</el-radio-button>
                </el-radio-group>
              </div>
            </div>

            <div class="group-title">菜品属性</div>
            <div class="attr-grid">
              <div v-for="a in attrDefs" :key="a.key" class="attr-item">
                <el-switch v-model="form[a.key]" size="small" :disabled="storeLimited" />
                <span>{{ a.label }}</span>
              </div>
              <div class="attr-item">
                <el-switch v-model="form.status" size="small" :active-value="1" :inactive-value="0" />
                <span>启用 / 停用</span>
              </div>
            </div>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="做法设置" name="practice" :disabled="storeLimited">
          <div class="tab-toolbar">
            <el-button type="primary" :icon="Plus" :disabled="storeLimited" @click="addGroup">新增做法组</el-button>
            <span class="muted" style="font-size: 12px">做法组挂在菜品本身，点单时按组从上到下展示</span>
          </div>
          <div v-if="!form.practiceGroups.length" class="empty-block">暂无做法组，点击「新增做法组」配置口味选项</div>
          <div v-for="(g, gi) in form.practiceGroups" :key="g.key" class="practice-group">
            <div class="practice-head">
              <span class="bar" />
              <el-input v-model="g.groupName" maxlength="20" style="width: 200px" placeholder="做法组名称" />
              <el-checkbox v-model="g.required">点餐时必选</el-checkbox>
              <el-checkbox v-model="g.maxLimit">点餐时最多可选</el-checkbox>
              <el-input-number v-if="g.maxLimit" v-model="g.maxSelect" :min="1" :precision="0" style="width: 100px" />
              <div class="spacer" />
              <el-button link type="primary" @click="openPicker(gi)">添加做法</el-button>
              <el-button link type="danger" @click="removeGroup(gi)">删除分组</el-button>
            </div>
            <el-table :data="g.items" size="small">
              <el-table-column type="index" label="序号" width="64" />
              <el-table-column prop="practiceName" label="做法名称" min-width="150" />
              <el-table-column label="加价类型" width="100">
                <template #default="{ row }">{{ row.addType === 1 ? '加价' : '不加' }}</template>
              </el-table-column>
              <el-table-column label="加价金额" width="140">
                <template #default="{ row }">
                  <el-input-number v-model="row.addAmount" :min="0" :precision="2" :controls="false" size="small"
                                   style="width: 100%" :disabled="row.addType === 0" />
                </template>
              </el-table-column>
              <el-table-column label="默认推荐" width="100" align="center">
                <template #default="{ row }">
                  <el-checkbox v-model="row.isDefault" @change="(v: boolean) => setDefault(g, row, v)" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="80">
                <template #default="{ $index }">
                  <el-button link type="danger" @click="g.items.splice($index, 1)">删除</el-button>
                </template>
              </el-table-column>
              <template #empty>
                <div class="muted" style="padding: 18px 0">暂无做法，点击添加做法选择</div>
              </template>
            </el-table>
          </div>
        </el-tab-pane>

        <el-tab-pane label="多规格设置" name="spec" :disabled="storeLimited">
          <div class="tab-toolbar">
            <el-button type="primary" :icon="Plus" :disabled="storeLimited" @click="addSpec">新增规格</el-button>
            <span class="muted" style="font-size: 12px">不配置规格时，点单直接取基本信息中的售价</span>
          </div>
          <el-table :data="form.specs" size="small">
            <el-table-column type="index" label="序号" width="64" />
            <el-table-column label="规格" min-width="170">
              <template #default="{ row }">
                <div style="display: flex; align-items: center; gap: 6px">
                  <el-select v-model="row.specName" filterable allow-create default-first-option placeholder="选择规格"
                             style="flex: 1">
                    <el-option v-for="s in specDict" :key="s.id" :label="s.specName" :value="s.specName">
                      <span>{{ s.specName }}</span>
                      <el-tag v-if="s.status === 0" type="warning" size="small" effect="light"
                              style="margin-left: 6px">已停用</el-tag>
                    </el-option>
                  </el-select>
                  <el-tag v-if="specStopped(row.specName)" type="warning" size="small" effect="light">已停用</el-tag>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="默认" width="100">
              <template #default="{ row }">
                <el-input-number v-model="row.defaultQty" :min="0" :max="1" :precision="0" :controls="false"
                                 size="small" style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="单价" width="120">
              <template #default="{ row }">
                <el-input-number v-model="row.price" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="会员价1" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.memberPrice1" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="会员价2" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.memberPrice2" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="会员价3" width="110">
              <template #default="{ row }">
                <el-input-number v-model="row.memberPrice3" :min="0" :precision="2" :controls="false" size="small"
                                 style="width: 100%" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ $index }">
                <el-button link type="danger" @click="removeSpec($index)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <div class="muted" style="padding: 18px 0">暂无规格，未配置时按基本信息售价售卖</div>
            </template>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <template #footer>
      <div style="display: flex; justify-content: flex-end; gap: 10px">
        <el-button @click="close(false)">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="readOnly" @click="save">保存</el-button>
      </div>
    </template>

    <PracticePickerDialog v-model="pickerVisible" :exclude-names="pickerExclude" @confirm="onPracticesPicked" />
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import http from '@/api/http'
import PracticePickerDialog from './PracticePickerDialog.vue'

const props = defineProps<{
  modelValue: boolean
  dishId: number | null
  defaultType: number
  categories: any[]
}>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const loading = ref(false)
const saving = ref(false)
const activeTab = ref('basic')
const readOnly = ref(false)
const storeLimited = ref(false)
const units = ref<any[]>([])
const specDict = ref<any[]>([])
const detail = ref<any>(null)
const dishInput = ref<HTMLInputElement | null>(null)
const bannerInput = ref<HTMLInputElement | null>(null)

const channels = [
  { key: 'channelPos', label: '收银 POS' },
  { key: 'channelScan', label: '扫码点餐' },
  { key: 'channelPad', label: '平板端' },
  { key: 'channelStaff', label: '员工端' }
]

const attrDefs = [
  { key: 'discountable', label: '可折扣', def: true },
  { key: 'kitchenPrint', label: '厨打标记', def: true },
  { key: 'labelPrint', label: '打印标签', def: true },
  { key: 'points', label: '积分', def: true },
  { key: 'minCharge', label: '计低消', def: true },
  { key: 'giftable', label: '可赠送', def: true },
  { key: 'marketPrice', label: '时价菜', def: false },
  { key: 'stock', label: '计库存', def: true },
  { key: 'scanDineIn', label: '扫码限堂食', def: false },
  { key: 'recommend', label: '推荐菜', def: false },
  { key: 'weigh', label: '称重菜', def: false },
  { key: 'directSale', label: '直销商品', def: false },
  { key: 'serviceFee', label: '收服务费', def: false },
  { key: 'multiEat', label: '一菜多吃', def: false },
  { key: 'giftPay', label: '赠金结账', def: true }
]

const form = reactive<any>(blankForm())
const pickerVisible = ref(false)
const pickerTarget = ref(0)
const pickerExclude = ref<string[]>([])

function blankForm() {
  const f: any = {
    dishCode: '', dishName: '', pinyinCode: '', dishType: props.defaultType || 1, categoryId: '',
    salePrice: 0, memberPrice1: 0, memberPrice2: 0, memberPrice3: 0, costPrice: 0,
    unitId: '', unitName: '份', barcode: '', description: '', minQty: 1, stepQty: 1, orderLimitQty: 0,
    commissionType: 0, commissionValue: 0, planId: 0, packFeeType: 1, financeCategory: '',
    imageUrl: '', bannerImageUrl: '', saleDateType: 0, saleStart: '', saleEnd: '', status: 1, sortNo: 0,
    practiceGroups: [] as any[], specs: [] as any[]
  }
  for (const c of channels) f[c.key] = true
  for (const a of attrDefs) f[a.key] = a.def
  return f
}

const categoryOptions = computed(() => {
  const build = (nodes: any[]): any[] => (nodes || []).map((n) => ({
    value: String(n.id),
    label: n.categoryName,
    children: n.children?.length ? build(n.children) : undefined
  }))
  return build(props.categories)
})

async function onOpen() {
  activeTab.value = 'basic'
  readOnly.value = false
  storeLimited.value = false
  detail.value = null
  Object.assign(form, blankForm())
  loadDicts()
  if (props.dishId) {
    loading.value = true
    try {
      const data: any = await http.get(`/dishes/${props.dishId}`)
      detail.value = data
      readOnly.value = !!data.readOnly
      storeLimited.value = !!data.storeLimited
      Object.assign(form, {
        dishCode: data.dishCode, dishName: data.dishName, pinyinCode: data.pinyinCode,
        dishType: data.dishType || 1, categoryId: String(data.categoryId || ''),
        salePrice: num(data.salePrice), memberPrice1: num(data.memberPrice1), memberPrice2: num(data.memberPrice2),
        memberPrice3: num(data.memberPrice3), costPrice: num(data.costPrice),
        unitId: data.unitId ? String(data.unitId) : '', unitName: data.unitName || '',
        barcode: data.barcode || '', description: data.description || '',
        minQty: num(data.minQty, 1), stepQty: num(data.stepQty, 1), orderLimitQty: Number(data.orderLimitQty || 0),
        commissionType: Number(data.commissionType || 0), commissionValue: num(data.commissionValue),
        planId: Number(data.planId || 0), packFeeType: Number(data.packFeeType ?? 1),
        financeCategory: data.financeCategory || '', imageUrl: data.imageUrl || '',
        bannerImageUrl: data.bannerImageUrl || '', saleDateType: Number(data.saleDateType || 0),
        saleStart: fmtDate(data.saleStart), saleEnd: fmtDate(data.saleEnd), status: Number(data.status ?? 1),
        sortNo: Number(data.sortNo || 0),
        practiceGroups: (data.practiceGroups || []).map((g: any, i: number) => ({
          key: `g-${i}`, groupName: g.groupName, required: !!g.required,
          maxLimit: !!g.maxLimit || Number(g.maxSelect || 0) > 0, maxSelect: Number(g.maxSelect || 1),
          items: (g.items || []).map((it: any, j: number) => ({
            key: `i-${i}-${j}`, practiceId: Number(it.practiceId || 0), practiceName: it.practiceName,
            addType: Number(it.addType || 0), addAmount: num(it.addAmount), isDefault: !!it.isDefault
          }))
        })),
        specs: (data.specs || []).map((s: any, i: number) => ({
          key: `s-${i}`, specName: s.specName, defaultQty: Number(s.defaultQty || 0), price: num(s.price),
          memberPrice1: num(s.memberPrice1), memberPrice2: num(s.memberPrice2), memberPrice3: num(s.memberPrice3)
        }))
      })
      for (const c of channels) form[c.key] = data[c.key] !== false
      for (const a of attrDefs) form[a.key] = !!data[a.key]
    } catch {
      close(false)
    } finally {
      loading.value = false
    }
  } else {
    genCode()
  }
}

function num(v: any, def = 0) {
  const n = Number(v)
  return Number.isFinite(n) ? n : def
}

function fmtDate(v: any) {
  if (!v) return ''
  return String(v).replace('T', ' ').slice(0, 19)
}

async function loadDicts() {
  try {
    const [u, s]: any = await Promise.all([
      http.get('/crud/prod_unit/options').catch(() => []),
      http.get('/dish-spec-dict').catch(() => [])
    ])
    units.value = u || []
    specDict.value = s || []
  } catch {
    units.value = []
    specDict.value = []
  }
}

async function genCode() {
  try {
    const data: any = await http.get('/dishes/next-code')
    form.dishCode = data.dishCode
  } catch {
    form.dishCode = 'D' + String(Date.now()).slice(-8)
  }
}

async function autoPinyin() {
  if (storeLimited.value) return
  if (form.pinyinCode || !form.dishName) return
  try {
    const data: any = await http.get('/dishes/pinyin', { params: { name: form.dishName } })
    form.pinyinCode = data.pinyinCode
  } catch {
    // 拼音生成失败不阻断录入
  }
}

function onUnitPick(id: string) {
  const u = units.value.find((x) => String(x.id) === String(id))
  if (u) form.unitName = u.label
}

async function onImageChange(event: Event, type: 'dish' | 'banner') {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    ElMessage.warning('仅支持 jpg/png/webp 图片')
    input.value = ''
    return
  }
  if (file.size > 2 * 1024 * 1024) {
    ElMessage.warning('单张图片不能超过 2MB')
    input.value = ''
    return
  }
  try {
    const fd = new FormData()
    fd.append('file', file)
    const data: any = await http.post(`/dishes/image?type=${type}`, fd)
    if (type === 'banner') form.bannerImageUrl = data.url
    else form.imageUrl = data.url
    ElMessage.success('图片已上传')
  } catch {
    // 统一错误提示
  } finally {
    input.value = ''
  }
}

function addGroup() {
  form.practiceGroups.push({
    key: `g-${Date.now()}`, groupName: `做法组 ${form.practiceGroups.length + 1}`,
    required: false, maxLimit: false, maxSelect: 1, items: []
  })
}

async function removeGroup(gi: number) {
  const g = form.practiceGroups[gi]
  try {
    await ElMessageBox.confirm(`确认删除该做法组？组内 ${g.items.length} 个做法将一并移除`, '删除确认',
      { type: 'warning' })
  } catch {
    return
  }
  form.practiceGroups.splice(gi, 1)
}

function openPicker(gi: number) {
  pickerTarget.value = gi
  pickerExclude.value = form.practiceGroups[gi].items.map((x: any) => x.practiceName)
  pickerVisible.value = true
}

function onPracticesPicked(list: any[]) {
  const g = form.practiceGroups[pickerTarget.value]
  if (!g) return
  for (const p of list) {
    g.items.push({
      key: `i-${Date.now()}-${p.id}`, practiceId: Number(p.id), practiceName: p.practiceName,
      addType: Number(p.addType || 0), addAmount: num(p.addAmount), isDefault: false
    })
  }
}

function setDefault(group: any, row: any, value: boolean) {
  if (!value) return
  for (const it of group.items) {
    if (it !== row) it.isDefault = false
  }
}

function addSpec() {
  form.specs.push({
    key: `s-${Date.now()}`, specName: '', defaultQty: form.specs.length ? 0 : 1,
    price: 0, memberPrice1: 0, memberPrice2: 0, memberPrice3: 0
  })
}

async function removeSpec(index: number) {
  if (form.specs.length <= 1) {
    ElMessage.warning('至少保留一行规格，如需取消全部规格请直接清空价格配置')
    return
  }
  form.specs.splice(index, 1)
}

function specStopped(name: string) {
  const s = specDict.value.find((x) => x.specName === name)
  return !!s && Number(s.status) === 0
}

function close(v = false) {
  emit('update:modelValue', v)
}

function save() {
  if (readOnly.value) return
  if (storeLimited.value) {
    submit({
      salePrice: form.salePrice, memberPrice1: form.memberPrice1, memberPrice2: form.memberPrice2,
      memberPrice3: form.memberPrice3, status: form.status
    })
    return
  }
  if (!form.dishCode.trim()) return ElMessage.warning('请输入菜品编码')
  if (!form.dishName.trim()) return ElMessage.warning('请输入菜品名称')
  if (!form.categoryId) return ElMessage.warning('请选择菜品分类')
  if (!form.unitName.trim()) return ElMessage.warning('请填写菜品单位')
  if (!form.marketPrice && (form.salePrice === null || form.salePrice === undefined || Number(form.salePrice) <= 0)) {
    return ElMessage.warning('请填写菜品售价，或勾选时价菜')
  }
  if (!channels.some((c) => form[c.key])) return ElMessage.warning('至少选择一个显示端')
  if (form.saleDateType === 1 && (!form.saleStart || !form.saleEnd)) return ElMessage.warning('请填写售卖起止时间')
  for (const g of form.practiceGroups) {
    if (g.required && !g.items.length) return ElMessage.warning(`做法组「${g.groupName}」设为必选，请至少添加一个做法`)
  }
  const defaults = form.specs.filter((s: any) => Number(s.defaultQty) > 0).length
  if (defaults > 1) return ElMessage.warning('默认规格只能有一个')
  for (const s of form.specs) {
    if (!s.specName) return ElMessage.warning('请选择规格名称')
    if (s.price === null || s.price === undefined) return ElMessage.warning(`请填写「${s.specName}」的单价`)
  }

  const body: any = {
    dishCode: form.dishCode.trim(), dishName: form.dishName.trim(), pinyinCode: form.pinyinCode.trim(),
    dishType: form.dishType, categoryId: form.categoryId, unitId: form.unitId || 0,
    unitName: form.unitName.trim(), salePrice: form.salePrice, memberPrice1: form.memberPrice1,
    memberPrice2: form.memberPrice2, memberPrice3: form.memberPrice3, costPrice: form.costPrice,
    barcode: form.barcode, description: form.description, minQty: form.minQty, stepQty: form.stepQty,
    orderLimitQty: form.orderLimitQty, commissionType: form.commissionType,
    commissionValue: form.commissionValue, planId: form.planId, packFeeType: form.packFeeType,
    financeCategory: form.financeCategory, imageUrl: form.imageUrl, bannerImageUrl: form.bannerImageUrl,
    saleDateType: form.saleDateType, saleStart: form.saleStart, saleEnd: form.saleEnd,
    status: form.status, sortNo: form.sortNo,
    practiceGroups: form.practiceGroups.map((g: any) => ({
      groupName: g.groupName, required: !!g.required, maxLimit: !!g.maxLimit,
      maxSelect: g.maxLimit ? Number(g.maxSelect || 1) : 0,
      items: g.items.map((it: any) => ({
        practiceId: it.practiceId, practiceName: it.practiceName,
        addType: Number(it.addType || 0), addAmount: Number(it.addAmount || 0), isDefault: !!it.isDefault
      }))
    })),
    specs: form.specs.map((s: any) => ({
      specName: s.specName, defaultQty: Number(s.defaultQty || 0), price: Number(s.price || 0),
      memberPrice1: Number(s.memberPrice1 || 0), memberPrice2: Number(s.memberPrice2 || 0),
      memberPrice3: Number(s.memberPrice3 || 0)
    }))
  }
  for (const c of channels) body[c.key] = !!form[c.key]
  for (const a of attrDefs) body[a.key] = !!form[a.key]
  submit(body)
}

async function submit(body: any) {
  saving.value = true
  try {
    if (props.dishId) {
      await http.put(`/dishes/${props.dishId}`, body)
    } else {
      await http.post('/dishes', body)
    }
    ElMessage.success('保存成功')
    emit('saved')
    close(false)
  } catch {
    // 错误由拦截器提示，抽屉保持打开
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.drawer-body { padding-bottom: 12px; }
.group-title {
  font-size: 14px; font-weight: 600; margin: 8px 0 12px; padding-left: 9px; position: relative;
}
.group-title::before {
  content: ''; position: absolute; left: 0; top: 2px; width: 3px; height: 14px; border-radius: 2px;
  background: var(--brand);
}
.group-title:not(:first-child) { margin-top: 18px; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; column-gap: 18px; }
.form-grid :deep(.el-form-item) { margin-bottom: 14px; }
.image-row { display: flex; gap: 18px; }
.image-card { width: 190px; }
.image-label { font-size: 12px; color: var(--muted); margin-bottom: 6px; }
.image-box {
  position: relative; width: 170px; height: 170px; border: 1px dashed #d7deea; border-radius: 8px;
  overflow: hidden; cursor: pointer; background: #fafbfe;
}
.image-box.banner { width: 260px; height: 146px; }
.image-box.disabled { cursor: not-allowed; opacity: .85; }
.image-box .image-empty { display: grid; place-items: center; height: 100%; color: var(--muted); font-size: 13px; }
.image-input { position: absolute; inset: 0; opacity: 0; cursor: pointer; }
.image-actions {
  position: absolute; inset: 0; display: flex; align-items: center; justify-content: center; gap: 6px;
  background: rgba(0, 0, 0, .45); opacity: 0; transition: opacity .15s;
}
.image-box:hover .image-actions { opacity: 1; }
.channel-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 24px; }
.channel-item {
  display: flex; align-items: center; justify-content: space-between; border: 1px solid var(--line);
  border-radius: 8px; padding: 8px 12px; font-size: 13px;
}
.attr-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px 16px; }
.attr-item { display: flex; align-items: center; gap: 8px; font-size: 13px; }
.tab-toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.empty-block {
  border: 1px dashed var(--line); border-radius: 8px; padding: 40px; text-align: center; color: var(--muted);
}
.practice-group { border: 1px solid var(--line); border-radius: 10px; padding: 12px; margin-bottom: 14px; }
.practice-head { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
.practice-head .bar { width: 3px; height: 16px; border-radius: 2px; background: var(--brand); }
:deep(.dish-tabs .el-tabs__item.is-active) { color: var(--brand); }
:deep(.dish-tabs .el-tabs__active-bar) { background-color: var(--brand); }
</style>
