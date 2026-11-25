<template>
  <div class="page">
    <div class="grid2u">
      <div class="card">
        <div class="sec-h">汇率中间价走势 <span class="sub">USD/CNY · 近 6 个月</span></div>
        <Chart :option="optTrend" :height="212" />
      </div>
      <div class="card">
        <div class="sec-h">当前生效汇率</div>
        <div v-if="current" class="cur">
          <div class="cur-pair">{{ current.currencyPair }}</div>
          <div class="cur-mid">{{ current.midRate }}</div>
          <div class="cur-row">
            <span>买入 <b>{{ current.buyRate }}</b></span>
            <span>卖出 <b>{{ current.sellRate }}</b></span>
          </div>
          <div class="muted" style="font-size: 11.5px; margin-top: 8px">
            生效 {{ fmtTime(current.effectTime) }} · 维护人 {{ current.maintainer }}
          </div>
          <div class="cur-reason">{{ current.changeReason }}</div>
        </div>
        <div v-else class="muted">暂无生效汇率</div>
      </div>
    </div>

    <div class="card">
      <div class="filters">
        <el-select v-model="q.pair" placeholder="货币对" clearable>
          <el-option v-for="p in pairs" :key="p" :label="p" :value="p" />
        </el-select>
        <el-select v-model="q.status" placeholder="状态" clearable>
          <el-option label="生效" :value="1" />
          <el-option label="失效" :value="0" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.pair = ''; q.status = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openDlg">维护汇率</el-button>
      </div>
      <div class="sec-h" style="margin-top: 12px">汇率记录 <span class="sub">共 {{ total }} 条；同币种同时只能有一条生效</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="rateNo" label="汇率编号" min-width="128" />
        <el-table-column prop="currencyPair" label="货币对" width="112" />
        <el-table-column label="中间价" min-width="100" align="right">
          <template #default="{ row }"><span class="num-strong">{{ row.midRate }}</span></template>
        </el-table-column>
        <el-table-column label="买入价" min-width="96" align="right">
          <template #default="{ row }">{{ row.buyRate }}</template>
        </el-table-column>
        <el-table-column label="卖出价" min-width="96" align="right">
          <template #default="{ row }">{{ row.sellRate }}</template>
        </el-table-column>
        <el-table-column label="生效时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.effectTime) }}</template>
        </el-table-column>
        <el-table-column prop="maintainer" label="维护人" width="92" />
        <el-table-column label="变更原因" min-width="220">
          <template #default="{ row }">{{ row.changeReason }}</template>
        </el-table-column>
        <el-table-column label="状态" width="86" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status === 1 ? '生效' : '失效'" :override="row.status === 1 ? 'ok' : 'n'" />
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="维护汇率" width="500px" destroy-on-close>
      <el-form :model="form" label-width="100px">
        <el-form-item label="货币对" required>
          <el-select v-model="form.currencyPair" style="width: 100%">
            <el-option v-for="p in pairs" :key="p" :label="p" :value="p" />
          </el-select>
        </el-form-item>
        <el-form-item label="中间价" required>
          <el-input-number v-model="form.midRate" :min="0.0001" :precision="4" :step="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="买入价" required>
          <el-input-number v-model="form.buyRate" :min="0.0001" :precision="4" :step="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="卖出价" required>
          <el-input-number v-model="form.sellRate" :min="0.0001" :precision="4" :step="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="生效时间" required>
          <el-date-picker v-model="form.effectTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="变更原因" required>
          <el-input v-model="form.changeReason" type="textarea" :rows="2" placeholder="5-200 字，如：欧元区通胀数据公布，汇率回落" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'
import Chart from '../../components/Chart.vue'
import StatusTag from '../../components/StatusTag.vue'

const pairs = ['USD/CNY', 'EUR/CNY', 'GBP/CNY', 'JPY/CNY', 'AUD/CNY']
const rows = ref([])
const total = ref(0)
const current = ref(null)
const trend = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const q = reactive({ page: 1, size: 10, pair: '', status: '' })
const form = reactive({
  currencyPair: 'USD/CNY', midRate: 7.2, buyRate: 7.19, sellRate: 7.21,
  effectTime: '', changeReason: ''
})

const optTrend = computed(() => ({
  grid: { left: 44, right: 16, top: 16, bottom: 26 },
  tooltip: { trigger: 'axis', textStyle: { fontSize: 11 } },
  xAxis: {
    type: 'category', data: trend.value.map((t) => t.date),
    axisLine: { lineStyle: { color: '#E3E6E8' } }, axisTick: { show: false },
    axisLabel: { color: '#98A2AB', fontSize: 10, interval: 5 }
  },
  yAxis: {
    type: 'value', scale: true,
    axisLine: { show: false }, axisTick: { show: false },
    axisLabel: { color: '#98A2AB', fontSize: 10 },
    splitLine: { lineStyle: { color: '#F0F2F4' } }
  },
  series: [{
    type: 'line', data: trend.value.map((t) => t.mid), smooth: true, showSymbol: false,
    lineStyle: { width: 2, color: '#2C6E8F' },
    areaStyle: { color: 'rgba(44,110,143,.12)' }
  }]
}))

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.pair) params.pair = q.pair
    if (q.status !== '') params.status = q.status
    const data = await http.get('/exchange-rate/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
    current.value = rows.value.find((r) => r.status === 1) || rows.value[0] || null
  } finally {
    loading.value = false
  }
}

async function loadTrend() {
  trend.value = await http.get('/exchange-rate/trend', { params: { pair: 'USD/CNY' } })
}

function openDlg() {
  const now = new Date()
  const iso = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0') + '-' +
    String(now.getDate()).padStart(2, '0') + 'T09:00:00'
  Object.assign(form, { currencyPair: 'USD/CNY', midRate: 7.2, buyRate: 7.19, sellRate: 7.21, effectTime: iso, changeReason: '' })
  dlg.value = true
}

async function submit() {
  if (!form.changeReason || form.changeReason.trim().length < 5) return ElMessage.warning('变更原因需 5 字以上')
  if (!form.effectTime) return ElMessage.warning('请选择生效时间')
  saving.value = true
  try {
    try {
      await http.post('/exchange-rate', { ...form })
    } catch (e) {
      // 单日调整超过 3%：后端要求二次确认，确认后带 force 重提（需求 5.4）
      if (String(e && e.message ? e.message : '').indexOf('二次确认') >= 0) {
        try {
          await ElMessageBox.confirm('本次调整幅度超过 3%，是否确认提交？调整前后值会写入操作日志。', '二次确认', { type: 'warning' })
        } catch (c) {
          return
        }
        await http.post('/exchange-rate', { ...form, force: true })
      } else {
        return
      }
    }
    ElMessage.success('汇率已维护，历史版本自动失效')
    dlg.value = false
    load(1)
    loadTrend()
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  load()
  loadTrend()
})
</script>

<style scoped>
.cur { display: flex; flex-direction: column; gap: 4px; }
.cur-pair { font-size: 12px; color: #5b6770; letter-spacing: 1px; }
.cur-mid { font-size: 38px; font-weight: 700; color: #12334f; line-height: 1.1; font-variant-numeric: tabular-nums; }
.cur-row { display: flex; gap: 22px; font-size: 12px; color: #5b6770; }
.cur-row b { color: #1f2933; font-variant-numeric: tabular-nums; }
.cur-reason {
  margin-top: 6px; font-size: 11.5px; color: #5b6770; background: #f7f9fa;
  border-left: 2px solid #d9822b; padding: 5px 8px; line-height: 1.6;
}
</style>
