<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="订单号 / 买家" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.status" placeholder="订单状态" clearable>
          <el-option v-for="st in STATUS" :key="st" :label="st" :value="st" />
        </el-select>
        <el-select v-model="q.destCountry" placeholder="目的国" clearable>
          <el-option v-for="c in COUNTRIES" :key="c" :label="c" :value="c" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">新建订单</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">跨境订单 <span class="sub">共 {{ total }} 单；结算金额 =（货值 + 运费）× 锁定汇率</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="orderNo" label="订单号" min-width="136" />
        <el-table-column prop="buyerName" label="买家" min-width="118" />
        <el-table-column prop="destCountry" label="目的国" width="82" align="center" />
        <el-table-column prop="currency" label="币种" width="72" align="center" />
        <el-table-column label="货值" min-width="96" align="right">
          <template #default="{ row }">{{ money(row.goodsAmount, '') }}</template>
        </el-table-column>
        <el-table-column label="运费" min-width="86" align="right">
          <template #default="{ row }">{{ money(row.freight, '') }}</template>
        </el-table-column>
        <el-table-column label="锁定汇率" min-width="96" align="right">
          <template #default="{ row }"><span class="mono">{{ row.exchangeRate }}</span></template>
        </el-table-column>
        <el-table-column label="结算金额" min-width="112" align="right">
          <template #default="{ row }"><span class="num-strong">{{ money(row.settlementCny) }}</span></template>
        </el-table-column>
        <el-table-column prop="warehouseName" label="发货仓" min-width="112" />
        <el-table-column prop="shipType" label="物流方式" width="92" align="center" />
        <el-table-column label="状态" width="92" align="center">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="下单时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="132" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push('/order/' + row.id)">详情</el-button>
            <el-button v-if="row.status === '待审核'" link type="primary" @click="openAudit(row)">审核</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <!-- 新建订单 -->
    <el-dialog v-model="dlg" title="新建跨境订单" width="520px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-form-item label="目的国家" required>
          <el-select v-model="form.destCountry" style="width: 100%">
            <el-option v-for="c in COUNTRIES" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="结算币种" required>
          <el-select v-model="form.currency" style="width: 100%">
            <el-option v-for="c in ['USD', 'EUR', 'GBP', 'JPY', 'AUD']" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="货值" required>
          <el-input-number v-model="form.goodsAmount" :min="0.01" :precision="2" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="运费">
          <el-input-number v-model="form.freight" :min="0" :precision="2" :step="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="物流方式">
          <el-select v-model="form.shipType" style="width: 100%">
            <el-option label="空运" value="空运" />
            <el-option label="海运" value="海运" />
            <el-option label="铁运" value="铁运" />
          </el-select>
        </el-form-item>
        <div class="muted" style="font-size: 12px; padding-left: 96px">下单后按最新生效汇率锁定结算金额，状态为「待审核」。</div>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交订单</el-button>
      </template>
    </el-dialog>

    <!-- 订单审核 -->
    <el-dialog v-model="auditDlg" title="订单审核" width="520px" destroy-on-close>
      <el-form :model="audit" label-width="96px">
        <el-form-item label="订单号"><el-input :model-value="audit.orderNo" disabled /></el-form-item>
        <el-form-item label="审核结果" required>
          <el-radio-group v-model="audit.targetStatus">
            <el-radio value="待报关">通过并转待报关</el-radio>
            <el-radio value="已退件">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <template v-if="audit.targetStatus === '待报关'">
          <el-form-item label="发货仓" required>
            <el-select v-model="audit.warehouseId" style="width: 100%">
              <el-option v-for="w in warehouses" :key="w.id" :label="w.name + '（' + w.countryCode + '）'" :value="w.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="物流方式">
            <el-select v-model="audit.shipType" style="width: 100%">
              <el-option label="空运" value="空运" />
              <el-option label="海运" value="海运" />
              <el-option label="铁运" value="铁运" />
            </el-select>
          </el-form-item>
        </template>
        <el-form-item label="驳回原因" :required="audit.targetStatus === '已退件'">
          <el-input v-model="audit.reason" type="textarea" :rows="2" placeholder="驳回必须填写原因，5 字以上" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditDlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitAudit">提交审核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const STATUS = ['待审核', '待报关', '清关中', '运输中', '已签收', '已退件']
const COUNTRIES = ['US', 'DE', 'GB', 'JP', 'AU']

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const auditDlg = ref(false)
const warehouses = ref([])
const q = reactive({ page: 1, size: 10, keyword: '', status: '', destCountry: '' })
const form = reactive({ destCountry: 'US', currency: 'USD', goodsAmount: 100, freight: 10, shipType: '空运' })
const audit = reactive({ id: null, orderNo: '', targetStatus: '待报关', warehouseId: null, shipType: '空运', reason: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.status) params.status = q.status
    if (q.destCountry) params.destCountry = q.destCountry
    const data = await http.get('/cross-order/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function reset() {
  q.keyword = ''
  q.status = ''
  q.destCountry = ''
  load(1)
}

function openCreate() {
  Object.assign(form, { destCountry: 'US', currency: 'USD', goodsAmount: 100, freight: 10, shipType: '空运' })
  dlg.value = true
}

async function submit() {
  saving.value = true
  try {
    await http.post('/cross-order', { ...form })
    ElMessage.success('订单已创建，等待审核')
    dlg.value = false
    load(1)
  } finally {
    saving.value = false
  }
}

function openAudit(row) {
  audit.id = row.id
  audit.orderNo = row.orderNo
  audit.targetStatus = '待报关'
  audit.warehouseId = row.warehouseId || null
  audit.shipType = row.shipType || '空运'
  audit.reason = ''
  auditDlg.value = true
}

async function submitAudit() {
  if (audit.targetStatus === '待报关' && !audit.warehouseId) return ElMessage.warning('请选择发货海外仓')
  if (audit.targetStatus === '已退件' && (!audit.reason || audit.reason.trim().length < 5)) {
    return ElMessage.warning('驳回原因需 5 字以上')
  }
  saving.value = true
  try {
    await http.post('/cross-order/' + audit.id + '/audit', {
      warehouseId: audit.warehouseId, shipType: audit.shipType,
      targetStatus: audit.targetStatus, reason: audit.reason
    })
    ElMessage.success('审核完成')
    auditDlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    warehouses.value = await http.get('/oversea-warehouse/options')
  } catch (e) { warehouses.value = [] }
  load()
})
</script>
