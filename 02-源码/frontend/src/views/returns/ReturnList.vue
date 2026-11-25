<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="q.status" placeholder="处理状态" clearable>
          <el-option v-for="st in ['待确认', '退回中', '已入仓', '已重发', '已销毁']" :key="st" :label="st" :value="st" />
        </el-select>
        <el-select v-model="q.reason" placeholder="退件原因" clearable>
          <el-option v-for="r in REASONS" :key="r" :label="r" :value="r" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.status = ''; q.reason = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">发起退件</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">退件处理 <span class="sub">共 {{ total }} 单；入仓数量不符需说明并冻结复核</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="returnNo" label="退件单号" min-width="132" />
        <el-table-column label="订单号" min-width="132">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="$router.push('/order/' + row.orderId)">{{ row.orderNo }}</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="returnReason" label="退件原因" width="110" />
        <el-table-column prop="warehouseName" label="退货仓" min-width="112" />
        <el-table-column label="退件数量" width="94" align="right">
          <template #default="{ row }">{{ row.returnQty }}</template>
        </el-table-column>
        <el-table-column label="退件运费" min-width="104" align="right">
          <template #default="{ row }">{{ money(row.returnFreight) }}</template>
        </el-table-column>
        <el-table-column prop="freightBearer" label="运费承担" width="96" align="center" />
        <el-table-column label="状态" width="94" align="center">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="处理说明" min-width="200">
          <template #default="{ row }">
            <span :class="row.handleDesc ? '' : 'muted'">{{ row.handleDesc || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="row.status === '待确认' || row.status === '退回中'" link type="primary" @click="openConfirm(row)">确认入仓</el-button>
            <el-button v-if="row.status === '已入仓'" link type="primary" @click="openHandle(row)">处理</el-button>
            <span v-if="row.status === '已重发' || row.status === '已销毁'" class="muted" style="font-size: 12px">已完结</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <!-- 发起退件 -->
    <el-dialog v-model="dlg" title="发起退件" width="500px" destroy-on-close>
      <el-form :model="form" label-width="100px">
        <el-form-item label="订单号" required><el-input v-model="form.orderNo" placeholder="如 KJ2611013892" /></el-form-item>
        <el-form-item label="退件原因" required>
          <el-select v-model="form.returnReason" style="width: 100%">
            <el-option v-for="r in REASONS" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="退货仓" required>
          <el-select v-model="form.returnWarehouseId" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.name" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="退件数量" required>
          <el-input-number v-model="form.returnQty" :min="1" style="width: 100%" />
        </el-form-item>
        <el-form-item label="退件运费">
          <el-input-number v-model="form.returnFreight" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="运费承担">
          <el-select v-model="form.freightBearer" style="width: 100%">
            <el-option label="商家" value="商家" />
            <el-option label="买家" value="买家" />
            <el-option label="平台" value="平台" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交</el-button>
      </template>
    </el-dialog>

    <!-- 确认入仓 -->
    <el-dialog v-model="cDlg" title="确认退件入仓" width="460px" destroy-on-close>
      <el-form :model="cfm" label-width="96px">
        <el-form-item label="退件单号"><el-input :model-value="cfm.returnNo" disabled /></el-form-item>
        <el-form-item label="应退数量"><el-input :model-value="String(cfm.returnQty)" disabled /></el-form-item>
        <el-form-item label="实收数量" required><el-input-number v-model="cfm.actualQty" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="处理说明">
          <el-input v-model="cfm.handleDesc" type="textarea" :rows="2" placeholder="数量不符时必须说明差异原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cDlg = false">取消</el-button>
        <el-button type="primary" @click="submitConfirm">确认入仓</el-button>
      </template>
    </el-dialog>

    <!-- 处理 -->
    <el-dialog v-model="hDlg" title="退件处理" width="460px" destroy-on-close>
      <el-form :model="hdl" label-width="96px">
        <el-form-item label="处理方式" required>
          <el-radio-group v-model="hdl.action">
            <el-radio value="RESHELF">重新上架</el-radio>
            <el-radio value="DESTROY">销毁</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="处理说明">
          <el-input v-model="hdl.handleDesc" type="textarea" :rows="2" placeholder="如：包装完好可二次销售 / 商品破损无法销售" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="hDlg = false">取消</el-button>
        <el-button type="primary" @click="submitHandle">提交</el-button>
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

const REASONS = ['地址不详', '清关失败', '买家拒收', '超时未清关', '商品破损']
const rows = ref([])
const total = ref(0)
const warehouses = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const cDlg = ref(false)
const hDlg = ref(false)
const q = reactive({ page: 1, size: 10, status: '', reason: '' })
const form = reactive({ orderNo: '', returnReason: '地址不详', returnWarehouseId: null, returnQty: 1, returnFreight: 0, freightBearer: '商家' })
const cfm = reactive({ id: null, returnNo: '', returnQty: 0, actualQty: 0, handleDesc: '' })
const hdl = reactive({ id: null, action: 'RESHELF', handleDesc: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.status) params.status = q.status
    if (q.reason) params.reason = q.reason
    const data = await http.get('/return-package/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { orderNo: '', returnReason: '地址不详', returnWarehouseId: (warehouses.value[0] || {}).id || null, returnQty: 1, returnFreight: 0, freightBearer: '商家' })
  dlg.value = true
}

async function submit() {
  if (!form.orderNo) return ElMessage.warning('请填写订单号')
  if (!form.returnWarehouseId) return ElMessage.warning('请选择退货仓')
  saving.value = true
  try {
    const page = await http.get('/cross-order/page', { params: { page: 1, size: 1, keyword: form.orderNo } })
    const hit = (page.records || [])[0]
    if (!hit) return ElMessage.error('未找到该订单号')
    await http.post('/return-package', { ...form, orderId: hit.id })
    ElMessage.success('退件单已创建')
    dlg.value = false
    load(1)
  } finally {
    saving.value = false
  }
}

function openConfirm(row) {
  Object.assign(cfm, { id: row.id, returnNo: row.returnNo, returnQty: row.returnQty, actualQty: row.returnQty, handleDesc: '' })
  cDlg.value = true
}

async function submitConfirm() {
  await http.post('/return-package/' + cfm.id + '/confirm', { actualQty: cfm.actualQty, handleDesc: cfm.handleDesc })
  ElMessage.success('已确认入仓')
  cDlg.value = false
  load()
}

function openHandle(row) {
  Object.assign(hdl, { id: row.id, action: 'RESHELF', handleDesc: '' })
  hDlg.value = true
}

async function submitHandle() {
  await http.post('/return-package/' + hdl.id + '/handle', { action: hdl.action, handleDesc: hdl.handleDesc })
  ElMessage.success('处理完成')
  hDlg.value = false
  load()
}

onMounted(async () => {
  try { warehouses.value = await http.get('/oversea-warehouse/options') } catch (e) { warehouses.value = [] }
  load()
})
</script>
