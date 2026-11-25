<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="快照编号 / 订单号" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.level" placeholder="风险等级" clearable>
          <el-option v-for="lv in ['A', 'B', 'C', 'D']" :key="lv" :label="lv + ' 级'" :value="lv" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.keyword = ''; q.level = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <span class="effect">
          累计快照 <b>{{ eff.snapshots ?? '-' }}</b> 条 · 人工修正 <b>{{ eff.corrections ?? '-' }}</b> 条 · 修正率 <b>{{ eff.correctionRate ?? '-' }}%</b>
        </span>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">评分计算留痕 <span class="sub">每次评分保存输入、权重版本与逐项得分，可回溯解释</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="snapshotNo" label="快照编号" min-width="132" />
        <el-table-column label="订单号" min-width="132">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="$router.push('/order/' + row.orderId)">{{ row.orderNo }}</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="ruleVersion" label="规则版本" width="88" align="center" />
        <el-table-column label="汇率" width="72" align="right">
          <template #default="{ row }">{{ row.rateScore }}</template>
        </el-table-column>
        <el-table-column label="航线" width="72" align="right">
          <template #default="{ row }">{{ row.routeScore }}</template>
        </el-table-column>
        <el-table-column label="清关" width="72" align="right">
          <template #default="{ row }">{{ row.clearScore }}</template>
        </el-table-column>
        <el-table-column label="库存" width="72" align="right">
          <template #default="{ row }">{{ row.stockScore }}</template>
        </el-table-column>
        <el-table-column label="退件" width="72" align="right">
          <template #default="{ row }">{{ row.returnScore }}</template>
        </el-table-column>
        <el-table-column label="总分" width="80" align="right">
          <template #default="{ row }"><span class="num-strong">{{ row.totalScore }}</span></template>
        </el-table-column>
        <el-table-column label="等级" width="76" align="center">
          <template #default="{ row }">
            <span class="score-pill" :class="'lv-' + row.level">{{ row.level }}</span>
          </template>
        </el-table-column>
        <el-table-column label="输入快照" min-width="200">
          <template #default="{ row }">
            <span class="json mono">{{ row.inputJson }}</span>
          </template>
        </el-table-column>
        <el-table-column label="评分时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const eff = ref({})
const q = reactive({ page: 1, size: 10, keyword: '', level: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.level) params.level = q.level
    const data = await http.get('/risk/snapshot/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
    eff.value = await http.get('/risk/effect')
  } finally {
    loading.value = false
  }
}

onMounted(() => load())
</script>

<style scoped>
.effect { font-size: 11.5px; color: #5b6770; }
.effect b { color: #12334f; font-variant-numeric: tabular-nums; }
.json {
  font-size: 10.5px; color: #5b6770; display: block; max-width: 300px;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.score-pill.lv-A { background: #eaf4ef; color: #2b7955; }
.score-pill.lv-B { background: #fdf3e6; color: #b96a17; }
.score-pill.lv-C { background: #fdf3e6; color: #b96a17; }
.score-pill.lv-D { background: #fbeced; color: #b02a37; }
</style>
