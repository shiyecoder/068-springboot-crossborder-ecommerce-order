<template>
  <div class="dash">
    <!-- 8 项 KPI 单行 -->
    <div class="kpis">
      <div v-for="k in kpis" :key="k.key" class="kpi" :class="{ accent: k.accent }">
        <div class="k">{{ k.label }}</div>
        <div class="v">{{ k.value }}<small>{{ k.unit }}</small></div>
        <div class="h">{{ k.hint }}</div>
      </div>
    </div>

    <!-- 6 个图表 两行三列 -->
    <div class="grid6">
      <div class="card">
        <div class="sec-h">近 30 天订单量 <span class="sub">单</span></div>
        <Chart :option="optDaily" :height="chartH" />
      </div>
      <div class="card">
        <div class="sec-h">目的国分布 <span class="sub">订单占比</span></div>
        <Chart :option="optCountry" :height="chartH" />
      </div>
      <div class="card">
        <div class="sec-h">航线时效 p50 / p90 <span class="sub">对比标准天数</span></div>
        <Chart :option="optRoute" :height="chartH" />
      </div>
      <div class="card">
        <div class="sec-h">汇率走势 <span class="sub">USD/CNY 中间价</span></div>
        <Chart :option="optRate" :height="chartH" />
      </div>
      <div class="card">
        <div class="sec-h">退件原因 <span class="sub">近 90 天</span></div>
        <Chart :option="optReturn" :height="chartH" />
      </div>
      <div class="card">
        <div class="sec-h">海外仓库容占用 <span class="sub">已用 / 可用</span></div>
        <Chart :option="optStock" :height="chartH" />
      </div>
    </div>

    <div class="caliber muted">{{ caliber }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../../utils/http'
import Chart from '../../components/Chart.vue'

const d = ref({ kpi: {}, daily: {}, countryDist: [], routeTime: [], rateTrend: [], returnReasons: [], stockLevel: [] })
const caliber = ref('')
const chartH = 214

const C = ['#12334F', '#2C6E8F', '#D9822B', '#8FA3B0', '#C9CFD4']
const AXIS = {
  axisLine: { lineStyle: { color: '#E3E6E8' } },
  axisTick: { show: false },
  axisLabel: { color: '#98A2AB', fontSize: 10 },
  splitLine: { lineStyle: { color: '#F0F2F4' } }
}
const base = {
  grid: { left: 38, right: 14, top: 18, bottom: 24 },
  tooltip: { trigger: 'axis', textStyle: { fontSize: 11 } },
  textStyle: { fontFamily: '-apple-system, PingFang SC, Microsoft YaHei, sans-serif' }
}

const kpis = computed(() => {
  const k = d.value.kpi || {}
  return [
    { key: 'sku', label: '在售 SKU', value: k.onSaleSku ?? '-', unit: '个', hint: '上架且库存正常的商品' },
    { key: 'decl', label: '待申报报关单', value: k.pendingDecl ?? '-', unit: '单', hint: '待报关处理', accent: true },
    { key: 'stuck', label: '清关滞留', value: k.clearingStuck ?? '-', unit: '单', hint: '超 48 小时未放行', accent: true },
    { key: 'clear', label: '平均清关时长', value: k.avgClearDays ?? '-', unit: '天', hint: '放行 - 申报' },
    { key: 'deliver', label: '平均妥投天数', value: k.avgDeliveryDays ?? '-', unit: '天', hint: '签收 - 下单' },
    { key: 'return', label: '退件率', value: k.returnRate ?? '-', unit: '%', hint: '近 90 天退件 / 订单' },
    { key: 'rate', label: '汇率调整次数', value: k.rateAdjust ?? '-', unit: '次', hint: '近 30 天生效记录' },
    { key: 'turn', label: '库存周转天数', value: k.turnoverDays ?? '-', unit: '天', hint: '在库 / 日均出库' }
  ]
})

const optDaily = computed(() => {
  const dd = d.value.daily || {}
  return {
    ...base,
    xAxis: { type: 'category', data: dd.dates || [], ...AXIS, axisLabel: { color: '#98A2AB', fontSize: 9, interval: 4 } },
    yAxis: { type: 'value', ...AXIS },
    series: [{
      type: 'line', smooth: true, showSymbol: false, data: dd.counts || [],
      lineStyle: { width: 2, color: C[0] },
      areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(18,51,79,.22)' }, { offset: 1, color: 'rgba(18,51,79,0)' }] } }
    }]
  }
})

const optCountry = computed(() => ({
  ...base,
  tooltip: { trigger: 'item', textStyle: { fontSize: 11 } },
  legend: { bottom: 0, itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 10, color: '#5B6770' } },
  series: [{
    type: 'pie', radius: ['42%', '66%'], center: ['50%', '44%'],
    itemStyle: { borderColor: '#fff', borderWidth: 2 },
    label: { fontSize: 10, color: '#5B6770', formatter: '{b} {d}%' },
    labelLine: { length: 6, length2: 6 },
    data: (d.value.countryDist || []).map((x, i) => ({ ...x, itemStyle: { color: C[i % C.length] } }))
  }]
}))

