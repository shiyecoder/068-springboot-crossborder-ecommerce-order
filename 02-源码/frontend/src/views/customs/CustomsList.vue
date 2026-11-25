<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="q.status" placeholder="报关状态" clearable>
          <el-option v-for="st in ['待申报', '已申报', '查验中', '已放行', '已退单']" :key="st" :label="st" :value="st" />
        </el-select>
        <el-select v-model="q.declType" placeholder="报关类型" clearable>
          <el-option label="出口报关" value="出口报关" />
          <el-option label="进口报关" value="进口报关" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.status = ''; q.declType = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">新建报关单</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">报关单 <span class="sub">共 {{ total }} 单；申报价值偏差超 10% 需核查</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="declNo" label="报关单号" min-width="132" />
        <el-table-column label="关联订单" min-width="136">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="$router.push('/order/' + row.orderId)">{{ row.orderNo }}</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="declType" label="类型" width="98" align="center" />
        <el-table-column label="申报价值" min-width="100" align="right">
          <template #default="{ row }">{{ money(row.declareValue, '') }}</template>
        </el-table-column>
        <el-table-column prop="currency" label="币种" width="72" align="center" />
        <el-table-column label="关税" min-width="96" align="right">
          <template #default="{ row }">{{ money(row.dutyAmount) }}</template>
        </el-table-column>
        <el-table-column prop="brokerName" label="报关行" min-width="116" />
        <el-table-column label="状态" width="94" align="center">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="放行时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.releaseTime) }}</template>
        </el-table-column>
        <el-table-column label="异常说明" min-width="160">
          <template #default="{ row }">
            <span :class="row.exceptionDesc ? 'exc' : 'muted'">{{ row.exceptionDesc || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="196" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push('/customs/' + row.id)">详情</el-button>
            <el-button v-if="row.status === '待申报'" link type="primary" @click="doDeclare(row)">申报</el-button>
            <el-button v-if="row.status === '已申报' || row.status === '查验中'" link type="success" @click="openRelease(row)">放行</el-button>
            <el-button v-if="row.status !== '已放行'" link type="danger" @click="doVoid(row)">作废</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="新建报关单" width="510px" destroy-on-close>
      <el-form :model="form" label-width="100px">
        <el-form-item label="订单号" required>
          <el-input v-model="form.orderNo" placeholder="输入订单号，如 KJ2611013892" />
        </el-form-item>
        <el-form-item label="报关类型">
          <el-select v-model="form.declType" style="width: 100%">
            <el-option label="出口报关" value="出口报关" />
            <el-option label="进口报关" value="进口报关" />
          </el-select>
        </el-form-item>
        <el-form-item label="申报价值" required>
          <el-input-number v-model="form.declareValue" :min="0.01" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="币种">
          <el-select v-model="form.currency" style="width: 100%">
            <el-option v-for="c in ['USD', 'EUR', 'GBP', 'JPY', 'AUD']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="报关行" required>
          <el-select v-model="form.brokerName" style="width: 100%">
            <el-option v-for="b in brokers" :key="b.value" :label="b.label" :value="b.label" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="relDlg" title="报关放行" width="440px" destroy-on-close>
      <el-form label-width="96px">
        <el-form-item label="放行时间">
          <el-date-picker v-model="releaseTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="默认当前时间" style="width: 100%" />
        </el-form-item>
        <div class="muted" style="font-size: 12px; padding-left: 96px">放行后订单状态自动流转为「清关中 → 运输中」。</div>
      </el-form>
      <template #footer>
        <el-button @click="relDlg = false">取消</el-button>
        <el-button type="primary" @click="submitRelease">确认放行</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const relDlg = ref(false)
const releaseTime = ref('')
const brokers = ref([])
const q = reactive({ page: 1, size: 10, status: '', declType: '' })
const form = reactive({ orderNo: '', declType: '出口报关', declareValue: 100, currency: 'USD', brokerName: '' })
let relId = null

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.status) params.status = q.status
    if (q.declType) params.declType = q.declType
    const data = await http.get('/customs-declaration/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { orderNo: '', declType: '出口报关', declareValue: 100, currency: 'USD', brokerName: (brokers.value[0] || {}).label || '' })
  dlg.value = true
}

async function submit() {
  if (!form.orderNo) return ElMessage.warning('请填写关联订单号')
  saving.value = true
  try {
    // 后端按订单号定位订单：先查订单拿到 id
    const page = await http.get('/cross-order/page', { params: { page: 1, size: 1, keyword: form.orderNo } })
    const hit = (page.records || [])[0]
    if (!hit) {
      ElMessage.error('未找到该订单号')
      return
    }
    await http.post('/customs-declaration', {
      orderId: hit.id, declType: form.declType, declareValue: form.declareValue,
      currency: form.currency, brokerName: form.brokerName
    })
    ElMessage.success('报关单已创建')
    dlg.value = false
    load(1)
  } finally {
    saving.value = false
  }
}

async function doDeclare(row) {
  try {
    await ElMessageBox.confirm('确认提交申报「' + row.declNo + '」？提交后状态变为已申报。', '申报确认', { type: 'warning' })
  } catch (e) { return }
  await http.post('/customs-declaration/' + row.id + '/declare')
  ElMessage.success('已申报')
  load()
}

function openRelease(row) {
  relId = row.id
  releaseTime.value = ''
  relDlg.value = true
}

async function submitRelease() {
  await http.post('/customs-declaration/' + relId + '/release', { releaseTime: releaseTime.value || null })
  ElMessage.success('已放行')
  relDlg.value = false
  load()
}

async function doVoid(row) {
  let reason = ''
  try {
    const r = await ElMessageBox.prompt('作废需填写原因（5 字以上）', '作废报关单', {
      inputPlaceholder: '如：申报要素有误，需重新申报',
      inputValidator: (v) => (v && v.trim().length >= 5) || '原因需 5 字以上'
    })
    reason = r.value
  } catch (e) { return }
  await http.post('/customs-declaration/' + row.id + '/void', { reason })
  ElMessage.success('已作废')
  load()
}

onMounted(async () => {
  try {
    const dicts = await http.get('/meta/dicts')
    brokers.value = dicts.broker || []
  } catch (e) { brokers.value = [] }
  load()
})
</script>

<style scoped>
.exc { color: #b02a37; font-size: 12px; }
</style>
