<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="kw" placeholder="输入订单号检索" clearable style="width: 220px" @keyup.enter="search" />
        <el-button type="primary" @click="search">检索订单</el-button>
        <el-divider direction="vertical" />
        <el-select v-model="picked" placeholder="选择待评分订单" filterable style="width: 300px" @change="score(true)">
          <el-option v-for="o in options" :key="o.id" :label="o.orderNo + ' · ' + o.buyerName + ' · ' + o.status" :value="o.id" />
        </el-select>
        <el-button :disabled="!picked" @click="score(true)">重新评分并留痕</el-button>
        <span class="grow"></span>
        <span class="muted" style="font-size: 11.5px">评分动作写快照，查看详情不留痕</span>
      </div>
    </div>

    <div v-if="r.totalScore !== undefined" class="grid2u">
      <div class="card">
        <div class="sec-h">
          风险评分结果
          <span class="sub">规则 {{ r.ruleVersion }} · 快照 {{ r.snapshotNo }}</span>
        </div>

        <div class="head">
          <div class="ring" :style="ringStyle">
            <div class="ring-in">
              <div class="ring-num">{{ r.totalScore }}</div>
              <div class="ring-lb">{{ levelText }}</div>
            </div>
          </div>
          <div class="head-right">
            <div class="order-line">
              <b>{{ r.orderNo }}</b>
              <StatusTag :value="r.level" :override="levelType" />
            </div>
            <div class="advice">{{ r.advice }}</div>
            <div v-if="(r.missing || []).length" class="miss">
              资料缺失：{{ r.missing.join('、') }}（按最不利取值计分）
            </div>
          </div>
        </div>

        <div class="factors">
          <div v-for="f in r.factors || []" :key="f.name" class="factor">
            <div class="f-head">
              <span class="f-name">{{ f.name }}<i>权重 {{ f.weight }}%</i></span>
              <span class="f-right">
                <span class="f-weighted">加权 {{ f.weighted }}</span>
                <span class="f-score">{{ f.score }}<small>分</small></span>
              </span>
            </div>
            <div class="f-bar">
              <i :style="{ width: Math.min(100, f.score) + '%', background: barColor(f.score) }"></i>
            </div>
            <div class="f-desc">{{ f.desc }}</div>
          </div>
        </div>

        <div class="acts">
          <el-button type="primary" plain size="small" @click="openCorrect">人工修正等级</el-button>
          <el-button size="small" @click="$router.push('/order/' + r.orderId)">查看订单详情</el-button>
          <el-button size="small" text @click="$router.push('/risk-calc')">查看计算留痕</el-button>
        </div>
      </div>

      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="card">
          <div class="sec-h">改进建议 <span class="sub">按加权得分从高到低</span></div>
          <ol class="imps">
            <li v-for="(t, i) in r.improvements || []" :key="i">{{ t }}</li>
          </ol>
          <div v-if="!(r.improvements || []).length" class="muted" style="font-size: 12px">当前无明显风险项</div>
        </div>

        <div class="card">
          <div class="sec-h">评分构成 <span class="sub">总分 = Σ 单项 × 权重</span></div>
          <Chart :option="optBar" :height="196" />
        </div>

        <div class="card">
          <div class="sec-h">修正记录 <span class="sub">{{ corrections.length }} 条</span></div>
          <div v-if="!corrections.length" class="muted" style="font-size: 12px">暂无人工修正</div>
          <div v-for="c in corrections" :key="c.id" class="corr">
            <div class="corr-h">{{ c.oldLevel || '—' }} → <b>{{ c.newLevel || c.level }}</b> · <span class="muted">{{ fmtTime(c.createTime) }}</span></div>
            <div class="corr-b">{{ c.reason }}</div>
          </div>
        </div>
      </div>
    </div>

    <div v-else class="card empty">
      <el-empty description="先检索并选择一个订单，查看可解释的风险评分" />
    </div>

    <el-dialog v-model="dlg" title="人工修正风险等级" width="470px" destroy-on-close>
      <el-form :model="corr" label-width="96px">
        <el-form-item label="系统评分"><el-input :model-value="String(r.totalScore) + ' 分 / ' + levelText" disabled /></el-form-item>
        <el-form-item label="修正等级">
          <el-select v-model="corr.level" style="width: 100%">
            <el-option label="A 低风险" value="A" />
            <el-option label="B 中风险" value="B" />
            <el-option label="C 高风险" value="C" />
            <el-option label="D 极高风险" value="D" />
          </el-select>
        </el-form-item>
        <el-form-item label="修正分数"><el-input-number v-model="corr.score" :min="0" :max="100" style="width: 100%" /></el-form-item>
        <el-form-item label="修正原因" required>
          <el-input v-model="corr.reason" type="textarea" :rows="3" placeholder="5-200 字，说明与系统评分不一致的业务依据" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="submitCorrect">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'
import Chart from '../../components/Chart.vue'

const kw = ref('')
const options = ref([])
const picked = ref(null)
const r = ref({})
const corrections = ref([])
const dlg = ref(false)
const corr = reactive({ level: 'B', score: 60, reason: '' })

