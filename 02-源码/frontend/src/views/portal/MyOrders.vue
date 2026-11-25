<template>
  <div class="page">
    <div class="card hero">
      <div>
        <div class="hero-t">我的跨境订单</div>
        <div class="hero-s">跟踪订单从审核、报关到清关派送的全流程节点</div>
      </div>
      <div class="hero-k">
        <div v-for="k in kpis" :key="k.label" class="hk">
          <div class="hk-v">{{ k.value }}</div>
          <div class="hk-l">{{ k.label }}</div>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="订单号" clearable @keyup.enter="load(1)" style="width: 200px" />
        <el-select v-model="q.status" placeholder="订单状态" clearable style="width: 160px">
          <el-option v-for="st in STATUS" :key="st" :label="st" :value="st" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <span class="grow"></span>
        <span class="muted" style="font-size: 12px">共 {{ total }} 笔订单</span>
      </div>
    </div>

    <div v-if="!rows.length" class="card">
      <el-empty description="暂无订单" />
    </div>

    <div v-for="o in rows" :key="o.id" class="card order">
      <div class="o-head">
        <div>
          <span class="o-no">{{ o.orderNo }}</span>
          <StatusTag :value="o.status" style="margin-left: 8px" />
        </div>
        <span class="muted" style="font-size: 11.5px">{{ fmtTime(o.createTime) }}</span>
      </div>

      <div class="o-body">
        <div class="o-cell"><span class="lb">目的国家</span><span class="vl">{{ o.destCountry }}</span></div>
        <div class="o-cell"><span class="lb">物流方式</span><span class="vl">{{ o.shipType || '待分配' }}</span></div>
        <div class="o-cell"><span class="lb">发货仓</span><span class="vl">{{ o.warehouseName || '待分配' }}</span></div>
        <div class="o-cell"><span class="lb">货值</span><span class="vl">{{ money(o.goodsAmount, '') }} {{ o.currency }}</span></div>
        <div class="o-cell"><span class="lb">运费</span><span class="vl">{{ money(o.freight, '') }} {{ o.currency }}</span></div>
        <div class="o-cell"><span class="lb">结算金额</span><span class="vl num-strong">{{ money(o.settlementCny) }}</span></div>
      </div>

      <div class="o-foot">
        <div class="steps">
          <div v-for="(n, i) in NODES" :key="n" class="step" :class="stepClass(o.status, i)">
            <span class="sdot"></span><span class="slb">{{ n }}</span>
          </div>
        </div>
        <el-button size="small" @click="openTrack(o)">查看物流轨迹</el-button>
      </div>
    </div>

    <div class="pager" v-if="total > q.size">
      <el-pagination background layout="prev, pager, next" :total="total"
        :current-page="q.page" :page-size="q.size"
        @current-change="(p) => { q.page = p; load() }" />
    </div>

    <el-drawer v-model="drawer" title="物流轨迹" size="420px">
      <div class="dr-order">{{ cur.orderNo }} · {{ cur.status }}</div>
      <el-timeline style="margin-top: 14px">
        <el-timeline-item
          v-for="(t, i) in timeline" :key="i"
          :timestamp="t.time ? fmtTime(t.time) : '未发生'"
          :type="t.done ? 'primary' : 'info'" :hollow="!t.done"
        >
          <div :class="t.done ? '' : 'muted'">{{ t.node }}</div>
          <div v-if="t.carrier" class="muted" style="font-size: 11.5px">{{ t.carrier }}</div>
        </el-timeline-item>
      </el-timeline>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const STATUS = ['待审核', '待报关', '清关中', '运输中', '已签收', '已退件']
const NODES = ['下单', '报关', '清关', '运输', '签收']
const rows = ref([])
const total = ref(0)
const kpis = ref([])
const drawer = ref(false)
const timeline = ref([])
const cur = ref({})
const q = reactive({ page: 1, size: 6, keyword: '', status: '' })

function stepClass(status, i) {
  const map = { 待审核: 1, 待报关: 2, 清关中: 3, 运输中: 4, 已签收: 5, 已退件: 2 }
  const done = map[status] || 1
  if (i < done) return 'done'
  if (i === done - 1) return 'cur'
  return ''
}

async function load(page) {
  if (page) q.page = page
  const params = { page: q.page, size: q.size }
  if (q.keyword) params.keyword = q.keyword
  if (q.status) params.status = q.status
  const data = await http.get('/cross-order/page', { params })
  rows.value = data.records || []
  total.value = data.total || 0

  if (page === 1 && !q.keyword && !q.status) {
    const signed = rows.value.filter((r) => r.status === '已签收').length
    const shipping = rows.value.filter((r) => r.status === '运输中' || r.status === '清关中').length
    kpis.value = [
      { label: '订单总数', value: data.total || 0 },
      { label: '在途订单', value: shipping },
      { label: '已签收', value: signed }
    ]
  }
}

async function openTrack(o) {
  cur.value = o
  timeline.value = await http.get('/logistics-track/timeline/' + o.id)
  drawer.value = true
}

onMounted(() => load())
</script>

<style scoped>
.hero { display: flex; align-items: center; justify-content: space-between; background: linear-gradient(120deg, #12334f, #1d4560); border: none; }
.hero-t { font-size: 19px; font-weight: 700; color: #fff; margin-bottom: 4px; }
.hero-s { font-size: 12.5px; color: #b9cddb; }
.hero-k { display: flex; gap: 34px; }
.hk-v { font-size: 24px; font-weight: 700; color: #f0b46a; line-height: 1.1; font-variant-numeric: tabular-nums; }
.hk-l { font-size: 11px; color: #a7c0d1; }

.order { padding: 14px 16px; }
.o-head { display: flex; align-items: center; justify-content: space-between; padding-bottom: 9px; border-bottom: 1px dashed #eef1f3; }
.o-no { font-size: 13.5px; font-weight: 600; color: #12334f; }
.o-body { display: grid; grid-template-columns: repeat(6, 1fr); gap: 8px; padding: 10px 0; }
.o-cell { display: flex; flex-direction: column; gap: 2px; }
.o-cell .lb { font-size: 11px; color: #98a2ab; }
.o-cell .vl { font-size: 12.5px; color: #1f2933; }
.o-foot { display: flex; align-items: center; justify-content: space-between; border-top: 1px dashed #eef1f3; padding-top: 9px; }
.steps { display: flex; gap: 0; }
.step { display: flex; align-items: center; gap: 4px; font-size: 11px; color: #98a2ab; }
.sdot { width: 7px; height: 7px; border-radius: 50%; background: #dfe4e7; }
.step.done .sdot { background: #2b7955; }
.step.done .slb { color: #2b7955; }
.step.cur .sdot { background: #d9822b; }
.step.cur .slb { color: #b96a17; font-weight: 600; }
.step:not(:last-child)::after { content: ''; width: 26px; height: 1px; background: #e6eaec; margin: 0 6px; }
.dr-order { font-size: 13px; font-weight: 600; color: #12334f; }
</style>
