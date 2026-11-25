<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.orderId" placeholder="订单 ID（可选）" clearable style="width: 160px" @keyup.enter="load(1)" />
        <el-select v-model="q.nodeType" placeholder="节点类型" clearable>
          <el-option v-for="n in NODES" :key="n" :label="n" :value="n" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.orderId = ''; q.nodeType = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openDlg">录入节点</el-button>
      </div>
      <div class="std-row">
        <span class="muted">航线标准时效：</span>
        <el-tag v-for="(v, k) in standards" :key="k" size="small" effect="plain" class="std-tag">{{ k }} {{ v }} 天</el-tag>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">物流轨迹 <span class="sub">共 {{ total }} 条；超时节点标红</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="trackNo" label="轨迹编号" min-width="132" />
        <el-table-column label="订单号" min-width="132">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="$router.push('/order/' + row.orderId)">{{ row.orderNo }}</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="routeCode" label="航线" width="120" />
        <el-table-column prop="nodeType" label="节点" width="92" align="center">
          <template #default="{ row }"><StatusTag :value="row.nodeType" override="info" /></template>
        </el-table-column>
        <el-table-column prop="carrier" label="承运商" min-width="106" />
        <el-table-column prop="waybillNo" label="运单号" min-width="126" />
        <el-table-column label="发生时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.happenTime) }}</template>
        </el-table-column>
        <el-table-column label="预计到达" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.etaTime) }}</template>
        </el-table-column>
        <el-table-column label="已用/标准" width="106" align="center">
          <template #default="{ row }">
            <span class="mono" :class="row.overtime ? 'overtime' : ''">{{ row.usedDays }} / {{ row.standardDays }} 天</span>
          </template>
        </el-table-column>
        <el-table-column label="时效" width="86" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.overtime ? '超时' : '正常'" :override="row.overtime ? 'bad' : 'ok'" />
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="录入物流节点" width="500px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-form-item label="订单号" required>
          <el-input v-model="form.orderNo" placeholder="如 KJ2611013892" />
        </el-form-item>
        <el-form-item label="节点类型" required>
          <el-select v-model="form.nodeType" style="width: 100%">
            <el-option v-for="n in NODES" :key="n" :label="n" :value="n" />
          </el-select>
        </el-form-item>
        <el-form-item label="承运商" required>
          <el-select v-model="form.carrier" style="width: 100%">
            <el-option v-for="c in carriers" :key="c.value" :label="c.label" :value="c.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="运单号"><el-input v-model="form.waybillNo" placeholder="选填" /></el-form-item>
        <el-form-item label="发生时间" required>
          <el-date-picker v-model="form.happenTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计到达">
          <el-date-picker v-model="form.etaTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const NODES = ['出库', '揽收', '干线运输', '到达目的国', '清关中', '派送中', '签收']
const rows = ref([])
const total = ref(0)
const standards = ref({})
const carriers = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const q = reactive({ page: 1, size: 10, orderId: '', nodeType: '' })
const form = reactive({ orderNo: '', nodeType: '出库', carrier: '', waybillNo: '', happenTime: '', etaTime: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.orderId) params.orderId = q.orderId
    if (q.nodeType) params.nodeType = q.nodeType
    const data = await http.get('/logistics-track/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openDlg() {
  Object.assign(form, { orderNo: '', nodeType: '出库', carrier: (carriers.value[0] || {}).label || '', waybillNo: '', happenTime: '', etaTime: '' })
  dlg.value = true
}

async function submit() {
  if (!form.orderNo) return ElMessage.warning('请填写订单号')
  if (!form.happenTime) return ElMessage.warning('请选择发生时间')
  saving.value = true
  try {
    const page = await http.get('/cross-order/page', { params: { page: 1, size: 1, keyword: form.orderNo } })
    const hit = (page.records || [])[0]
    if (!hit) return ElMessage.error('未找到该订单号')
    await http.post('/logistics-track', { ...form, orderId: hit.id })
    ElMessage.success('节点已录入')
    dlg.value = false
    load(1)
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  standards.value = await http.get('/logistics-track/standard-days')
  try {
    const dicts = await http.get('/meta/dicts')
    carriers.value = dicts.carrier || []
  } catch (e) { carriers.value = [] }
  load()
})
</script>

<style scoped>
.std-row { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; margin-top: 10px; font-size: 11.5px; }
.std-tag { font-size: 11px; }
.overtime { color: #b02a37; font-weight: 600; }
</style>
