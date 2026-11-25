<template>
  <div class="page" v-loading="loading">
    <div class="card">
      <div class="sec-h">
        <span>报关单 {{ d.declNo }} <StatusTag :value="d.status" style="margin-left: 8px" /></span>
        <el-button @click="$router.back()">返回</el-button>
      </div>
      <div class="desc-list">
        <span class="lb">报关类型</span><span class="vl">{{ d.declType }}</span>
        <span class="lb">申报价值</span><span class="vl">{{ money(d.declareValue, '') }} {{ d.currency }}</span>
        <span class="lb">关税金额</span><span class="vl num-strong">{{ money(d.dutyAmount) }}</span>
        <span class="lb">报关行</span><span class="vl">{{ d.brokerName }}</span>
        <span class="lb">申报时间</span><span class="vl">{{ fmtTime(d.createTime) }}</span>
        <span class="lb">放行时间</span><span class="vl">{{ fmtTime(d.releaseTime) }}</span>
        <span class="lb">异常说明</span><span class="vl">{{ d.exceptionDesc || '无' }}</span>
        <span class="lb">订单号</span>
        <span class="vl">
          <el-link v-if="d.order" type="primary" :underline="false" @click="$router.push('/order/' + d.order.id)">
            {{ d.order.orderNo }}
          </el-link>
          <span v-else>-</span>
        </span>
      </div>
    </div>

    <div class="grid2u">
      <div class="card">
        <div class="sec-h">关联订单信息</div>
        <div v-if="d.order" class="desc-list">
          <span class="lb">买家</span><span class="vl">{{ d.order.buyerName }}</span>
          <span class="lb">目的国</span><span class="vl">{{ d.order.destCountry }}</span>
          <span class="lb">订单状态</span><span class="vl"><StatusTag :value="d.order.status" /></span>
          <span class="lb">发货仓</span><span class="vl">{{ d.order.warehouseName }}</span>
          <span class="lb">货值</span><span class="vl">{{ money(d.order.goodsAmount, '') }} {{ d.order.currency }}</span>
          <span class="lb">运费</span><span class="vl">{{ money(d.order.freight, '') }}</span>
          <span class="lb">结算金额</span><span class="vl num-strong">{{ money(d.order.settlementCny) }}</span>
          <span class="lb">下单时间</span><span class="vl">{{ fmtTime(d.order.createTime) }}</span>
        </div>
        <div v-else class="muted">未关联订单</div>
      </div>

      <div class="card">
        <div class="sec-h">申报价值核查 <span class="sub">偏差 ≤10% 视为合理</span></div>
        <div class="dev" :class="d.deviationOk ? 'ok' : 'bad'">
          <div class="dev-num">{{ d.deviationPercent ?? '-' }}<small>%</small></div>
          <div class="dev-lb">申报价值相对订单货值的偏差</div>
        </div>
        <div class="dev-note">
          <div v-if="d.deviationOk" class="muted">偏差在容差范围内，无需人工核查。</div>
          <div v-else class="bad-txt">偏差超过 10%，请核对申报要素与成交价格，避免清关滞留或补税。</div>
        </div>
        <div class="actions">
          <el-button v-if="d.status === '待申报'" type="primary" size="small" @click="declare">提交申报</el-button>
          <el-button v-if="d.status === '已申报' || d.status === '查验中'" type="success" size="small" @click="release">登记放行</el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const route = useRoute()
const id = route.params.id
const d = ref({})
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    d.value = await http.get('/customs-declaration/' + id)
  } finally {
    loading.value = false
  }
}

async function declare() {
  await http.post('/customs-declaration/' + id + '/declare')
  ElMessage.success('已提交申报')
  load()
}

async function release() {
  await http.post('/customs-declaration/' + id + '/release', { releaseTime: null })
  ElMessage.success('已登记放行')
  load()
}

onMounted(load)
</script>

<style scoped>
.dev {
  display: flex; align-items: baseline; gap: 12px;
  padding: 13px 16px; border-radius: 8px; border: 1px solid;
}
.dev.ok { background: #eaf4ef; border-color: #cfe7da; }
.dev.bad { background: #fbeced; border-color: #f0ccd0; }
.dev-num { font-size: 30px; font-weight: 700; font-variant-numeric: tabular-nums; }
.dev.ok .dev-num { color: #2b7955; }
.dev.bad .dev-num { color: #b02a37; }
.dev-num small { font-size: 13px; margin-left: 2px; }
.dev-lb { font-size: 12px; color: #5b6770; }
.dev-note { font-size: 12px; margin: 10px 0; line-height: 1.7; }
.bad-txt { color: #b02a37; }
.actions { display: flex; gap: 8px; }
</style>
