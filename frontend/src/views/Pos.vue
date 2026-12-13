<template>
  <div class="pos-wrap">
    <div class="pos-tables">
      <div class="page-head" style="margin-bottom: 12px">
        <div>
          <h2>收银台</h2>
          <p>{{ user.displayStore?.storeName }} · 点击空闲桌台开台，点击在用桌台继续点餐</p>
        </div>
        <div style="display: flex; gap: 10px">
          <el-button :icon="Refresh" @click="reload">刷新</el-button>
          <el-button plain type="primary" :icon="Plus" @click="startTakeout">快餐/外带开单</el-button>
        </div>
      </div>

      <div v-for="area in board" :key="area.id" style="margin-bottom: 6px">
        <div class="area-title">
          <el-icon><Grid /></el-icon>{{ area.areaName }}
          <el-tag size="small" effect="plain">{{ area.tables.length }} 桌</el-tag>
        </div>
        <div class="table-grid">
          <div
            v-for="t in area.tables"
            :key="t.id"
            class="table-card"
            :class="{ busy: t.status === 2 || t.sessionId }"
            @click="onTable(t)"
          >
            <span class="tstate">{{ t.sessionId ? '使用中' : '空闲' }}</span>
            <div class="tname">{{ t.tableName }}</div>
            <div class="tseat">{{ t.seatCount }} 人位 · {{ t.tableCode }}</div>
            <div v-if="t.sessionId" class="tamount">
              ￥{{ money(t.totalAmount) }}
              <span class="muted" style="font-weight: 400"> · {{ t.guestCount }} 人</span>
            </div>
          </div>
        </div>
      </div>
      <el-empty v-if="!board.length" description="暂无桌台，请先在基础资料中配置" />
    </div>

    <div class="pos-side">
      <div class="pos-side-head">
        <div>
          <div style="font-weight: 600">{{ currentTitle }}</div>
          <div class="muted" style="font-size: 11.5px">
            {{ order?.orderNo || (currentSession ? '尚未下单' : '未选择桌台') }}
          </div>
        </div>
        <div style="display: flex; gap: 6px">
          <el-tag v-if="order" size="small" effect="plain" :type="statusType(order.status)">{{ statusName(order.status) }}</el-tag>
          <el-button v-if="currentSession || takeoutMode" size="small" type="primary" plain :icon="Plus" @click="dishVisible = true">加菜</el-button>
        </div>
      </div>

      <div class="pos-items">
        <div v-for="it in order?.items || []" :key="it.id" class="pos-item">
          <div>
            <div class="name">
              {{ it.dishName }}
              <span v-if="Number(it.returnQty) > 0" class="muted">(退 {{ it.returnQty }})</span>
            </div>
            <div class="sub">
              x{{ it.qty }} · ￥{{ money(it.salePrice) }}
              <span v-if="it.specName"> · {{ it.specName }}</span>
              <span v-if="it.flavorText"> · {{ it.flavorText }}</span>
            </div>
          </div>
          <div style="text-align: right">
            <div class="amt">￥{{ money(it.netAmount) }}</div>
            <el-button
              v-if="order && [1,2,3].includes(order.status)"
              link
              type="danger"
              size="small"
              @click="returnDish(it)"
            >退菜</el-button>
          </div>
        </div>
        <el-empty v-if="!order?.items?.length" description="暂无菜品，点击加菜开始点单" :image-size="70" />
      </div>

      <div class="pos-total">
        <div class="row"><span class="muted">原价</span><span>￥{{ money(order?.originalAmount) }}</span></div>
        <div class="row"><span class="muted">优惠</span><span>-￥{{ money(order?.discountAmount) }}</span></div>
        <div class="row">
          <span class="muted">应收</span>
          <span class="grand">￥{{ money(order?.payableAmount) }}</span>
        </div>
        <div style="display: flex; gap: 8px; margin-top: 10px">
          <el-button style="flex: 1" @click="clearSelection">清空</el-button>
          <el-button style="flex: 2" type="primary" :disabled="!order" @click="openCheckout">结账</el-button>
        </div>
      </div>
    </div>

    <!-- 开台 -->
    <el-dialog v-model="openVisible" title="开台" width="420px">
      <el-form label-width="80px">
        <el-form-item label="桌台"><el-input :model-value="pendingTable?.tableName" disabled /></el-form-item>
        <el-form-item label="人数">
          <el-input-number v-model="openForm.guestCount" :min="1" :max="50" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="openForm.remark" placeholder="选填" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="openVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmOpen">确认开台</el-button>
      </template>
    </el-dialog>

    <!-- 点菜 -->
    <el-dialog v-model="dishVisible" title="选择菜品" width="760px" destroy-on-close>
      <div class="cat-tabs">
        <div class="cat-tab" :class="{ active: activeCat === 0 }" @click="activeCat = 0">全部</div>
        <div
          v-for="c in menu.categories"
          :key="c.id"
          class="cat-tab"
          :class="{ active: String(activeCat) === String(c.id) }"
          @click="activeCat = c.id"
        >{{ c.name }}</div>
      </div>
      <div class="dish-grid">
        <div
          v-for="d in filteredDishes"
          :key="d.id"
          class="dish-card"
          :class="{ muted: d.store_sold_out === 1 || d.sold_out === 1 }"
          @click="addDish(d)"
        >
          <div class="dn">{{ d.name }}</div>
          <div class="dp">￥{{ money(d.store_price > 0 ? d.store_price : d.price) }}</div>
          <div class="ds">{{ d.dish_code }} <span v-if="d.store_sold_out === 1 || d.sold_out === 1">· 已估清</span></div>
        </div>
      </div>
      <template #footer><el-button @click="dishVisible = false">完成</el-button></template>
    </el-dialog>

    <!-- 结账 -->
    <el-dialog v-model="checkoutVisible" title="结账" width="520px">
      <div v-if="order" style="margin-bottom: 14px; padding: 12px 14px; background: #fff7f3; border-radius: 10px">
        <div style="display: flex; justify-content: space-between; align-items: baseline">
          <span class="muted">应收金额</span>
          <span style="font-size: 26px; font-weight: 700; color: #e5482f">￥{{ money(finalPayable) }}</span>
        </div>
      </div>
      <el-form label-width="90px">
        <el-form-item label="支付方式">
          <el-radio-group v-model="checkoutForm.payType">
            <el-radio-button :value="2">微信</el-radio-button>
            <el-radio-button :value="3">支付宝</el-radio-button>
            <el-radio-button :value="1">现金</el-radio-button>
            <el-radio-button :value="4">银行卡</el-radio-button>
            <el-radio-button :value="5">会员储值</el-radio-button>
            <el-radio-button :value="6">企业挂账</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="checkoutForm.payType === 5" label="会员">
          <el-select v-model="checkoutForm.memberId" filterable style="width: 100%" placeholder="选择会员">
            <el-option v-for="m in members" :key="m.value" :label="m.label" :value="Number(m.value)" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="checkoutForm.payType === 6" label="挂账企业">
          <el-select v-model="checkoutForm.corpId" filterable style="width: 100%" placeholder="选择企业">
            <el-option v-for="c in corps" :key="c.value" :label="c.label" :value="Number(c.value)" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="checkoutForm.payType === 6" label="签单人">
          <el-input v-model="checkoutForm.signerName" placeholder="签单人姓名" />
        </el-form-item>
        <el-form-item label="抹零">
          <el-input-number v-model="checkoutForm.roundOff" :min="0" :precision="2" :controls="false" style="width: 140px" />
          <span class="muted" style="margin-left: 8px">实收将按抹零后金额记账</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="checkoutVisible = false">取消</el-button>
        <el-button type="primary" :loading="paying" @click="submitCheckout">确认收款</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Grid, Plus, Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const board = ref<any[]>([])
