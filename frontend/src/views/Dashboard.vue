<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>经营概况</h2>
        <p>{{ data.businessDate }} · {{ storeName }} · 实时经营数据</p>
      </div>
      <el-button :icon="Refresh" @click="load">刷新</el-button>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="label">今日营收</div>
        <div class="value">￥{{ money(data.kpi?.revenue) }}</div>
        <div class="sub">含挂账收入</div>
      </div>
      <div class="kpi-card">
        <div class="label">今日订单</div>
        <div class="value">{{ data.kpi?.orders ?? 0 }}</div>
        <div class="sub">已结账单数</div>
      </div>
      <div class="kpi-card">
        <div class="label">客单价</div>
        <div class="value">￥{{ money(data.kpi?.avgPrice) }}</div>
        <div class="sub">营收 / 订单</div>
      </div>
      <div class="kpi-card">
        <div class="label">预估毛利</div>
        <div class="value">￥{{ money(data.kpi?.grossProfit) }}</div>
        <div class="sub">营收 - 成本</div>
      </div>
      <div class="kpi-card">
        <div class="label">退款 / 撤销</div>
        <div class="value">{{ data.kpi?.refundCount ?? 0 }} <span style="font-size: 14px">笔</span></div>
        <div class="sub">金额 ￥{{ money(data.kpi?.refundAmount) }}</div>
      </div>
      <div class="kpi-card">
        <div class="label">在开桌台</div>
        <div class="value">{{ data.kpi?.openTables ?? 0 }}<span style="font-size: 15px; color: var(--muted)"> / {{ data.kpi?.totalTables ?? 0 }}</span></div>
        <div class="sub">桌台占用情况</div>
      </div>
      <div class="kpi-card">
        <div class="label">翻台率</div>
        <div class="value">{{ data.kpi?.tableTurnover ?? 0 }}</div>
        <div class="sub">订单数 / 桌台数</div>
      </div>
      <div class="kpi-card">
        <div class="label">会员消费</div>
        <div class="value">￥{{ money(data.kpi?.memberConsume) }}</div>
        <div class="sub">会员订单实收</div>
      </div>
    </div>

    <div class="grid-2">
      <div class="panel">
        <div class="panel-title"><h3>分时营收</h3><span class="muted">按结账时间统计</span></div>
        <div ref="hourRef" class="chart" />
      </div>
      <div class="panel">
        <div class="panel-title"><h3>支付汇总</h3><span class="muted">今日各渠道</span></div>
        <div style="padding: 10px 18px 18px">
          <div v-for="p in data.payments || []" :key="p.methodCode + p.payType" style="display: flex; align-items: center; justify-content: space-between; padding: 11px 0; border-bottom: 1px dashed var(--line)">
            <div>
              <div style="font-weight: 600">{{ p.methodName }}</div>
              <div class="muted" style="font-size: 12px">{{ p.cnt }} 笔</div>
            </div>
            <div class="mono" style="font-weight: 700">￥{{ money(p.amount) }}</div>
          </div>
          <el-empty v-if="!data.payments?.length" description="今日暂无支付数据" :image-size="64" />
        </div>
      </div>
    </div>

    <div class="grid-2">
      <div class="panel">
        <div class="panel-title"><h3>30 天营收趋势</h3><span class="muted">营业额 / 订单数</span></div>
        <div ref="trendRef" class="chart" />
      </div>
      <div class="panel">
        <div class="panel-title"><h3>品类销售占比</h3><span class="muted">今日实收</span></div>
        <div ref="catRef" class="chart" />
      </div>
    </div>

    <div class="grid-3">
      <div class="panel">
        <div class="panel-title"><h3>热销菜品 TOP10</h3></div>
        <div style="padding: 6px 18px 16px">
          <div v-for="(d, i) in data.topDishes || []" :key="d.name" style="display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px dashed var(--line)">
            <span><b style="color: var(--muted); margin-right: 8px">{{ i + 1 }}</b>{{ d.name }}</span>
            <span class="muted">x{{ Number(d.qty).toFixed(0) }} · ￥{{ money(d.amount) }}</span>
          </div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-title"><h3>门店排行</h3></div>
        <div style="padding: 6px 18px 16px">
          <div v-for="(s, i) in data.stores || []" :key="s.id" style="display: flex; justify-content: space-between; padding: 9px 0; border-bottom: 1px dashed var(--line)">
            <span><b style="color: var(--muted); margin-right: 8px">{{ i + 1 }}</b>{{ s.name }}</span>
            <span class="mono">￥{{ money(s.amount) }}</span>
          </div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-title"><h3>经营提醒</h3></div>
        <div style="padding: 10px 18px 16px">
          <el-alert v-for="(a, i) in data.alerts || []" :key="i" :title="a.message" :type="a.level === 'warning' ? 'warning' : 'info'"
                    :closable="false" show-icon style="margin-bottom: 8px" />
          <div v-for="m in data.marketing || []" :key="m.name" style="display: flex; align-items: center; gap: 8px; padding: 8px 0">
            <el-tag size="small" type="success" effect="plain">进行中</el-tag>
            <span>{{ m.name }}</span>
          </div>
          <el-empty v-if="!data.alerts?.length && !data.marketing?.length" description="暂无提醒" :image-size="60" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const user = useUserStore()