const optRoute = computed(() => {
  const rows = d.value.routeTime || []
  return {
    ...base,
    grid: { left: 74, right: 16, top: 26, bottom: 20 },
    legend: { top: 0, right: 0, itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 10, color: '#5B6770' } },
    xAxis: { type: 'value', ...AXIS },
    yAxis: { type: 'category', data: rows.map((r) => r.route), ...AXIS, axisLabel: { color: '#5B6770', fontSize: 9.5 } },
    series: [
      { name: '标准', type: 'bar', data: rows.map((r) => r.standard), barWidth: 5, itemStyle: { color: '#C9CFD4', borderRadius: 2 } },
      { name: 'p90', type: 'bar', data: rows.map((r) => r.p90), barWidth: 5, itemStyle: { color: '#D9822B', borderRadius: 2 } },
      { name: 'p50', type: 'bar', data: rows.map((r) => r.p50), barWidth: 5, itemStyle: { color: '#2C6E8F', borderRadius: 2 } }
    ]
  }
})

const optRate = computed(() => {
  const rows = d.value.rateTrend || []
  return {
    ...base,
    xAxis: { type: 'category', data: rows.map((r) => r.date), ...AXIS, axisLabel: { color: '#98A2AB', fontSize: 9, interval: 4 } },
    yAxis: { type: 'value', scale: true, ...AXIS },
    series: [{
      type: 'line', data: rows.map((r) => r.mid), showSymbol: false, smooth: true,
      lineStyle: { width: 2, color: C[1] },
      areaStyle: { color: 'rgba(44,110,143,.12)' }
    }]
  }
})

const optReturn = computed(() => {
  const rows = d.value.returnReasons || []
  return {
    ...base,
    grid: { left: 72, right: 20, top: 12, bottom: 12 },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, textStyle: { fontSize: 11 } },
    xAxis: { type: 'value', ...AXIS, axisLabel: { show: false }, splitLine: { show: false } },
    yAxis: { type: 'category', data: rows.map((r) => r.name), ...AXIS, axisLabel: { color: '#5B6770', fontSize: 10 } },
    series: [{
      type: 'bar', data: rows.map((r) => r.value), barWidth: 13,
      itemStyle: { color: C[2], borderRadius: [0, 3, 3, 0] },
      label: { show: true, position: 'right', fontSize: 10, color: '#5B6770' }
    }]
  }
})

const optStock = computed(() => {
  const rows = d.value.stockLevel || []
  return {
    ...base,
    grid: { left: 84, right: 42, top: 12, bottom: 12 },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, textStyle: { fontSize: 11 } },
    xAxis: { type: 'value', max: 100, ...AXIS, axisLabel: { show: false }, splitLine: { show: false } },
    yAxis: { type: 'category', data: rows.map((r) => r.name), ...AXIS, axisLabel: { color: '#5B6770', fontSize: 9.5 } },
    series: [{
      type: 'bar', data: rows.map((r) => ({ value: r.rate, used: r.used, available: r.available })),
      barWidth: 12,
      itemStyle: { color: C[0], borderRadius: [0, 3, 3, 0] },
      label: { show: true, position: 'right', fontSize: 10, color: '#5B6770', formatter: '{c}%' }
    }]
  }
})

onMounted(async () => {
  try {
    const data = await http.get('/stat/dashboard')
    d.value = data
    caliber.value = data.caliber || ''
  } catch (e) {
    /* 已提示 */
  }
})
</script>

<style scoped>
.dash { display: flex; flex-direction: column; gap: 10px; }
.kpis { display: grid; grid-template-columns: repeat(8, 1fr); gap: 8px; }
.kpis .kpi { padding: 8px 10px; }
.kpis .kpi .v { font-size: 21px; }
.kpis .kpi .k { font-size: 11.5px; white-space: nowrap; }
.kpis .kpi .h { font-size: 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.kpi.accent { border-left: 3px solid #d9822b; }
.kpi.accent .v { color: #b96a17; }
.grid6 { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; }
.grid6 .card { padding: 10px 12px 6px; }
.grid6 .sec-h { margin-bottom: 2px; font-size: 13px; }
.caliber { font-size: 11px; text-align: right; }
</style>