const levelText = computed(() => ({ A: 'A 级 低风险', B: 'B 级 中风险', C: 'C 级 高风险', D: 'D 级 极高风险' }[r.value.level] || '-'))
const levelType = computed(() => ({ A: 'ok', B: 'warn', C: 'warn', D: 'bad' }[r.value.level] || 'n'))
const ringStyle = computed(() => {
  const s = Number(r.value.totalScore) || 0
  const color = s >= 75 ? '#b02a37' : s >= 50 ? '#d9822b' : s >= 25 ? '#2c6e8f' : '#2b7955'
  return { background: 'conic-gradient(' + color + ' ' + s * 3.6 + 'deg, #eef1f3 0deg)' }
})
const optBar = computed(() => {
  const fs = r.value.factors || []
  return {
    grid: { left: 12, right: 14, top: 10, bottom: 10, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' }, textStyle: { fontSize: 11 } },
    xAxis: { type: 'value', max: 30, axisLabel: { color: '#98A2AB', fontSize: 10 }, splitLine: { lineStyle: { color: '#F0F2F4' } } },
    yAxis: {
      type: 'category', data: fs.map((f) => f.name),
      axisLine: { lineStyle: { color: '#E3E6E8' } }, axisTick: { show: false },
      axisLabel: { color: '#5B6770', fontSize: 10 }
    },
    series: [{
      type: 'bar', data: fs.map((f) => f.weighted), barWidth: 11,
      itemStyle: { color: '#2C6E8F', borderRadius: [0, 3, 3, 0] },
      label: { show: true, position: 'right', fontSize: 10, color: '#5B6770' }
    }]
  }
})

function barColor(s) {
  if (s >= 75) return '#b02a37'
  if (s >= 50) return '#d9822b'
  if (s >= 25) return '#2c6e8f'
  return '#2b7955'
}

async function search() {
  const params = { page: 1, size: 20 }
  if (kw.value) params.keyword = kw.value
  const data = await http.get('/cross-order/page', { params })
  options.value = data.records || []
  if (options.value.length) {
    picked.value = options.value[0].id
    score(false)
  } else {
    ElMessage.warning('没有匹配的订单')
  }
}

async function score(persist) {
  if (!picked.value) return
  r.value = await http.get('/risk/score/' + picked.value, { params: { persist: !!persist } })
  corrections.value = await http.get('/risk/corrections/' + picked.value)
  if (persist) ElMessage.success('评分完成，已生成计算留痕')
}

function openCorrect() {
  const fs = r.value.factors || []
  const worst = fs.slice().sort((a, b) => b.weighted - a.weighted)[0]
  corr.level = r.value.level || 'B'
  corr.score = r.value.totalScore ?? 50
  corr.reason = worst ? '结合' + worst.name + '实际情况（' + worst.desc + '），与系统评分存在偏差，需人工复核。' : ''
  dlg.value = true
}

async function submitCorrect() {
  if (!corr.reason || corr.reason.trim().length < 5) return ElMessage.warning('修正原因需 5 字以上')
  await http.post('/risk/correct/' + picked.value, { reason: corr.reason, level: corr.level, score: corr.score })
  ElMessage.success('修正已记录')
  dlg.value = false
  score(false)
}

onMounted(search)
</script>

<style scoped>
.head { display: flex; gap: 18px; align-items: center; margin-bottom: 14px; }
.ring { width: 118px; height: 118px; border-radius: 50%; flex: 0 0 118px; display: flex; align-items: center; justify-content: center; }
.ring-in {
  width: 92px; height: 92px; border-radius: 50%; background: #fff;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
}
.ring-num { font-size: 29px; font-weight: 700; color: #12334f; line-height: 1.1; font-variant-numeric: tabular-nums; }
.ring-lb { font-size: 10.5px; color: #5b6770; }
.head-right { flex: 1; }
.order-line { display: flex; align-items: center; gap: 10px; font-size: 15px; margin-bottom: 6px; }
.advice { font-size: 12.5px; color: #1f2933; line-height: 1.7; }
.miss { font-size: 11.5px; color: #b96a17; margin-top: 5px; }
.factors { display: flex; flex-direction: column; gap: 10px; }
.factor { border-top: 1px dashed #eef1f3; padding-top: 8px; }
.f-head { display: flex; justify-content: space-between; align-items: baseline; }
.f-name { font-size: 12.5px; }
.f-name i { font-style: normal; color: #98a2ab; font-size: 11px; margin-left: 6px; }
.f-score { font-weight: 700; color: #12334f; font-size: 14px; }
.f-score small { font-size: 10px; color: #98a2ab; font-weight: 400; margin-left: 1px; }
.f-bar { position: relative; height: 6px; background: #eef1f3; border-radius: 3px; margin: 5px 0 4px; }
.f-bar i { display: block; height: 100%; border-radius: 3px; }
.f-right { display: inline-flex; align-items: baseline; gap: 8px; }
.f-weighted { font-size: 10.5px; color: #98a2ab; }
.f-desc { font-size: 11.5px; color: #5b6770; line-height: 1.55; }
.acts { display: flex; gap: 8px; margin-top: 12px; border-top: 1px dashed #eef1f3; padding-top: 11px; }
.imps { margin: 0; padding-left: 18px; font-size: 12px; color: #1f2933; line-height: 1.85; }
.corr { border-bottom: 1px dashed #eef1f3; padding: 6px 0; }
.corr:last-child { border-bottom: none; }
.corr-h { font-size: 12px; }
.corr-b { font-size: 11.5px; color: #5b6770; line-height: 1.6; }
.empty { padding: 30px 0; }
</style>