const data = ref<any>({ kpi: {}, payments: [], hourly: [], trend: [], categories: [], topDishes: [], stores: [], alerts: [] })
const hourRef = ref<HTMLElement>()
const trendRef = ref<HTMLElement>()
const catRef = ref<HTMLElement>()
let charts: echarts.ECharts[] = []

const storeName = computed(() => user.displayStore?.storeName || user.user?.tenantName || '')

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

async function load() {
  data.value = (await http.get('/report/dashboard', { params: { storeId: user.currentStoreId || undefined } })) as any
  await nextTick()
  render()
}

function init(el?: HTMLElement) {
  if (!el) return null
  const old = echarts.getInstanceByDom(el)
  if (old) return old
  const c = echarts.init(el)
  charts.push(c)
  return c
}

function render() {
  const hourly = data.value.hourly || []
  init(hourRef.value)?.setOption({
    grid: { left: 46, right: 22, top: 24, bottom: 32 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: hourly.map((x: any) => `${x.hour}:00`), axisLine: { lineStyle: { color: '#e5e9f2' } } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f4f9' } } },
    series: [{
      type: 'bar', data: hourly.map((x: any) => Number(x.amount || 0)), barWidth: 18,
      itemStyle: { color: '#ff7a45', borderRadius: [4, 4, 0, 0] }
    }]
  })

  const trend = data.value.trend || []
  init(trendRef.value)?.setOption({
    grid: { left: 46, right: 22, top: 24, bottom: 32 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trend.map((x: any) => String(x.date).slice(5)), axisLine: { lineStyle: { color: '#e5e9f2' } } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#f1f4f9' } } },
    series: [{
      type: 'line', smooth: true, symbol: 'none', data: trend.map((x: any) => Number(x.amount || 0)),
      lineStyle: { width: 2.5, color: '#ff7a45' },
      areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: 'rgba(255,122,69,.3)' }, { offset: 1, color: 'rgba(255,122,69,0)' }
      ]) }
    }]
  })

  const cats = data.value.categories || []
  init(catRef.value)?.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: ￥{c} ({d}%)' },
    legend: { bottom: 6, icon: 'circle', textStyle: { color: '#6b7280' } },
    series: [{
      type: 'pie', radius: ['42%', '66%'], center: ['50%', '44%'], avoidLabelOverlap: true,
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      data: cats.map((x: any) => ({ name: x.name, value: Number(x.amount || 0) })),
      color: ['#ff7a45', '#ffb020', '#36a2eb', '#22a06b', '#8b5cf6', '#e5484d']
    }]
  })
}

function resize() {
  charts.forEach((c) => c.resize())
}

onMounted(() => {
  load()
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach((c) => c.dispose())
  charts = []
})
</script>
