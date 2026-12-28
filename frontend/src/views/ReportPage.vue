<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ data.title || '经营报表' }}</h2>
        <p>{{ data.start }} 至 {{ data.end }} · 共 {{ data.rows?.length || 0 }} 行</p>
      </div>
      <div style="display: flex; gap: 10px">
        <el-button :icon="Download" @click="exportCsv">导出 CSV</el-button>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="panel" style="padding: 14px 16px; margin-bottom: 14px">
      <div class="toolbar" style="margin-bottom: 0">
        <el-date-picker v-model="range" type="daterange" value-format="YYYY-MM-DD"
                        start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" @change="load" />
        <el-select v-if="!user.isStoreScoped && user.stores.length" v-model="storeId" style="width: 170px" @change="load">
          <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
        </el-select>
        <el-button type="primary" plain :icon="Search" @click="load">查询</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="table-wrap">
        <el-table v-loading="loading" :data="data.rows || []" stripe show-summary :summary-method="summary">
          <el-table-column v-for="c in data.columns || []" :key="c.key" :prop="c.key" :label="c.label"
                           min-width="130" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ mono: isNumber(row[c.key]) }">{{ display(row[c.key]) }}</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="所选区间暂无数据" :image-size="80" /></template>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { Download, Refresh, Search } from '@element-plus/icons-vue'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'

const props = defineProps<{ code: string }>()
const user = useUserStore()
const loading = ref(false)
const storeId = ref<number>(Number(user.currentStoreId || 0))
const range = ref<string[]>(defaultRange())
const data = ref<any>({ rows: [], columns: [] })

function defaultRange() {
  const end = new Date()
  const start = new Date()
  start.setDate(end.getDate() - 6)
  const fmt = (d: Date) => d.toISOString().slice(0, 10)
  return [fmt(start), fmt(end)]
}
function isNumber(v: any) {
  return typeof v === 'number'
}
function display(v: any) {
  if (typeof v === 'number') return Number.isInteger(v) ? v : v.toFixed(2)
  return v ?? ''
}
function summary({ columns }: any) {
  return columns.map((c: any, i: number) => {
    if (i === 0) return '合计'
    const vals = (data.value.rows || []).map((r: any) => r[c.property]).filter((v: any) => typeof v === 'number')
    return vals.length ? vals.reduce((a: number, b: number) => a + b, 0).toFixed(2) : ''
  })
}

async function load() {
  if (!props.code) return
  loading.value = true
  try {
    data.value = (await http.get(`/report/${props.code}`, {
      params: {
        start: range.value?.[0],
        end: range.value?.[1],
        storeId: storeId.value || undefined
      }
    })) as any
  } finally {
    loading.value = false
  }
}

function exportCsv() {
  const cols = data.value.columns || []
  const rows = data.value.rows || []
  const lines = [cols.map((c: any) => c.label).join(',')]
  for (const r of rows) lines.push(cols.map((c: any) => `"${String(r[c.key] ?? '').replace(/"/g, '""')}"`).join(','))
  const blob = new Blob(['\ufeff' + lines.join('\n')], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `${data.value.title || props.code}.csv`
  a.click()
  URL.revokeObjectURL(a.href)
}

watch(() => props.code, load)
onMounted(load)
</script>
