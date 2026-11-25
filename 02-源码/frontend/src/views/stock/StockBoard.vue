<template>
  <div class="page">
    <div class="kpi-row">
      <div class="kpi">
        <div class="k">在库总量</div>
        <div class="v">{{ num(s.onhand) }}<small>件</small></div>
        <div class="h">全部海外仓合计</div>
      </div>
      <div class="kpi">
        <div class="k">锁定库存</div>
        <div class="v">{{ num(s.locked) }}<small>件</small></div>
        <div class="h">已被订单占用</div>
      </div>
      <div class="kpi">
        <div class="k">在途库存</div>
        <div class="v">{{ num(s.transit) }}<small>件</small></div>
        <div class="h">补货已发出未到仓</div>
      </div>
      <div class="kpi" style="border-left: 3px solid #d9822b">
        <div class="k">低库存预警</div>
        <div class="v" style="color: #b96a17">{{ num(s.lowCount) }}<small>项</small></div>
        <div class="h">可用量低于安全库存</div>
      </div>
    </div>

    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="SKU 编号 / 名称" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.warehouseId" placeholder="海外仓" clearable>
          <el-option v-for="w in warehouseOpts" :key="w.id" :label="w.name" :value="w.id" />
        </el-select>
        <el-checkbox v-model="q.lowOnly" @change="load(1)">仅看低库存</el-checkbox>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openReplenish()">发起补货</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">库存明细 <span class="sub">可用 = 在库 - 锁定；低于安全库存标红</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column label="商品" min-width="230">
          <template #default="{ row }">
            <div class="goods">
              <img v-if="row.coverUrl" :src="row.coverUrl" class="thumb" alt="商品主图" />
              <div v-else class="thumb"></div>
              <div>
                <div>{{ row.skuName }}</div>
                <div class="muted" style="font-size: 11.5px">{{ row.skuNo }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="warehouseName" label="海外仓" min-width="126" />
        <el-table-column prop="stockNo" label="库存编号" min-width="120" />
        <el-table-column label="在库" width="86" align="right">
          <template #default="{ row }"><span class="mono">{{ num(row.onhand) }}</span></template>
        </el-table-column>
        <el-table-column label="锁定" width="86" align="right">
          <template #default="{ row }"><span class="mono">{{ num(row.locked) }}</span></template>
        </el-table-column>
        <el-table-column label="在途" width="86" align="right">
          <template #default="{ row }"><span class="mono muted">{{ num(row.transit) }}</span></template>
        </el-table-column>
        <el-table-column label="可用" width="96" align="right">
          <template #default="{ row }">
            <span class="mono" :class="row.available <= row.safeQty ? 'low' : 'num-strong'">{{ num(row.available) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="安全库存" width="96" align="right">
          <template #default="{ row }">{{ num(row.safeQty) }}</template>
        </el-table-column>
        <el-table-column label="库存状态" width="104" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.available <= row.safeQty ? '低库存' : '正常'" :override="row.available <= row.safeQty ? 'warn' : 'ok'" />
          </template>
        </el-table-column>
        <el-table-column label="最近补货" min-width="112">
          <template #default="{ row }">{{ row.lastSupplyDate || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="96" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReplenish(row)">补货</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="发起补货申请" width="470px" destroy-on-close>
      <el-form :model="form" label-width="92px">
        <el-form-item label="商品">
          <el-input :model-value="form.skuName || '请从列表选择'" disabled />
        </el-form-item>
        <el-form-item label="补货数量" required>
          <el-input-number v-model="form.qty" :min="1" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="期望到仓" required>
          <el-date-picker v-model="form.expectDate" type="date" value-format="YYYY-MM-DD" placeholder="选择日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="运输方式">
          <el-select v-model="form.shipType" style="width: 100%">
            <el-option label="空运" value="空运" />
            <el-option label="海运" value="海运" />
            <el-option label="铁运" value="铁运" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="补货原因，如：销量上涨、低于安全库存" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { num } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const s = ref({})
const warehouseOpts = ref([])
const q = reactive({ page: 1, size: 10, keyword: '', warehouseId: '', lowOnly: false })
const form = reactive({ stockId: null, skuName: '', qty: 20, expectDate: '', shipType: '空运', remark: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.warehouseId) params.warehouseId = q.warehouseId
    if (q.lowOnly) params.lowOnly = 1
    const data = await http.get('/warehouse-stock/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
    s.value = await http.get('/warehouse-stock/summary')
  } finally {
    loading.value = false
  }
}

function openReplenish(row) {
  form.stockId = row ? row.id : null
  form.skuName = row ? row.skuName + ' / ' + row.warehouseName : ''
  form.qty = row ? Math.max(10, (row.safeQty || 10) * 2) : 20
  form.expectDate = ''
  form.remark = ''
  dlg.value = true
}

async function submit() {
  if (!form.stockId) return ElMessage.warning('请先在列表中选择要补货的商品')
  if (!form.expectDate) return ElMessage.warning('请选择期望到仓日期')
  saving.value = true
  try {
    await http.post('/warehouse-stock/' + form.stockId + '/replenish', {
      qty: form.qty, expectDate: form.expectDate, shipType: form.shipType, remark: form.remark
    })
    ElMessage.success('补货申请已提交，可在「补货申请」页跟进')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  warehouseOpts.value = await http.get('/oversea-warehouse/options')
  load()
})
</script>

<style scoped>
.goods { display: flex; align-items: center; gap: 9px; }
.low { color: #b02a37; font-weight: 600; }
</style>
