<template>
  <el-drawer :model-value="modelValue" :title="plan ? '必点菜设置-编辑' : '必点菜设置-新增'" size="min(720px, 94vw)"
             :close-on-click-modal="false" destroy-on-close @update:model-value="close" @open="init">
    <div v-loading="loading" class="drawer-body">
      <el-form label-width="96px">
        <el-form-item label="方案名称" required>
          <el-input v-model="form.planName" maxlength="50" show-word-limit
                    placeholder="如 每人必点蘸料 / 包间必点招牌菜" />
        </el-form-item>

        <el-form-item label="活动渠道" required>
          <div class="channel-grid">
            <div v-for="c in channels" :key="c.code" class="channel-row">
              <span class="channel-name">{{ c.name }}</span>
              <el-checkbox-group v-model="form.channels" class="mode-group">
                <el-checkbox v-for="m in c.modes" :key="m.value" :value="m.value">{{ m.name }}</el-checkbox>
              </el-checkbox-group>
            </div>
            <div class="muted hint">至少选择一个渠道模式；扫码点餐支持正餐、快餐与外卖，其余渠道仅正餐与快餐。</div>
          </div>
        </el-form-item>

        <el-form-item label="活动时间" required>
          <div class="time-block">
            <el-radio-group v-model="form.timeType">
              <el-radio :value="1">长期有效</el-radio>
              <el-radio :value="2">指定时间</el-radio>
            </el-radio-group>
            <el-date-picker v-if="form.timeType === 2" v-model="form.dateRange" type="daterange"
                            value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期"
                            :shortcuts="dateShortcuts" :clearable="false" style="width: 300px" />
            <div class="muted hint">
              <template v-if="form.timeType === 1">长期有效：启用后持续生效，直到手动停止。</template>
              <template v-else>指定时间：按自然日生效，开始日 00:00:00 至结束日 23:59:59。</template>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="桌台区域" required>
          <div class="area-block">
            <el-checkbox v-model="form.allAreaChecked" :true-value="1" :false-value="0">全部区域</el-checkbox>
            <el-select v-if="form.allAreaChecked !== 1" v-model="form.areaIds" multiple collapse-tags
                       collapse-tags-tooltip filterable placeholder="请选择桌台区域" style="width: 100%">
              <el-option v-for="a in areas" :key="a.id" :label="a.label" :value="a.id" />
            </el-select>
            <div class="muted hint">
              <template v-if="form.allAreaChecked === 1">全部区域：全店所有桌台均需按本方案校验。</template>
              <template v-else>仅所选区域内的桌台按本方案校验。</template>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="必点类型" required>
          <el-radio-group v-model="form.orderType">
            <el-radio :value="1">每人必点一份</el-radio>
            <el-radio :value="2">每笔订单必点一份</el-radio>
          </el-radio-group>
          <div class="muted hint">每人必点按就餐人数计算必点数量；每笔订单必点整单只需满足一次。</div>
        </el-form-item>

        <el-form-item label="必点规则" required>
          <el-radio-group v-model="form.ruleType">
            <el-radio :value="1">固定菜品</el-radio>
            <el-radio :value="2" disabled>可选菜品</el-radio>
          </el-radio-group>
          <div class="muted hint">本期仅支持固定菜品：直接指定必点菜品与数量；可选菜品圈选（多选一）列入后续迭代。</div>
        </el-form-item>

        <el-form-item label="必点菜品" required>
          <div class="dish-block">
            <div class="dish-head">
              <span>已选 <b>{{ form.dishes.length }}</b> 个菜品</span>
              <el-button type="primary" link :icon="Plus" @click="dishVisible = true">选择菜品</el-button>
            </div>
            <el-table :data="form.dishes" size="small" class="dish-table">
              <el-table-column type="index" label="序号" width="56" />
              <el-table-column prop="dishName" label="菜品名称" min-width="140" />
              <el-table-column prop="unitName" label="单位" width="70" />
              <el-table-column prop="specSummary" label="规格" width="120">
                <template #default="{ row }">{{ row.specSummary || '-' }}</template>
              </el-table-column>
              <el-table-column label="必点数量" width="110" align="center">
                <template #default="{ row }">
                  <el-input-number v-model="row.qty" :min="0.01" :precision="2" :step="1" :controls="false"
                                   size="small" style="width: 84px" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="70" align="center">
                <template #default="{ $index }">
                  <el-button link type="danger" @click="form.dishes.splice($index, 1)">移除</el-button>
                </template>
              </el-table-column>
              <template #empty><el-empty description="请点击「选择菜品」添加必点菜品" :image-size="56" /></template>
            </el-table>
          </div>
        </el-form-item>

        <el-form-item label="校验时机" required>
          <div class="check-block">
            <div class="check-row">
              <el-switch v-model="form.checkOrder" :active-value="1" :inactive-value="0" />
              <span>下单时校验</span>
              <span class="muted">未达必点要求时下单拦截并提示</span>
            </div>
            <div class="check-row">
              <el-switch v-model="form.checkSettle" :active-value="1" :inactive-value="0" />
              <span>结账时校验</span>
              <span class="muted">结账前再次校验，未达标不允许结账</span>
            </div>
            <div class="muted hint">下单时校验与结账时校验至少开启一项。</div>
          </div>
        </el-form-item>
      </el-form>
    </div>

    <template #footer>
      <el-button v-if="!plan" type="primary" :loading="saving" @click="submit(true)">保存继续</el-button>
      <el-button type="primary" :loading="saving" @click="submit(false)">保存</el-button>
      <el-button @click="close(false)">取消</el-button>
    </template>

    <MustOrderDishDialog v-model="dishVisible" :selected-dishes="form.dishes" @confirm="onDishesPicked" />
  </el-drawer>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import http from '@/api/http'
