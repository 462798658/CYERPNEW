<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>经营概况</h2>
        <p>{{ data?.businessDate || today }} · {{ user.displayStore?.storeName || '全部门店' }} · 实时经营数据</p>
      </div>
      <div style="display: flex; gap: 10px; align-items: center">
        <el-tag effect="plain" round>{{ user.isHq ? '总部视角' : '门店视角' }}</el-tag>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi">
        <div class="kpi-label">今日营收（实收）</div>
        <div class="kpi-value">￥{{ money(kpi.paid) }}<small>元</small></div>
        <div class="kpi-sub">总营业额 <b>￥{{ money(kpi.revenue) }}</b> · 挂账 ￥{{ money(kpi.credit) }}</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">今日订单数</div>
        <div class="kpi-value">{{ kpi.orders || 0 }}<small>单</small></div>
        <div class="kpi-sub">堂食 <b>{{ kpi.dineIn || 0 }}</b> · 外卖 <b>{{ kpi.takeout || 0 }}</b> · 团购 <b>{{ kpi.groupon || 0 }}</b></div>
      </div>
      <div class="kpi">
        <div class="kpi-label">今日客单价</div>
        <div class="kpi-value">￥{{ money(kpi.avgPrice) }}<small>元</small></div>
        <div class="kpi-sub">客流量 <b>{{ kpi.guests || 0 }}</b> 人 · 退款 {{ kpi.refundCount || 0 }} 笔</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">预估毛利</div>
        <div class="kpi-value">￥{{ money(kpi.grossProfit) }}<small>元</small></div>
        <div class="kpi-sub">毛利率 <b>{{ percent(kpi.grossRate) }}</b> · 优惠 ￥{{ money(kpi.discount) }}</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">退款 / 撤销</div>
        <div class="kpi-value">{{ kpi.refundCount || 0 }}<small>笔</small></div>
        <div class="kpi-sub">退款金额 <b>￥{{ money(kpi.refundAmount) }}</b></div>
      </div>
      <div class="kpi">
        <div class="kpi-label">在开桌台</div>
        <div class="kpi-value">{{ tables.open || 0 }}<small>/ {{ tables.total || 0 }} 桌</small></div>
        <div class="kpi-sub">空闲 <b>{{ tables.idle || 0 }}</b> · 待结账 <b>{{ tables.waitCheckout || 0 }}</b></div>
      </div>
      <div class="kpi">
        <div class="kpi-label">翻台率</div>
        <div class="kpi-value">{{ tables.turnoverRate ?? 0 }}<small>次/桌</small></div>
        <div class="kpi-sub">按今日已结账订单 / 桌台数估算</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">会员消费</div>
        <div class="kpi-value">￥{{ money(marketing.memberAmount) }}<small>元</small></div>
        <div class="kpi-sub">会员订单 <b>{{ marketing.memberOrders || 0 }}</b> 单 · 券核销 {{ marketing.couponUsed || 0 }} 张</div>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 14px">
      <div class="panel-body" style="display: flex; gap: 22px; flex-wrap: wrap">
        <div v-for="p in kpi.payments || []" :key="p.pay_type" style="min-width: 120px">
          <div class="muted">{{ payLabel(p.pay_type) }} · {{ p.cnt }} 笔</div>
          <div style="font-size: 18px; font-weight: 700; margin-top: 3px">￥{{ money(p.amount) }}</div>
        </div>
        <div v-if="!(kpi.payments || []).length" class="muted">今日暂无收款</div>
      </div>
    </div>

    <div class="chart-grid">
      <div class="panel">
        <div class="panel-head"><h3>今日分时营收</h3><span class="muted">按结账小时</span></div>
        <div class="panel-body"><div ref="hourlyRef" class="chart"></div></div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>品类销售占比</h3><span class="muted">今日实收</span></div>
        <div class="panel-body"><div ref="pieRef" class="chart"></div></div>
      </div>
    </div>

    <div class="panel" style="margin-bottom: 14px">
      <div class="panel-head">
        <h3>营收趋势</h3>
        <el-radio-group v-model="trendDays" size="small">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
        </el-radio-group>
      </div>
      <div class="panel-body"><div ref="trendRef" class="chart" style="height: 280px"></div></div>
    </div>

    <div class="chart-grid">
      <div class="panel">
        <div class="panel-head"><h3>热销商品 TOP 10</h3><span class="muted">近 7 天销量</span></div>
        <div class="panel-body"><div ref="topRef" class="chart" style="height: 300px"></div></div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>门店营收排行</h3><el-tag size="small" effect="plain">总部视图</el-tag></div>
        <div class="panel-body" style="padding-top: 6px">
          <el-table :data="data?.stores || []" size="small" :show-header="true">
            <el-table-column type="index" width="46" label="#" />
            <el-table-column prop="name" label="门店" />
            <el-table-column prop="orders" label="单量" width="70" />
            <el-table-column label="实收" align="right">
              <template #default="{ row }">￥{{ money(row.amount) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </div>
    </div>

    <div class="chart-grid" style="grid-template-columns: 1fr 1fr 1fr; margin-bottom: 0">
      <div class="panel">
        <div class="panel-head"><h3>台位与堂食</h3></div>
        <div class="panel-body">
          <div class="table-stats" style="grid-template-columns: 1fr 1fr">
            <div class="table-stat"><div class="n">{{ tables.open || 0 }}</div><div class="l">在开台</div></div>
            <div class="table-stat"><div class="n">{{ tables.idle || 0 }}</div><div class="l">空闲桌</div></div>
            <div class="table-stat"><div class="n">{{ tables.waitCheckout || 0 }}</div><div class="l">待结账</div></div>
            <div class="table-stat"><div class="n">{{ tables.turnoverRate ?? 0 }}</div><div class="l">翻台率</div></div>
          </div>
          <el-divider />
          <div class="kpi-mini">
            <div class="item"><div class="l">团购核销</div><div class="v">{{ marketing.grouponCount || 0 }} 张</div></div>
            <div class="item"><div class="l">核销金额</div><div class="v">￥{{ money(marketing.grouponAmount) }}</div></div>
            <div class="item"><div class="l">券优惠</div><div class="v">￥{{ money(marketing.couponAmount) }}</div></div>
          </div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>告警与待办</h3><el-tag size="small" type="warning" effect="plain">{{ (data?.alerts || []).length }} 条</el-tag></div>
        <div class="panel-body" style="padding-top: 4px">
          <div v-for="(a, i) in data?.alerts || []" :key="i" class="alert-item">
            <el-icon :color="a.level === 'danger' ? '#dc2626' : a.level === 'warning' ? '#d97706' : '#2563eb'">
              <WarningFilled />
            </el-icon>
            <span style="flex: 1">{{ a.title }}</span>
            <el-tag size="small" :type="a.level === 'danger' ? 'danger' : a.level === 'warning' ? 'warning' : 'info'" effect="plain">
              {{ a.level === 'danger' ? '紧急' : a.level === 'warning' ? '关注' : '提示' }}
            </el-tag>
          </div>
          <div v-if="!(data?.alerts || []).length" class="muted" style="padding: 20px 0; text-align: center">暂无告警</div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-head"><h3>快捷入口</h3></div>
        <div class="panel-body">
          <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
            <el-button v-for="q in quickLinks" :key="q.path" plain style="height: 46px; justify-content: flex-start" @click="go(q.path)">
              <el-icon style="margin-right: 8px"><component :is="q.icon" /></el-icon>{{ q.name }}
            </el-button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { Refresh, WarningFilled } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const router = useRouter()
