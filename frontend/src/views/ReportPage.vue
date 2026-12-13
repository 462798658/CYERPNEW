<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ data?.title || '报表' }}</h2>
        <p>{{ code }} · 数据范围：{{ user.displayStore?.storeName || '全部门店' }} · 共 {{ data?.total || 0 }} 行</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Download" @click="exportCsv">导出 CSV</el-button>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 250px" />
        <el-input v-model="keyword" placeholder="关键字（部分报表支持）" clearable style="width: 220px" @keyup.enter="load" />
        <el-button type="primary" plain :icon="Search" @click="load">查询</el-button>
        <div class="spacer" />
        <span class="muted">口径：营业日 · 已结账订单（含挂账）</span>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="data?.rows || []" stripe size="default" style="width: 100%" max-height="calc(100vh - 300px)">
          <el-table-column type="index" width="56" label="#" />
          <el-table-column v-for="c in data?.columns || []" :key="c.key" :label="c.label" :min-width="widthOf(c.key)" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="isMoney(c.key)" class="mono">￥{{ money(row[c.key]) }}</span>
              <span v-else-if="c.key === 'status' || c.key === 'order_status' || c.key === 'reconcile_status'">{{ statusLabel(c.key, row[c.key]) }}</span>
              <span v-else>{{ row[c.key] ?? '-' }}</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="所选区间暂无数据" :image-size="80" /></template>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import dayjs from 'dayjs'
import { Download, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ code: string }>()
const user = useUserStore()
const data = ref<any>(null)
const loading = ref(false)
const keyword = ref('')
const range = ref<string[]>([dayjs().subtract(6, 'day').format('YYYY-MM-DD'), dayjs().format('YYYY-MM-DD')])

function money(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}
function isMoney(key: string) {
  return /amount|price|paid|credit|refund|profit|cost|diff|settle|balance/.test(key)
}
function widthOf(key: string) {
  if (key === 'order_no' || key === 'pay_no' || key === 'bill_no' || key === 'voucher_code') return 180
  if (key === 'created_at' || key === 'checkout_at' || key === 'paid_at') return 165
  if (/name|dish/.test(key)) return 150
  return 120
}
function statusLabel(key: string, v: any) {
  const maps: Record<string, Record<string, string>> = {
    status: { 0: '待核销/草稿', 1: '正常/待审核', 2: '已完成/已审核', 3: '已执行/锁定', 4: '已结账', 5: '已挂账', 7: '已退款', 8: '已反结账' },
    order_status: { 0: '待接单', 1: '已接单', 2: '制作中', 3: '配送中', 4: '已完成', 5: '已取消' },
    reconcile_status: { 0: '待对账', 1: '已对账', 2: '差异' }
  }
  return maps[key]?.[String(v)] || String(v ?? '-')
}

async function load() {
  loading.value = true
  try {
    data.value = await http.get(`/report/${props.code}`, {
      params: {
        start: range.value?.[0],
        end: range.value?.[1],
        keyword: keyword.value || undefined,
        storeId: user.currentStoreId || undefined
      }
    })
  } finally {
    loading.value = false
  }
}

function exportCsv() {
  const cols = data.value?.columns || []
  const rows = data.value?.rows || []
  if (!cols.length) return
  const head = cols.map((c: any) => `"${c.label}"`).join(',')
  const body = rows.map((r: any) => cols.map((c: any) => `"${String(r[c.key] ?? '').replace(/"/g, '""')}"`).join(',')).join('\n')
  const blob = new Blob(['\ufeff' + head + '\n' + body], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `${data.value?.title || props.code}_${dayjs().format('YYYYMMDDHHmm')}.csv`
  a.click()
  URL.revokeObjectURL(a.href)
}

onMounted(load)
</script>
