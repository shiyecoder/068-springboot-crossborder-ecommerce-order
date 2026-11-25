<template>
  <div class="page" v-loading="loading">
    <div class="card">
      <div class="sec-h">
        <span>
          订单 {{ o.orderNo }}
          <StatusTag :value="o.status" style="margin-left: 8px" />
        </span>
        <span>
          <el-button @click="$router.back()">返回</el-button>
          <el-button v-if="canAudit" type="primary" @click="auditDlg = true">审核订单</el-button>
        </span>
      </div>

      <div class="desc-list">
        <span class="lb">买家</span><span class="vl">{{ o.buyerName }}</span>
        <span class="lb">目的国家</span><span class="vl">{{ o.destCountry }}</span>
        <span class="lb">结算币种</span><span class="vl">{{ o.currency }}</span>
        <span class="lb">锁定汇率</span><span class="vl mono">{{ o.exchangeRate }}</span>
        <span class="lb">货值</span><span class="vl">{{ money(o.goodsAmount, '') }} {{ o.currency }}</span>
        <span class="lb">运费</span><span class="vl">{{ money(o.freight, '') }} {{ o.currency }}</span>
        <span class="lb">结算金额</span><span class="vl num-strong">{{ money(o.settlementCny) }}</span>
        <span class="lb">发货仓</span><span class="vl">{{ o.warehouseName || '未分配' }}</span>
        <span class="lb">物流方式</span><span class="vl">{{ o.shipType || '-' }}</span>
        <span class="lb">下单时间</span><span class="vl">{{ fmtTime(o.createTime) }}</span>
        <span class="lb">更新时间</span><span class="vl">{{ fmtTime(o.updateTime) }}</span>
        <span class="lb">可执行动作</span>
        <span class="vl">{{ (o.allowedNext || []).join(' / ') || '无（终态）' }}</span>
      </div>
    </div>

    <div class="grid2u">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <!-- 风险评估（创新点：可解释 + 留痕 + 人工修正） -->
        <div class="card">
          <div class="sec-h">
            订单风险评分
            <span class="sub">规则版本 {{ risk.ruleVersion }} · 快照 {{ risk.snapshotNo }}</span>
          </div>
          <div v-if="risk.totalScore !== undefined" class="risk-top">
            <div class="score-box">
              <div class="score-num" :class="'lv-' + (risk.level || 'A').toLowerCase()">{{ risk.totalScore }}</div>
              <div class="score-lb">{{ levelText(risk.level) }}</div>
            </div>
            <div class="risk-advice">
              <div class="advice-title">系统建议</div>
              <div class="advice-body">{{ risk.advice }}</div>
              <div v-if="(risk.improvements || []).length" class="advice-list">
                <div v-for="(t, i) in risk.improvements" :key="i">· {{ t }}</div>
              </div>
              <div v-if="(risk.missing || []).length" class="muted" style="font-size: 11.5px; margin-top: 4px">
                缺失字段：{{ risk.missing.join('、') }}
              </div>
            </div>
          </div>

          <div class="factors">
            <div v-for="f in risk.factors || []" :key="f.name" class="factor">
              <div class="f-head">
                <span class="f-name">{{ f.name }}<i>权重 {{ f.weight }}%</i></span>
                <span class="f-score">{{ f.score }}<small> / 100</small></span>
              </div>
              <div class="f-bar"><i :style="{ width: Math.min(100, f.score) + '%', background: barColor(f.score) }"></i></div>
              <div class="f-desc">{{ f.desc }}<span class="muted">（加权 {{ f.weighted }}）</span></div>
            </div>
          </div>

          <div class="correct-row">
            <el-button size="small" plain type="primary" @click="openCorrect">人工修正等级</el-button>
            <span class="muted" style="font-size: 11.5px">修正需填写原因，系统保留原评分与修正记录</span>
          </div>
        </div>

        <!-- 报关单 -->
        <div class="card">
          <div class="sec-h">关联报关单 <span class="sub">{{ (o.declarations || []).length }} 条</span></div>
          <el-table :data="o.declarations || []" border size="small">
            <el-table-column prop="declNo" label="报关单号" min-width="128" />
            <el-table-column prop="declType" label="类型" width="96" />
            <el-table-column label="申报价值" width="112" align="right">
              <template #default="{ row }">{{ money(row.declareValue, '') }}</template>
            </el-table-column>
            <el-table-column prop="brokerName" label="报关行" min-width="112" />
            <el-table-column label="状态" width="92" align="center">
              <template #default="{ row }"><StatusTag :value="row.status" /></template>
            </el-table-column>
            <el-table-column label="放行时间" min-width="140">
              <template #default="{ row }">{{ fmtTime(row.releaseTime) }}</template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <div style="display: flex; flex-direction: column; gap: 12px">
        <!-- 物流节点 -->
        <div class="card">
          <div class="sec-h">物流节点 <span class="sub">按主干节点顺序</span></div>
          <el-timeline style="padding-left: 4px">
            <el-timeline-item
              v-for="(t, i) in timeline" :key="i"
              :timestamp="t.time ? fmtTime(t.time) : '未发生'"
              :type="t.done ? 'primary' : 'info'"
              :hollow="!t.done"
            >
              <div :class="t.done ? '' : 'muted'">{{ t.node }}</div>
              <div v-if="t.carrier" class="muted" style="font-size: 11.5px">{{ t.carrier }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>

        <!-- 修正记录 -->
        <div class="card">
          <div class="sec-h">人工修正记录 <span class="sub">{{ corrections.length }} 条</span></div>
          <div v-if="!corrections.length" class="muted" style="font-size: 12px">暂无修正，当前等级来自系统评分</div>
          <div v-for="c in corrections" :key="c.id" class="corr">
            <div class="corr-h">
              <StatusTag :value="(c.newLevel || c.level || '') + ' 级'" override="warn" />
              <span class="muted" style="font-size: 11px">{{ fmtTime(c.createTime) }} · {{ c.operName || c.correctBy }}</span>
            </div>
            <div class="corr-b">{{ c.reason }}</div>
            <div v-if="c.oldLevel" class="muted" style="font-size: 11px">原等级 {{ c.oldLevel }} → 修正为 {{ c.newLevel }}</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 审核 -->
    <el-dialog v-model="auditDlg" title="订单审核" width="500px" destroy-on-close>
      <el-form :model="audit" label-width="96px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="audit.targetStatus">
            <el-radio value="待报关">通过</el-radio>
            <el-radio value="已退件">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="audit.targetStatus === '待报关'" label="发货仓">
          <el-select v-model="audit.warehouseId" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.name" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因" :required="audit.targetStatus === '已退件'">
          <el-input v-model="audit.reason" type="textarea" :rows="2" placeholder="驳回需填写 5 字以上原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditDlg = false">取消</el-button>
        <el-button type="primary" @click="submitAudit">提交</el-button>
      </template>
    </el-dialog>

    <!-- 人工修正 -->
    <el-dialog v-model="corrDlg" title="人工修正风险等级" width="480px" destroy-on-close>
      <el-form :model="corr" label-width="96px">
        <el-form-item label="系统评分">
          <el-input :model-value="String(risk.totalScore) + ' 分 / ' + levelText(risk.level)" disabled />
        </el-form-item>
        <el-form-item label="修正等级" required>
          <el-select v-model="corr.level" style="width: 100%">
            <el-option label="A 低风险" value="A" />
            <el-option label="B 中风险" value="B" />
            <el-option label="C 高风险" value="C" />
            <el-option label="D 极高风险" value="D" />
          </el-select>
        </el-form-item>
        <el-form-item label="修正分数">
          <el-input-number v-model="corr.score" :min="0" :max="100" style="width: 100%" />
        </el-form-item>
        <el-form-item label="修正原因" required>
          <el-input v-model="corr.reason" type="textarea" :rows="3" placeholder="5-200 字，说明与系统评分不一致的业务依据" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="corrDlg = false">取消</el-button>
        <el-button type="primary" @click="submitCorrect">提交修正</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const route = useRoute()
const id = route.params.id
const loading = ref(false)
const o = ref({})
const risk = ref({})
const timeline = ref([])
const corrections = ref([])
const warehouses = ref([])
const auditDlg = ref(false)
const corrDlg = ref(false)
const audit = reactive({ targetStatus: '待报关', warehouseId: null, reason: '' })
const corr = reactive({ level: 'B', score: 60, reason: '' })

const canAudit = computed(() => o.value.status === '待审核')

function levelText(lv) {
  return { A: 'A 级 · 低风险', B: 'B 级 · 中风险', C: 'C 级 · 高风险', D: 'D 级 · 极高风险' }[lv] || (lv || '-')
}
function barColor(s) {
  if (s >= 75) return '#b02a37'
  if (s >= 50) return '#d9822b'
  if (s >= 25) return '#2c6e8f'
  return '#2b7955'
}

async function loadAll() {
  loading.value = true
  try {
    o.value = await http.get('/cross-order/' + id)
    // persist=false：查看详情不重复生成留痕，只有评分动作才写快照
    risk.value = await http.get('/risk/score/' + id, { params: { persist: false } })
    timeline.value = await http.get('/logistics-track/timeline/' + id)
    corrections.value = await http.get('/risk/corrections/' + id)
  } catch (e) {
    /* 已提示 */
  } finally {
    loading.value = false
  }
}

function openCorrect() {
  corr.level = risk.value.level || 'B'
  corr.score = risk.value.totalScore ?? 50
  corr.reason = ''
  corrDlg.value = true
}

async function submitCorrect() {
  if (!corr.reason || corr.reason.trim().length < 5) return ElMessage.warning('修正原因需 5 字以上')
  await http.post('/risk/correct/' + id, { reason: corr.reason, level: corr.level, score: corr.score })
  ElMessage.success('修正已记录，可在「计算留痕」查看')
  corrDlg.value = false
  loadAll()
}

async function submitAudit() {
  if (audit.targetStatus === '已退件' && (!audit.reason || audit.reason.trim().length < 5)) {
    return ElMessage.warning('驳回原因需 5 字以上')
  }
  await http.post('/cross-order/' + id + '/audit', {
    targetStatus: audit.targetStatus, warehouseId: audit.warehouseId, reason: audit.reason
  })
  ElMessage.success('审核完成')
  auditDlg.value = false
  loadAll()
}

onMounted(async () => {
  try { warehouses.value = await http.get('/oversea-warehouse/options') } catch (e) { warehouses.value = [] }
  loadAll()
})
</script>

<style scoped>
.risk-top { display: flex; gap: 16px; align-items: stretch; margin-bottom: 12px; }
.score-box {
  width: 106px; flex: 0 0 106px; background: #f5f8fa; border: 1px solid #e3e6e8;
  border-radius: 8px; display: flex; flex-direction: column; align-items: center; justify-content: center;
  padding: 8px 0;
}
.score-num { font-size: 34px; font-weight: 700; line-height: 1.1; font-variant-numeric: tabular-nums; }
.score-num.lv-a { color: #2b7955; }
.score-num.lv-b { color: #b96a17; }
.score-num.lv-c { color: #b96a17; }
.score-num.lv-d { color: #b02a37; }
.score-lb { font-size: 11px; color: #5b6770; margin-top: 2px; }
.risk-advice { flex: 1; background: #fbfcfd; border: 1px solid #e9eef1; border-radius: 8px; padding: 9px 12px; }
.advice-title { font-size: 11.5px; color: #98a2ab; margin-bottom: 3px; }
.advice-body { font-size: 12.5px; font-weight: 600; color: #12334f; }
.advice-list { font-size: 11.5px; color: #5b6770; margin-top: 5px; line-height: 1.7; }

.factors { display: flex; flex-direction: column; gap: 9px; }
.factor { border-bottom: 1px dashed #eef1f3; padding-bottom: 8px; }
.factor:last-child { border-bottom: none; }
.f-head { display: flex; justify-content: space-between; align-items: baseline; }
.f-name { font-size: 12.5px; color: #1f2933; }
.f-name i { font-style: normal; color: #98a2ab; font-size: 11px; margin-left: 6px; }
.f-score { font-size: 14px; font-weight: 700; color: #12334f; font-variant-numeric: tabular-nums; }
.f-score small { font-size: 10px; color: #98a2ab; font-weight: 400; }
.f-bar { height: 5px; background: #eef1f3; border-radius: 3px; margin: 5px 0 4px; overflow: hidden; }
.f-bar i { display: block; height: 100%; border-radius: 3px; }
.f-desc { font-size: 11.5px; color: #5b6770; }
.correct-row { display: flex; align-items: center; gap: 10px; margin-top: 10px; border-top: 1px dashed #eef1f3; padding-top: 10px; }

.corr { border-bottom: 1px dashed #eef1f3; padding: 8px 0; }
.corr:last-child { border-bottom: none; }
.corr-h { display: flex; align-items: center; gap: 8px; margin-bottom: 3px; }
.corr-b { font-size: 12px; color: #1f2933; line-height: 1.65; }
</style>
