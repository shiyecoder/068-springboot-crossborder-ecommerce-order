<template>
  <div class="page">
    <div class="card">
      <div class="sec-h">航线时效报表 <span class="sub">p50 / p90 对比标准时效，超时订单单独统计</span></div>
      <Chart :option="opt" :height="240" />
    </div>

    <div class="card">
      <div class="sec-h">航线明细 <span class="sub">共 {{ rows.length }} 条主干航线</span></div>
      <el-table :data="rows" border stripe>
        <el-table-column prop="route" label="航线代码" min-width="140" />
        <el-table-column label="标准时效" width="110" align="right">
          <template #default="{ row }">{{ row.standard }} 天</template>
        </el-table-column>
        <el-table-column label="p50 中位" width="110" align="right">
          <template #default="{ row }"><span class="num-strong">{{ row.p50 }} 天</span></template>
        </el-table-column>
        <el-table-column label="p90 分位" width="110" align="right">
          <template #default="{ row }">
            <span :class="row.p90 > row.standard ? 'bad' : ''">{{ row.p90 }} 天</span>
          </template>
        </el-table-column>
        <el-table-column label="订单量" width="96" align="right">
          <template #default="{ row }">{{ row.orders }}</template>
        </el-table-column>
        <el-table-column label="超时单量" width="106" align="right">
          <template #default="{ row }">
            <span :class="row.overtime > 0 ? 'bad' : 'muted'">{{ row.overtime }}</span>
          </template>
        </el-table-column>
        <el-table-column label="达成情况" min-width="130">
          <template #default="{ row }">
            <StatusTag :value="row.p90 <= row.standard ? '达标' : '超标准'" :override="row.p90 <= row.standard ? 'ok' : 'warn'" />
          </template>
        </el-table-column>
        <el-table-column label="建议" min-width="240">
          <template #default="{ row }">
            <span class="muted">
              {{ row.p90 > row.standard ? '建议改用 p90 更优的邻近航线，或与承运商重谈时效承诺' : '时效稳定，可维持现有承运商与仓位' }}
            </span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../../utils/http'
import Chart from '../../components/Chart.vue'
import StatusTag from '../../components/StatusTag.vue'

const rows = ref([])
const caliber = ref('')

const opt = computed(() => ({
  grid: { left: 46, right: 20, top: 34, bottom: 30 },
  tooltip: { trigger: 'axis', textStyle: { fontSize: 11 } },
  legend: { top: 0, itemWidth: 9, itemHeight: 9, textStyle: { fontSize: 11, color: '#5B6770' } },
  xAxis: {
    type: 'category', data: rows.value.map((r) => r.route),
    axisLine: { lineStyle: { color: '#E3E6E8' } }, axisTick: { show: false },
    axisLabel: { color: '#5B6770', fontSize: 10, rotate: 18 }
  },
  yAxis: {
    type: 'value', name: '天', nameTextStyle: { color: '#98A2AB', fontSize: 10 },
    axisLine: { show: false }, axisTick: { show: false },
    axisLabel: { color: '#98A2AB', fontSize: 10 },
    splitLine: { lineStyle: { color: '#F0F2F4' } }
  },
  series: [
    { name: '标准时效', type: 'bar', data: rows.value.map((r) => r.standard), barWidth: 13, itemStyle: { color: '#C9CFD4', borderRadius: [3, 3, 0, 0] } },
    { name: 'p90', type: 'bar', data: rows.value.map((r) => r.p90), barWidth: 13, itemStyle: { color: '#D9822B', borderRadius: [3, 3, 0, 0] } },
    { name: 'p50', type: 'line', data: rows.value.map((r) => r.p50), smooth: true, symbolSize: 5, lineStyle: { color: '#2C6E8F', width: 2 }, itemStyle: { color: '#2C6E8F' } }
  ]
}))

onMounted(async () => {
  const d = await http.get('/stat/dashboard')
  rows.value = d.routeTime || []
  caliber.value = d.caliber || ''
})
</script>

<style scoped>
.bad { color: #b02a37; font-weight: 600; }
</style>
