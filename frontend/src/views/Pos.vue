<template>
  <div class="page" style="padding-bottom: 12px">
    <div class="page-head" style="margin-bottom: 12px">
      <div>
        <h2>收银台</h2>
        <p>{{ user.displayStore?.storeName }} · {{ shift ? '班次 ' + shift.shiftNo : '未开班（仍可开单）' }}</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-radio-group v-model="mode" @change="resetOrder">
          <el-radio-button value="table">桌台模式</el-radio-button>
          <el-radio-button value="quick">快餐开单</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" @click="loadBoard">刷新桌台</el-button>
      </div>
    </div>

    <div class="table-board">
      <div class="panel" v-if="mode === 'table'">
        <div class="area-block">
          <h4>桌台区域 <span>{{ totalTables }} 桌</span></h4>
          <div v-for="a in areas" :key="a.id">
            <h4 style="margin-top: 14px">{{ a.areaName }} <span>{{ a.tables.length }}</span></h4>
            <div class="table-grid">
              <div v-for="t in a.tables" :key="t.id" class="table-card"
                   :class="{ busy: Number(t.status) === 2 }" @click="selectTable(t)">
                <div class="name">{{ t.tableCode }}</div>
                <div class="meta">
                  <span>{{ t.seatCount }} 人</span>
                  <span v-if="Number(t.status) === 2" style="color: var(--brand)">￥{{ money(t.totalAmount) }}</span>
                  <span v-else>空闲</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="panel pos-main" v-else style="padding: 24px; align-items: center; justify-content: center">
        <el-empty description="快餐模式：直接从右侧菜单点单" :image-size="90" />
        <div class="muted">无需选择桌台，下单后可直接结账</div>
      </div>

      <div class="panel pos-main">
        <div class="cat-tabs">
          <div class="cat-tab" :class="{ active: activeCategory === 0 }" @click="activeCategory = 0">全部</div>
          <div v-for="c in visibleCategories" :key="c.id" class="cat-tab"
               :class="{ active: activeCategory === Number(c.id) }" @click="activeCategory = Number(c.id)">
            {{ c.name }}
          </div>
        </div>
        <div class="dish-grid">
          <div v-for="d in filteredDishes" :key="d.id" class="dish-card"
               :class="{ 'sold-out': Number(d.soldOut) === 1 || Number(d.storeSoldOut) === 1 }"
               @click="addDish(d)">
            <div class="name">{{ d.name }}</div>
            <div class="price">￥{{ money(d.price) }}</div>
            <div class="muted" style="font-size: 12px; margin-top: 4px">会员价 ￥{{ money(d.memberPrice) }}</div>
          </div>
          <el-empty v-if="!filteredDishes.length" description="该分类暂无菜品" :image-size="70" />
        </div>
      </div>

      <div class="panel pos-main">
        <div class="panel-title">
          <h3>{{ mode === 'quick' ? '快餐订单' : (activeTable ? activeTable.tableName : '未选桌台') }}</h3>
          <el-button v-if="order" link type="primary" @click="bindMember">绑定会员</el-button>
        </div>
        <div class="cart-list">
          <div v-for="it in displayItems" :key="it.key" class="cart-item">
            <div class="grow">
              <div class="nm">{{ it.name }}</div>
              <div class="pr">￥{{ money(it.price) }} × {{ it.qty }}</div>
            </div>
            <div class="mono" style="font-weight: 600">￥{{ money(Number(it.price) * Number(it.qty)) }}</div>
            <el-button v-if="it.orderItemId" link type="danger" size="small" @click="returnDish(it)">退</el-button>
            <el-button v-else link type="danger" size="small" @click="removeLocal(it)">删</el-button>
          </div>
          <div v-if="!displayItems.length" class="cart-empty">
            请选择桌台后点击菜品下单<br />
            <span style="font-size: 12px">或切换“快餐开单”直接点菜</span>
          </div>
        </div>
        <div class="cart-foot">
          <div class="cart-total">
            <span class="muted">应收金额</span>
            <span class="big">￥{{ money(payable) }}</span>
          </div>
          <div style="display: flex; gap: 8px">
            <el-button v-if="localItems.length" type="warning" style="flex: 1" :loading="submitting" @click="submitItems">
              {{ order ? '加菜下单' : '确认下单' }}
            </el-button>
            <el-button type="primary" style="flex: 1" :disabled="!order || Number(order.status) >= 4" @click="openCheckout">
              结账
            </el-button>
          </div>
          <div style="display: flex; gap: 8px; margin-top: 8px">
            <el-button v-if="order" style="flex: 1" @click="printTicket">打印小票</el-button>
            <el-button style="flex: 1" @click="resetOrder">清空 / 换台</el-button>
          </div>
        </div>
      </div>
    </div>

    <el-dialog v-model="openDialog" title="开台" width="380px">
      <el-form label-width="80px">
        <el-form-item label="桌台">{{ openTableInfo?.tableName }}</el-form-item>
        <el-form-item label="用餐人数"><el-input-number v-model="guests" :min="1" :max="30" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="openDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmOpen">开台</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="checkoutDialog" title="结账" width="560px" destroy-on-close>
      <div style="display: flex; justify-content: space-between; margin-bottom: 14px">
        <div><span class="muted">应收</span> <b style="font-size: 20px; color: var(--brand)">￥{{ money(payable) }}</b></div>
        <div style="display: flex; align-items: center; gap: 8px">
          <span class="muted">抹零</span>
          <el-input-number v-model="roundOff" :min="0" :precision="2" :controls="false" style="width: 90px" />
        </div>
      </div>
      <el-checkbox v-model="useCredit" style="margin-bottom: 10px">企业挂账</el-checkbox>
      <el-select v-if="useCredit" v-model="corpId" placeholder="选择挂账企业" filterable style="width: 100%; margin-bottom: 12px">
        <el-option v-for="c in corps" :key="c.value" :label="c.label" :value="c.value" />
      </el-select>
      <template v-else>
        <div v-for="(p, i) in payments" :key="i" style="display: flex; gap: 10px; margin-bottom: 10px">
          <el-select v-model="p.payType" style="width: 150px" @change="syncMethod(p)">
            <el-option label="现金" :value="1" />
            <el-option label="微信" :value="2" />
            <el-option label="支付宝" :value="3" />
            <el-option label="银行卡" :value="4" />
            <el-option label="会员储值" :value="5" />
          </el-select>
          <el-input-number v-model="p.amount" :min="0" :precision="2" :controls="false" style="flex: 1" />
          <el-button v-if="payments.length > 1" link type="danger" @click="payments.splice(i, 1)">删除</el-button>
        </div>
        <el-button link type="primary" @click="addPay">+ 添加支付方式</el-button>
      </template>
      <template #footer>
        <el-button @click="checkoutDialog = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="doCheckout">确认收款</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="memberDialog" title="绑定会员" width="420px">
      <el-select v-model="memberId" filterable placeholder="选择会员" style="width: 100%">
        <el-option v-for="m in members" :key="m.value" :label="m.label" :value="m.value" />
      </el-select>
      <template #footer>
        <el-button @click="memberDialog = false">取消</el-button>
        <el-button type="primary" @click="saveMember">绑定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const mode = ref<'table' | 'quick'>('table')