const menu = reactive<{ categories: any[]; dishes: any[] }>({ categories: [], dishes: [] })
const activeCat = ref<any>(0)
const currentSession = ref<any>(null)
const order = ref<any>(null)
const takeoutMode = ref(false)
const dishVisible = ref(false)
const openVisible = ref(false)
const checkoutVisible = ref(false)
const paying = ref(false)
const pendingTable = ref<any>(null)
const openForm = reactive({ guestCount: 2, remark: '' })
const checkoutForm = reactive<any>({ payType: 2, memberId: undefined, corpId: undefined, signerName: '', roundOff: 0 })
const members = ref<any[]>([])
const corps = ref<any[]>([])

const currentTitle = computed(() => {
  if (currentSession.value) return currentSession.value.tableName || '当前桌台'
  if (takeoutMode.value) return '快餐 / 外带'
  return '未选择桌台'
})
const filteredDishes = computed(() => {
  const list = menu.dishes || []
  if (!activeCat.value) return list
  return list.filter((d) => String(d.category_id) === String(activeCat.value))
})
const finalPayable = computed(() => Math.max(0, Number(order.value?.payableAmount || 0) - Number(checkoutForm.roundOff || 0)))

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function statusName(s: any) {
  return { 0: '待下单', 1: '已下单', 2: '制作中', 3: '待结账', 4: '已结账', 5: '已挂账', 6: '已取消', 7: '已退款', 8: '已反结账' }[Number(s)] || ''
}
function statusType(s: any) {
  return Number(s) === 4 ? 'success' : Number(s) === 5 ? 'warning' : 'info'
}

