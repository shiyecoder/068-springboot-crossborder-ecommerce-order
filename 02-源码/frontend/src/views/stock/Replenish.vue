<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="q.status" placeholder="申请状态" clearable>
          <el-option v-for="st in ['待审核发货', '已发出', '已到仓', '差异待处理']" :key="st" :label="st" :value="st" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.status = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <span class="muted" style="font-size: 12px">到仓数量与申请数量不一致时必须填写差异原因</span>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">补货申请 <span class="sub">共 {{ total }} 条</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="applyNo" label="申请单号" min-width="130" />
        <el-table-column prop="warehouseName" label="目的海外仓" min-width="126" />
        <el-table-column prop="skuName" label="补货商品" min-width="180" />
        <el-table-column label="申请数量" width="96" align="right">
          <template #default="{ row }"><span class="mono num-strong">{{ row.qty }}</span></template>
        </el-table-column>
        <el-table-column label="实际到仓" width="96" align="right">
          <template #default="{ row }">
            <span class="mono" :class="row.actualQty != null && row.actualQty !== row.qty ? 'diff' : ''">
              {{ row.actualQty == null ? '-' : row.actualQty }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="shipType" label="运输方式" width="96" align="center" />
        <el-table-column label="期望到仓" min-width="112">
          <template #default="{ row }">{{ row.expectDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }"><StatusTag :value="row.status" /></template>
        </el-table-column>
        <el-table-column prop="applyName" label="申请人" width="90" />
        <el-table-column label="申请时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="差异原因" min-width="180">
          <template #default="{ row }">
            <span :class="row.diffReason ? '' : 'muted'">{{ row.diffReason || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="106" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="row.status === '已发出'" link type="primary" @click="openArrive(row)">确认到仓</el-button>
            <span v-else class="muted" style="font-size: 12px">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="确认到仓" width="460px" destroy-on-close>
      <el-form :model="form" label-width="92px">
        <el-form-item label="申请单号"><el-input :model-value="form.applyNo" disabled /></el-form-item>
        <el-form-item label="申请数量"><el-input :model-value="String(form.qty)" disabled /></el-form-item>
        <el-form-item label="实际到仓" required>
          <el-input-number v-model="form.actualQty" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="差异原因" :required="form.actualQty !== form.qty">
          <el-input v-model="form.reason" type="textarea" :rows="2" placeholder="数量不一致时必须填写，5 字以上" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">确认到仓</el-button>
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

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const q = reactive({ page: 1, size: 10, status: '' })
const form = reactive({ id: null, applyNo: '', qty: 0, actualQty: 0, reason: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.status) params.status = q.status
    const data = await http.get('/replenish/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function openArrive(row) {
  form.id = row.id
  form.applyNo = row.applyNo
  form.qty = row.qty
  form.actualQty = row.qty
  form.reason = ''
  dlg.value = true
}

async function submit() {
  if (form.actualQty !== form.qty && (!form.reason || form.reason.trim().length < 5)) {
    return ElMessage.warning('数量不一致时差异原因需 5 字以上')
  }
  saving.value = true
  try {
    await http.post('/replenish/' + form.id + '/arrive', { actualQty: form.actualQty, reason: form.reason })
    ElMessage.success('已确认到仓，库存已更新')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(() => load())
</script>

<style scoped>
.diff { color: #b02a37; font-weight: 700; }
</style>