const areas = ref<any[]>([])
const categories = ref<any[]>([])
const dishes = ref<any[]>([])
const activeCategory = ref(0)
const activeTable = ref<any>(null)
const sessionId = ref(0)
const order = ref<any>(null)
const localItems = ref<any[]>([])
const shift = ref<any>(null)
const submitting = ref(false)
const openDialog = ref(false)
const openTableInfo = ref<any>(null)
const guests = ref(2)
const checkoutDialog = ref(false)
const payments = ref<any[]>([])
const roundOff = ref(0)
const useCredit = ref(false)
const corpId = ref<number>()
const corps = ref<any[]>([])
const memberDialog = ref(false)
const memberId = ref<number>()
const members = ref<any[]>([])

const totalTables = computed(() => areas.value.reduce((s, a) => s + a.tables.length, 0))
const activeArea = computed(() => {
  if (!activeTable.value) return null
  const id = Number(activeTable.value.id)
  return areas.value.find((a) => (a.tables || []).some((t: any) => Number(t.id) === id)) || null
})
const allowedCategoryIds = computed<number[]>(() =>
  mode.value === 'table' && activeTable.value
    ? (activeArea.value?.categoryIds || []).map((x: any) => Number(x))
    : []
)
const visibleCategories = computed(() =>
  allowedCategoryIds.value.length
    ? categories.value.filter((c) => allowedCategoryIds.value.includes(Number(c.id)))
    : categories.value
)
const filteredDishes = computed(() => {
  let list = dishes.value
  if (allowedCategoryIds.value.length) {
    list = list.filter((d) => allowedCategoryIds.value.includes(Number(d.categoryId)))
  }
  return activeCategory.value === 0 ? list : list.filter((d) => Number(d.categoryId) === activeCategory.value)
})