import MustOrderDishDialog from './MustOrderDishDialog.vue'

const props = defineProps<{ modelValue: boolean; plan: any; storeId?: string }>()
const emit = defineEmits<{ 'update:modelValue': [boolean]; saved: [] }>()

const channels = ref<any[]>([])
const areas = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const dishVisible = ref(false)

const form = reactive<any>({
  storeId: 0,
  planName: '',
  channels: [],
  timeType: 1,
  dateRange: null,
  allAreaChecked: 1,
  areaIds: [],
  orderType: 1,
  ruleType: 1,
  dishes: [],
  checkOrder: 1,
  checkSettle: 0
})

const dateShortcuts = [
  {
    text: '今天',
    value: () => {
      const d = new Date()
      return [d, d]
    }
  },
  {
    text: '昨天',
    value: () => {
      const d = new Date()
      d.setDate(d.getDate() - 1)
      return [d, d]
    }
  },
  {
    text: '本周',
    value: () => weekRange(0)
  },
  {
    text: '上周',
    value: () => weekRange(-7)
  },
  {
    text: '本月',
    value: () => {
      const now = new Date()
      return [new Date(now.getFullYear(), now.getMonth(), 1), new Date(now.getFullYear(), now.getMonth() + 1, 0)]
    }
  },
  {
    text: '上月',
    value: () => {
      const now = new Date()
      return [new Date(now.getFullYear(), now.getMonth() - 1, 1), new Date(now.getFullYear(), now.getMonth(), 0)]
    }
  }
]

function weekRange(offsetDays: number) {
  const now = new Date()
  const weekday = (now.getDay() + 6) % 7
  const start = new Date(now)
  start.setDate(now.getDate() - weekday + offsetDays)
  const end = new Date(start)
  end.setDate(start.getDate() + 6)
  return [start, end]
}

async function init() {
  form.planName = ''
  form.channels = []
  form.timeType = 1
  form.dateRange = null
  form.allAreaChecked = 1
  form.areaIds = []
  form.orderType = 1
  form.ruleType = 1
  form.dishes = []
  form.checkOrder = 1
  form.checkSettle = 0
  form.storeId = Number(props.storeId || 0)
  loading.value = true
  try {
    if (!channels.value.length) {
      channels.value = ((await http.get('/must-order-plans/channels')) as any) || []
    }
    if (props.plan) {
      form.storeId = Number(props.plan.storeId || 0)
      const data: any = await http.get(`/must-order-plans/${props.plan.id}`)
      applyDetail(data)
    }
    await loadAreas()
  } finally {
    loading.value = false
  }
}