const data = ref<any>(null)
const kpi = reactive<any>({})
const tables = reactive<any>({})
const marketing = reactive<any>({})
const trendDays = ref(7)
const hourlyRef = ref()
const pieRef = ref()
const trendRef = ref()
const topRef = ref()
const charts: any[] = []
const today = dayjs().format('YYYY-MM-DD')

const quickLinks = [
  { name: '收银台', path: '/pos', icon: 'Monitor' },
  { name: '订单明细', path: '/store/order', icon: 'List' },
  { name: '交班', path: '/store/shift', icon: 'Clock' },
  { name: '日结', path: '/store/day-close', icon: 'Calendar' },
  { name: '菜品销售', path: '/report/sales/dish-detail', icon: 'Dish' },
  { name: '库存预警', path: '/inventory/report/stock', icon: 'Box' }
]

function money(v: any) {
  const n = Number(v || 0)
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function percent(v: any) {
  return (Number(v || 0) * 100).toFixed(1) + '%'
}
function payLabel(t: any) {
  return { 1: '现金', 2: '微信', 3: '支付宝', 4: '银行卡', 5: '会员储值', 6: '企业挂账', 7: '团购券' }[Number(t)] || '其他'
}
function go(path: string) {
  if (!user.menus.length) return
  router.push(path)
}

async function load() {
  const d: any = await http.get('/report/dashboard', { params: { storeId: user.currentStoreId || undefined } })
  data.value = d
  Object.assign(kpi, d.kpi || {})
  Object.assign(tables, d.tables || {})
  Object.assign(marketing, d.marketing || {})
  await nextTick()
  render()
}

function initChart(refEl: any) {
  if (!refEl) return null
  const existing = echarts.getInstanceByDom(refEl)
  const c = existing || echarts.init(refEl)
  if (!existing) charts.push(c)
  return c
}

function render() {
  const h = initChart(hourlyRef.value)
  if (h) {
    const rows = data.value?.hourly || []
    h.setOption({
      grid: { left: 46, right: 18, top: 28, bottom: 30 },
      tooltip: { trigger: 'axis', valueFormatter: (v: any) => '￥' + Number(v).toFixed(2) },
      xAxis: { type: 'category', data: rows.map((x: any) => x.hour + ':00'), axisLine: { lineStyle: { color: '#dfe5ef' } }, axisLabel: { color: '#7b8798' } },
      yAxis: { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#7b8798' } },
      series: [{ type: 'line', smooth: true, symbolSize: 6, data: rows.map((x: any) => x.amount), areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(255,122,69,.35)' }, { offset: 1, color: 'rgba(255,122,69,0)' }]) }, lineStyle: { width: 3, color: '#ff7a45' }, itemStyle: { color: '#ff7a45' } }]
    })
  }
  const p = initChart(pieRef.value)
  if (p) {
    const rows = data.value?.categories || []
    p.setOption({
      tooltip: { trigger: 'item', valueFormatter: (v: any) => '￥' + Number(v).toFixed(2) },
      legend: { bottom: 0, icon: 'circle', textStyle: { color: '#6b7280', fontSize: 11 } },
      color: ['#ff7a45', '#36cfc9', '#597ef7', '#ffc53d', '#9254de', '#73d13d', '#ff85c0'],
      series: [{ type: 'pie', radius: ['42%', '68%'], center: ['50%', '44%'], avoidLabelOverlap: true, itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 }, label: { formatter: '{b}\n{d}%', fontSize: 11 }, data: rows.map((x: any) => ({ name: x.name || '未分类', value: x.amount })) }]
    })
  }
  const t = initChart(trendRef.value)
  if (t) {
    const rows = (data.value?.trend || []).slice(-trendDays.value)
    t.setOption({
      grid: { left: 52, right: 22, top: 30, bottom: 34 },
      tooltip: { trigger: 'axis' },
      legend: { right: 10, top: 0, textStyle: { color: '#6b7280' } },
      xAxis: { type: 'category', data: rows.map((x: any) => String(x.date).slice(5)), axisLine: { lineStyle: { color: '#dfe5ef' } }, axisLabel: { color: '#7b8798' } },
      yAxis: [
        { type: 'value', name: '实收', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#7b8798' } },
        { type: 'value', name: '单量', splitLine: { show: false }, axisLabel: { color: '#7b8798' } }
      ],
      series: [
        { name: '实收', type: 'bar', barWidth: 16, itemStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: '#ff9a62' }, { offset: 1, color: '#ff7a45' }]), borderRadius: [4, 4, 0, 0] }, data: rows.map((x: any) => x.amount) },
        { name: '单量', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 5, lineStyle: { color: '#597ef7', width: 2 }, itemStyle: { color: '#597ef7' }, data: rows.map((x: any) => x.orders) }
      ]
    })
  }
  const top = initChart(topRef.value)
  if (top) {
    const rows = [...(data.value?.topDishes || [])].reverse()
    top.setOption({
      grid: { left: 96, right: 30, top: 16, bottom: 24 },
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      xAxis: { type: 'value', splitLine: { lineStyle: { color: '#eef2f8' } }, axisLabel: { color: '#7b8798' } },
      yAxis: { type: 'category', data: rows.map((x: any) => x.name), axisLine: { show: false }, axisTick: { show: false }, axisLabel: { color: '#4b5563', fontSize: 11 } },
      series: [{ type: 'bar', barWidth: 12, itemStyle: { borderRadius: [0, 6, 6, 0], color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [{ offset: 0, color: '#ffb899' }, { offset: 1, color: '#ff7a45' }]) }, data: rows.map((x: any) => x.qty) }]
    })
  }
}

watch(trendDays, render)
watch(() => user.currentStoreId, load)
onMounted(load)
onBeforeUnmount(() => charts.forEach((c) => c.dispose()))
</script>
