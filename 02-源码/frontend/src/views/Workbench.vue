<template>
  <div class="page">
    <div class="card wb-head">
      <div>
        <div class="wb-hello">{{ cfg.hello }}，{{ userName }}</div>
        <div class="muted" style="font-size: 12px">{{ cfg.sub }}</div>
      </div>
      <div class="wb-quick">
        <el-button v-for="q in cfg.quick" :key="q.path" size="small" :type="q.primary ? 'primary' : 'default'" @click="$router.push(q.path)">
          {{ q.label }}
        </el-button>
      </div>
    </div>

    <div class="kpi-row">
      <div v-for="k in kpis" :key="k.label" class="kpi" :class="{ accent: k.accent }">
        <div class="k">{{ k.label }}</div>
        <div class="v">{{ k.value }}<small>{{ k.unit }}</small></div>
        <div class="h">{{ k.hint }}</div>
      </div>
    </div>

    <div class="grid2u">
      <div class="card">
        <div class="sec-h">
          {{ cfg.todoTitle }}
          <span class="sub">{{ todos.length }} 条待处理</span>
        </div>
        <el-table :data="todos" v-loading="loading" border size="small">
          <el-table-column v-for="c in cfg.columns" :key="c.prop" :prop="c.prop" :label="c.label" :min-width="c.width || 110">
            <template #default="{ row }">
              <StatusTag v-if="c.status" :value="row[c.prop]" />
              <span v-else-if="c.money">{{ money(row[c.prop]) }}</span>
              <span v-else-if="c.time">{{ fmtTime(row[c.prop]) }}</span>
              <span v-else>{{ row[c.prop] ?? '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="86" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="$router.push(cfg.detail(row))">处理</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="card">
        <div class="sec-h">角色职责说明</div>
        <ul class="duty">
          <li v-for="(d, i) in cfg.duties" :key="i">{{ d }}</li>
        </ul>
        <div class="sec-h" style="margin-top: 14px">今日提示</div>
        <div class="tips">
          <div v-for="(t, i) in cfg.tips" :key="i" class="tip">{{ t }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import http from '../utils/http'
import { store } from '../utils/store'
import { fmtTime, money, num } from '../utils/format'
import StatusTag from '../components/StatusTag.vue'

const props = defineProps({ kind: { type: String, default: '' } })
const loading = ref(false)
const todos = ref([])
const stats = ref({})
const userName = computed(() => store.user?.realName || store.user?.username || '')

const CONFIG = {
  ops: {
    hello: '运营工作台',
    sub: '审核跨境订单、跟进报关与履约异常，优先处理待审核与滞留单据',
    quick: [
      { label: '跨境订单', path: '/order-list', primary: true },
      { label: '报关单', path: '/customs-list' },
      { label: '库存看板', path: '/stock-board' }
    ],
    todoTitle: '待审核订单',
    columns: [
      { prop: 'orderNo', label: '订单号', width: 130 },
      { prop: 'buyerName', label: '买家', width: 110 },
      { prop: 'destCountry', label: '目的国', width: 78 },
      { prop: 'settlementCny', label: '结算金额', width: 110, money: true },
      { prop: 'createTime', label: '下单时间', width: 140, time: true }
    ],
    detail: (r) => '/order/' + r.id,
    duties: ['审核订单并指定发货海外仓与物流方式', '跟进报关进度，处理清关滞留', '协调补货与库存预警'],
    tips: ['待审核订单超过 6 小时未处理会被判定为履约超时', '特殊航线商品（含电池）必须走报备航线']
  },
  warehouse: {
    hello: '仓库作业台',
    sub: '管理海外仓库存、补货到仓与退件入库',
    quick: [
      { label: '库存看板', path: '/stock-board', primary: true },
      { label: '补货申请', path: '/replenish' },
      { label: '退件处理', path: '/return-list' }
    ],
    todoTitle: '在途补货待确认',
    columns: [
      { prop: 'applyNo', label: '申请单号', width: 132 },
      { prop: 'skuName', label: '商品', width: 170 },
      { prop: 'qty', label: '申请数量', width: 92 },
      { prop: 'expectDate', label: '期望到仓', width: 106 },
      { prop: 'status', label: '状态', width: 100, status: true }
    ],
    detail: () => '/replenish',
    duties: ['确认补货到仓数量并登记差异原因', '维护库存安全水位，发起补货申请', '退件入仓清点与二次上架'],
    tips: ['实收数量与申请不一致时必须填写差异原因（5 字以上）', '低库存（可用 ≤ 安全库存）需当日发起补货']
  },
  customs: {
    hello: '报关工作台',
    sub: '处理报关单申报、查验与放行回执',
    quick: [
      { label: '报关单', path: '/customs-list', primary: true },
      { label: '跨境订单', path: '/order-list' }
    ],
    todoTitle: '待申报 / 查验中报关单',
    columns: [
      { prop: 'declNo', label: '报关单号', width: 132 },
      { prop: 'orderNo', label: '订单号', width: 132 },
      { prop: 'declareValue', label: '申报价值', width: 100 },
      { prop: 'brokerName', label: '报关行', width: 112 },
      { prop: 'status', label: '状态', width: 96, status: true },
      { prop: 'createTime', label: '创建时间', width: 140, time: true }
    ],
    detail: (r) => '/customs/' + r.id,
    duties: ['按订单生成报关单并提交申报', '处理查验与异常说明，登记放行时间', '核对申报价值偏差（>10% 需核查）'],
    tips: ['申报价值偏差超过 10% 会被标记异常', '作废报关单必须填写原因并留痕']
  },
  finance: {
    hello: '财务工作台',
    sub: '维护汇率、核对结算金额与退件运费归属',
    quick: [
      { label: '汇率管理', path: '/rate', primary: true },
      { label: '跨境订单', path: '/order-list' },
      { label: '退件处理', path: '/return-list' }
    ],
    todoTitle: '最新汇率记录',
    columns: [
      { prop: 'currencyPair', label: '货币对', width: 106 },
      { prop: 'midRate', label: '中间价', width: 92 },
      { prop: 'buyRate', label: '买入价', width: 92 },
      { prop: 'sellRate', label: '卖出价', width: 92 },
      { prop: 'effectTime', label: '生效时间', width: 140, time: true }
    ],
    detail: () => '/rate',
    duties: ['维护各币种汇率并填写变更原因', '核对订单结算金额与锁定汇率', '审核退件运费承担方'],
    tips: ['同一币种同时只能有一条生效记录', '汇率变更原因需 5 字以上，用于审计追溯']
  },
  logistics: {
    hello: '物流跟单台',
    sub: '录入物流节点、监控航线时效与超时预警',
    quick: [
      { label: '物流跟踪', path: '/track', primary: true },
      { label: '航线时效', path: '/stat-route' },
      { label: '退件处理', path: '/return-list' }
    ],
    todoTitle: '最近物流节点',
    columns: [
      { prop: 'trackNo', label: '轨迹编号', width: 132 },
      { prop: 'orderNo', label: '订单号', width: 130 },
      { prop: 'nodeType', label: '节点', width: 96 },
      { prop: 'carrier', label: '承运商', width: 106 },
      { prop: 'happenTime', label: '发生时间', width: 140, time: true }
    ],
    detail: (r) => '/order/' + r.orderId,
    duties: ['按主干节点录入物流轨迹', '监控 p90 时效与超时订单', '跟进异常件与退件回流'],
    tips: ['节点时间必须递增且不晚于当前时间', '签收节点只允许录入一次']
  }
}

const cfg = computed(() => CONFIG[props.kind] || CONFIG.ops)

const kpis = computed(() => {
  const k = stats.value.kpi || {}
  const m = {
    ops: [
      { label: '待审核订单', value: k.pendingAudit ?? '—', unit: '单', hint: '需当日审核', accent: true },
      { label: '待申报报关单', value: k.pendingDecl ?? '—', unit: '单', hint: '含新增与积压' },
      { label: '清关滞留', value: k.clearingStuck ?? '—', unit: '单', hint: '超 48 小时未放行', accent: true },
      { label: '在售 SKU', value: k.onSaleSku ?? '—', unit: '个', hint: '可正常售卖' }
    ],
    warehouse: [
      { label: '在库总量', value: num(k.onhand), unit: '件', hint: '全部海外仓' },
      { label: '锁定库存', value: num(k.locked), unit: '件', hint: '订单占用' },
      { label: '在途库存', value: num(k.transit), unit: '件', hint: '补货未到仓' },
      { label: '低库存项', value: num(k.lowCount), unit: '项', hint: '需补货', accent: true }
    ],
    customs: [
      { label: '待申报', value: k.pendingDecl ?? '—', unit: '单', hint: '未提交申报', accent: true },
      { label: '查验中', value: k.inspect ?? '—', unit: '单', hint: '海关查验' },
      { label: '清关滞留', value: k.clearingStuck ?? '—', unit: '单', hint: '超 48 小时', accent: true },
      { label: '平均清关', value: k.avgClearDays ?? '—', unit: '天', hint: '放行 - 申报' }
    ],
    finance: [
      { label: '汇率调整', value: k.rateAdjust ?? '—', unit: '次', hint: '近 30 天生效' },
      { label: '待结算订单', value: k.pendingSettle ?? '—', unit: '单', hint: '已签收未结' },
      { label: '退件运费', value: money(k.returnFreight), unit: '', hint: '近 30 天合计' },
      { label: '退件率', value: k.returnRate ?? '—', unit: '%', hint: '近 90 天' }
    ],
    logistics: [
      { label: '运输中', value: k.shipping ?? '—', unit: '单', hint: '在途订单' },
      { label: '超时节点', value: k.overtimeTrack ?? '—', unit: '条', hint: '超标准时效', accent: true },
      { label: '平均妥投', value: k.avgDeliveryDays ?? '—', unit: '天', hint: '签收 - 下单' },
      { label: '退件中', value: k.returning ?? '—', unit: '单', hint: '退回途中' }
    ]
  }
  return m[props.kind] || m.ops
})

async function load() {
  loading.value = true
  try {
    const d = await http.get('/stat/dashboard')
    stats.value = d
    if (props.kind === 'ops') {
      const p = await http.get('/cross-order/page', { params: { page: 1, size: 8, status: '待审核' } })
      todos.value = p.records || []
    } else if (props.kind === 'warehouse') {
      const p = await http.get('/replenish/page', { params: { page: 1, size: 8, status: '已发出' } })
      todos.value = p.records || []
    } else if (props.kind === 'customs') {
      const a = await http.get('/customs-declaration/page', { params: { page: 1, size: 5, status: '待申报' } })
      const b = await http.get('/customs-declaration/page', { params: { page: 1, size: 5, status: '查验中' } })
      todos.value = [...(a.records || []), ...(b.records || [])]
    } else if (props.kind === 'finance') {
      const p = await http.get('/exchange-rate/page', { params: { page: 1, size: 8 } })
      todos.value = p.records || []
    } else {
      const p = await http.get('/logistics-track/page', { params: { page: 1, size: 8 } })
      todos.value = p.records || []
    }
  } finally {
    loading.value = false
  }
}

onMounted(load)
watch(() => props.kind, load)
</script>

<style scoped>
.wb-head { display: flex; align-items: center; justify-content: space-between; }
.wb-hello { font-size: 16px; font-weight: 600; color: #12334f; margin-bottom: 3px; }
.wb-quick { display: flex; gap: 8px; }
.kpi.accent { border-left: 3px solid #d9822b; }
.duty { margin: 0; padding-left: 18px; font-size: 12.5px; color: #1f2933; line-height: 2; }
.tips { display: flex; flex-direction: column; gap: 7px; }
.tip {
  font-size: 12px; color: #5b6770; background: #f7f9fa;
  border-left: 2px solid #2c6e8f; padding: 6px 9px; line-height: 1.6;
}
</style>