watch(activeTable, () => {
  activeCategory.value = 0
})
const displayItems = computed(() => {
  const list: any[] = []
  for (const it of order.value?.items || []) {
    if (Number(it.status) !== 1) continue
    list.push({ key: 'o' + it.id, orderItemId: it.id, name: it.dishName, price: it.unitPrice, qty: it.qty })
  }
  for (const it of localItems.value) {
    list.push({ key: 'l' + it.dishId, dishId: it.dishId, name: it.name, price: it.price, qty: it.qty })
  }
  return list
})
const payable = computed(() => {
  let sum = Number(order.value?.payableAmount || 0)
  for (const it of localItems.value) sum += Number(it.price) * Number(it.qty)
  return Math.max(0, sum - Number(roundOff.value || 0))
})

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
async function loadBoard() {
  areas.value = ((await http.get('/trade/table-board')) as any) || []
}
async function loadMenu() {
  const data: any = await http.get('/trade/menu')
  categories.value = data.categories || []
  dishes.value = data.dishes || []
}
async function loadShift() {
  shift.value = (await http.get('/trade/shifts/current').catch(() => null)) as any
}

function selectTable(t: any) {
  if (Number(t.status) === 2) {
    activeTable.value = t
    sessionId.value = Number(t.sessionId || 0)
    localItems.value = []
    if (Number(t.orderId) > 0) loadOrder(Number(t.orderId))
    else order.value = null
  } else {
    openTableInfo.value = t
    guests.value = Number(t.seatCount || 2)
    openDialog.value = true
  }
}

async function confirmOpen() {
  const data: any = await http.post(`/trade/tables/${openTableInfo.value.id}/open`, { guestCount: guests.value })
  openDialog.value = false
  activeTable.value = { ...openTableInfo.value, status: 2, sessionId: data.sessionId, tableName: openTableInfo.value.tableName, tableCode: openTableInfo.value.tableCode, seatCount: openTableInfo.value.seatCount }
  sessionId.value = Number(data.sessionId)
  order.value = null
  localItems.value = []
  loadBoard()
}

async function loadOrder(id: number) {
  const data: any = await http.get(`/trade/orders/${id}`)
  order.value = data.order
  roundOff.value = Number(data.order.roundOff || 0)
}

function addDish(d: any) {
  if (Number(d.soldOut) === 1 || Number(d.storeSoldOut) === 1) return ElMessage.warning('该菜品已估清')
  if (mode.value === 'table' && !activeTable.value) return ElMessage.warning('请先选择桌台')
  if (order.value && Number(order.value.status) >= 4) return ElMessage.warning('订单已结账，无法加菜')
  const found = localItems.value.find((x) => x.dishId === d.id)
  if (found) found.qty += 1
  else localItems.value.push({ dishId: d.id, name: d.name, price: Number(d.price), qty: 1 })
}