function applyDetail(data: any) {
  form.planName = data.planName || ''
  form.channels = [...(data.channels || [])]
  form.timeType = Number(data.timeType || 1)
  form.dateRange = data.timeType === 2 && data.startAt
    ? [String(data.startAt).slice(0, 10), String(data.endAt).slice(0, 10)]
    : null
  form.allAreaChecked = Number(data.allArea || 0) === 1 ? 1 : 0
  form.areaIds = [...(data.areaIds || [])]
  form.orderType = Number(data.orderType || 1)
  form.ruleType = Number(data.ruleType || 1)
  form.checkOrder = Number(data.checkOrder || 0)
  form.checkSettle = Number(data.checkSettle || 0)
  form.dishes = (data.dishes || []).map((d: any) => ({
    dishId: String(d.dishId),
    dishName: d.dishName,
    unitName: d.unitName || '',
    specSummary: d.specSummary || '',
    qty: Number(d.qty || 1)
  }))
}

async function loadAreas() {
  try {
    const data: any = await http.get('/must-order-plans/table-areas', {
      params: { storeId: form.storeId > 0 ? String(form.storeId) : undefined }
    })
    areas.value = data || []
  } catch {
    areas.value = []
  }
}

function onDishesPicked(list: any[]) {
  form.dishes = list.map((d) => ({
    dishId: String(d.dishId),
    dishName: d.dishName,
    unitName: d.unitName || '',
    specSummary: d.specSummary || '',
    qty: Number(d.qty || 1)
  }))
}

async function submit(continueNext: boolean) {
  const name = String(form.planName || '').trim()
  if (!name) {
    ElMessage.warning('请填写方案名称')
    return
  }
  if (name.length > 50) {
    ElMessage.warning('方案名称最多 50 个字')
    return
  }
  if (!form.channels.length) {
    ElMessage.warning('请至少选择一个活动渠道')
    return
  }
  if (form.timeType === 2) {
    if (!form.dateRange || !form.dateRange[0] || !form.dateRange[1]) {
      ElMessage.warning('请选择活动开始与结束时间')
      return
    }
    if (form.dateRange[1] < form.dateRange[0]) {
      ElMessage.warning('结束时间不能早于开始时间')
      return
    }
  }
  if (form.allAreaChecked !== 1 && !form.areaIds.length) {
    ElMessage.warning('请选择桌台区域，或勾选「全部区域」')
    return
  }
  if (!form.dishes.length) {
    ElMessage.warning('请添加必点菜品')
    return
  }
  for (const d of form.dishes) {
    if (!(Number(d.qty) > 0)) {
      ElMessage.warning(`「${d.dishName}」的必点数量必须大于 0`)
      return
    }
  }
  if (!form.checkOrder && !form.checkSettle) {
    ElMessage.warning('下单时校验与结账时校验至少开启一项')
    return
  }
  const payload = {
    storeId: form.storeId > 0 ? form.storeId : undefined,
    planName: name,
    channels: form.channels,
    timeType: form.timeType,
    startAt: form.timeType === 2 ? form.dateRange?.[0] : undefined,
    endAt: form.timeType === 2 ? form.dateRange?.[1] : undefined,
    allArea: form.allAreaChecked,
    areaIds: form.allAreaChecked === 1 ? [] : form.areaIds,
    orderType: form.orderType,
    checkOrder: form.checkOrder,
    checkSettle: form.checkSettle,
    dishes: form.dishes.map((d: any) => ({ dishId: d.dishId, qty: Number(d.qty) }))
  }
  saving.value = true
  try {
    if (props.plan) {
      await http.put(`/must-order-plans/${props.plan.id}`, payload)
      ElMessage.success('保存成功')
      emit('saved')
      close(false)
      return
    }
    await http.post('/must-order-plans', payload)
    emit('saved')
    if (continueNext) {
      ElMessage.success('保存成功，可继续录入')
      form.planName = ''
      form.dishes = []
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
.drawer-body { padding-bottom: 8px; }
.channel-grid { width: 100%; display: flex; flex-direction: column; gap: 6px; }
.channel-row { display: flex; align-items: center; gap: 12px; }
.channel-name { width: 72px; font-size: 13px; color: var(--text); flex-shrink: 0; }
.mode-group { display: flex; gap: 4px; flex-wrap: wrap; }
.time-block { width: 100%; display: flex; flex-direction: column; gap: 8px; }
.area-block { width: 100%; display: flex; flex-direction: column; gap: 8px; }
.dish-block { width: 100%; }
.dish-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px; font-size: 13px; }
.dish-table { width: 100%; }
.check-block { width: 100%; display: flex; flex-direction: column; gap: 8px; }
.check-row { display: flex; align-items: center; gap: 10px; font-size: 13px; }
.hint { font-size: 12px; line-height: 1.6; }
</style>