async function reload() {
  const [b, m] = await Promise.all([
    http.get('/trade/table-board', { params: { storeId: user.currentStoreId || undefined } }),
    http.get('/trade/menu', { params: { storeId: user.currentStoreId || undefined } })
  ])
  board.value = b as any
  menu.categories = (m as any).categories || []
  menu.dishes = (m as any).dishes || []
}

async function onTable(t: any) {
  if (t.sessionId) {
    currentSession.value = { sessionId: t.sessionId, tableName: t.tableName, tableId: t.id }
    takeoutMode.value = false
    if (t.orderId) await loadOrder(t.orderId)
    else order.value = null
    if (!order.value) dishVisible.value = true
    return
  }
  pendingTable.value = t
  openForm.guestCount = Math.max(1, Number(t.seatCount || 2))
  openForm.remark = ''
  openVisible.value = true
}

async function confirmOpen() {
  if (!pendingTable.value) return
  const res: any = await http.post(`/trade/tables/${pendingTable.value.id}/open`, {
    guestCount: openForm.guestCount,
    remark: openForm.remark
  })
  openVisible.value = false
  currentSession.value = { sessionId: res.sessionId, tableName: pendingTable.value.tableName, tableId: pendingTable.value.id }
  takeoutMode.value = false
  order.value = null
  await reload()
  dishVisible.value = true
}

function startTakeout() {
  currentSession.value = null
  order.value = null
  takeoutMode.value = true
  dishVisible.value = true
}

function clearSelection() {
  currentSession.value = null
  order.value = null
  takeoutMode.value = false
}

async function loadOrder(id: any) {
  const data: any = await http.get(`/trade/orders/${id}`)
  order.value = data.order
  order.value.items = data.items
  order.value.payments = data.payments
}

async function addDish(d: any) {
  if (d.store_sold_out === 1 || d.sold_out === 1) {
    ElMessage.warning('该菜品已估清')
    return
  }
  const items = [{ dishId: d.id, qty: 1 }]
  if (!order.value) {
    const body: any = {
      storeId: user.currentStoreId,
      guestCount: currentSession.value ? openForm.guestCount : 1,
      orderType: currentSession.value ? 1 : 2,
      items
    }
    if (currentSession.value) {
      body.tableSessionId = currentSession.value.sessionId
      body.tableId = currentSession.value.tableId
    }
    const data: any = await http.post('/trade/orders', body)
    order.value = data.order
    order.value.items = data.items
    order.value.payments = data.payments
  } else {
    await http.post(`/trade/orders/${order.value.id}/items`, { items })
    await loadOrder(order.value.id)
  }
  ElMessage.success('已下单：' + d.name)
  reloadQuiet()
}

async function reloadQuiet() {
  if (takeoutMode.value) return
  const b: any = await http.get('/trade/table-board', { params: { storeId: user.currentStoreId || undefined } })
  board.value = b
}

async function returnDish(item: any) {
  await ElMessageBox.confirm(`确认退菜「${item.dishName}」1 份？`, '退菜确认', { type: 'warning' })
  await http.post(`/trade/orders/${order.value.id}/return-dish`, { itemId: item.id, qty: 1, reason: '收银台退菜' })
  await loadOrder(order.value.id)
  ElMessage.success('退菜成功')
}

async function openCheckout() {
  if (!order.value) return
  checkoutForm.payType = 2
  checkoutForm.memberId = order.value.memberId ? Number(order.value.memberId) : undefined
  checkoutForm.corpId = undefined
  checkoutForm.signerName = ''
  checkoutForm.roundOff = 0
  if (!members.value.length && user.hasPerm('member:member:list')) {
    members.value = (await http.get('/crud/mem_member/options')) as any
  }
  if (!corps.value.length && user.hasPerm('credit:account:list')) {
    corps.value = (await http.get('/crud/corp_account/options')) as any
  }
  checkoutVisible.value = true
}

async function submitCheckout() {
  const o = order.value
  if (!o) return
  if (checkoutForm.payType === 6 && !checkoutForm.corpId) {
    ElMessage.warning('请选择挂账企业')
    return
  }
  paying.value = true
  try {
    if (checkoutForm.memberId && Number(checkoutForm.memberId) !== Number(o.memberId)) {
      await http.post(`/trade/orders/${o.id}/member`, { memberId: checkoutForm.memberId })
    }
    const payments = checkoutForm.payType === 6
      ? []
      : [{ payType: checkoutForm.payType, amount: finalPayable.value }]
    await http.post(`/trade/orders/${o.id}/checkout`, {
      payments,
      corpId: checkoutForm.payType === 6 ? checkoutForm.corpId : undefined,
      signerName: checkoutForm.signerName,
      roundOff: checkoutForm.roundOff
    })
    ElMessage.success('结账成功，小票打印任务已生成')
    checkoutVisible.value = false
    clearSelection()
    await reload()
  } finally {
    paying.value = false
  }
}

onMounted(reload)
</script>