function removeLocal(it: any) {
  localItems.value = localItems.value.filter((x) => x.dishId !== it.dishId)
}

async function submitItems() {
  if (!localItems.value.length) return
  submitting.value = true
  try {
    const items = localItems.value.map((x) => ({ dishId: x.dishId, qty: x.qty }))
    let data: any
    if (!order.value) {
      data = await http.post('/trade/orders', {
        tableSessionId: sessionId.value || undefined,
        tableId: activeTable.value?.id || undefined,
        guestCount: guests.value,
        orderType: mode.value === 'quick' ? 2 : 1,
        items
      })
    } else {
      data = await http.post(`/trade/orders/${order.value.id}/items`, { items })
    }
    order.value = data.order
    localItems.value = []
    ElMessage.success('已下单')
    await loadBoard()
  } finally {
    submitting.value = false
  }
}

async function returnDish(it: any) {
  const { value } = await ElMessageBox.prompt(`退菜：${it.name}，请输入数量`, '退菜确认', {
    inputValue: '1', inputPattern: /^\d+(\.\d+)?$/, inputErrorMessage: '请输入数量'
  })
  const data: any = await http.post(`/trade/orders/${order.value.id}/return`, {
    itemId: it.orderItemId, qty: Number(value), reason: '顾客退菜'
  })
  order.value = data.order
  ElMessage.success('已退菜')
}

async function openCheckout() {
  if (!order.value) return
  roundOff.value = 0
  useCredit.value = false
  corpId.value = undefined
  payments.value = [{ payType: 2, methodCode: 'WECHAT', amount: Number(order.value.payableAmount || 0) }]
  if (!corps.value.length) {
    corps.value = ((await http.get('/crud/trade_credit_corp/options').catch(() => [])) as any) || []
  }
  checkoutDialog.value = true
}
function addPay() {
  payments.value.push({ payType: 1, methodCode: 'CASH', amount: 0 })
}
function syncMethod(p: any) {
  p.methodCode = { 1: 'CASH', 2: 'WECHAT', 3: 'ALIPAY', 4: 'BANK', 5: 'MEMBER' }[p.payType] || 'OTHER'
}

async function doCheckout() {
  submitting.value = true
  try {
    const body: any = { roundOff: Number(roundOff.value || 0) }
    if (useCredit.value) {
      if (!corpId.value) return ElMessage.warning('请选择挂账企业')
      body.corpId = corpId.value
    } else {
      body.payments = payments.value.map((p) => ({ payType: p.payType, methodCode: p.methodCode, amount: p.amount }))
    }
    const data: any = await http.post(`/trade/orders/${order.value.id}/checkout`, body)
    ElMessage.success('结账成功')
    checkoutDialog.value = false
    order.value = data.order
    localItems.value = []
    activeTable.value = null
    sessionId.value = 0
    await loadBoard()
    await loadShift()
  } finally {
    submitting.value = false
  }
}

async function bindMember() {
  if (!members.value.length) {
    members.value = ((await http.get('/crud/mem_member/options').catch(() => [])) as any) || []
  }
  memberId.value = undefined
  memberDialog.value = true
}
async function saveMember() {
  if (!memberId.value) return
  const data: any = await http.post(`/trade/orders/${order.value.id}/member`, { memberId: memberId.value })
  order.value = data.order
  memberDialog.value = false
  ElMessage.success('已绑定会员')
}

async function printTicket() {
  ElMessage.success('小票已发送至前台打印机（演示）')
}

function resetOrder() {
  activeTable.value = null
  sessionId.value = 0
  order.value = null
  localItems.value = []
  roundOff.value = 0
}

onMounted(async () => {
  await Promise.all([loadBoard(), loadMenu(), loadShift()])
})
</script>
