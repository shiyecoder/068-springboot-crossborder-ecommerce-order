<template>
  <div class="page">
    <div class="grid2u">
      <div class="card">
        <div class="sec-h">
          新版本评分权重
          <span class="sub">合计必须等于 100%</span>
        </div>
        <el-form :model="form" label-width="118px">
          <div v-for="w in WEIGHTS" :key="w.key" class="wrow">
            <span class="wlb">{{ w.label }}</span>
            <el-slider
              v-model="form[w.key]" :min="0" :max="60" :step="5"
              :format-tooltip="(v) => v + '%'" style="flex: 1"
              @input="syncTail(w.key)"
            />
            <el-input-number v-model="form[w.key]" :min="0" :max="100" :step="5" size="small" style="width: 92px" @change="syncTail(w.key)" />
          </div>
          <div class="sum" :class="{ bad: totalWeight !== 100 }">
            权重合计 <b>{{ totalWeight }}%</b>
            <span v-if="totalWeight !== 100" class="bad-txt">（必须为 100%）</span>
          </div>

          <el-divider content-position="left">等级分档（分数 ≤ 阈值即归入该等级）</el-divider>
          <el-row :gutter="10">
            <el-col :span="8">
              <el-form-item label="A 上限" label-width="66px">
                <el-input-number v-model="form.aMax" :min="1" :max="99" size="small" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="B 上限" label-width="66px">
                <el-input-number v-model="form.bMax" :min="1" :max="99" size="small" style="width: 100%" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="C 上限" label-width="66px">
                <el-input-number v-model="form.cMax" :min="1" :max="99" size="small" style="width: 100%" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-form-item label="版本说明">
            <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="如：提高清关时长权重，压缩退件率权重" />
          </el-form-item>

          <div class="btn-row">
            <el-button type="primary" :loading="saving" @click="save">保存为新版本</el-button>
            <el-button @click="reset">恢复当前生效值</el-button>
          </div>
          <div class="muted" style="font-size: 11.5px; margin-top: 8px">
            保存后生成新版本号并立即生效；旧版本自动置为失效，历史快照仍按原版本解释。
          </div>
        </el-form>
      </div>

      <div class="card">
        <div class="sec-h">当前生效规则 <span class="sub">{{ current.ruleVersion }}</span></div>
        <div class="cur-grid">
          <div v-for="w in WEIGHTS" :key="w.key" class="cur-item">
            <div class="cur-lb">{{ w.label }}</div>
            <div class="cur-v">{{ current[w.key] }}<small>%</small></div>
          </div>
        </div>
        <div class="cur-meta">
          <div>生效时间：{{ fmtTime(current.effectTime) }}</div>
          <div>说明：{{ current.remark || '—' }}</div>
        </div>

        <div class="sec-h" style="margin-top: 16px">版本历史</div>
        <el-table :data="history" size="small" border max-height="300">
          <el-table-column prop="ruleVersion" label="版本" width="70" align="center" />
          <el-table-column label="权重（汇率/航线/清关/库存/退件）" min-width="180">
            <template #default="{ row }">
              <span class="mono">{{ row.rateWeight }}/{{ row.routeWeight }}/{{ row.clearWeight }}/{{ row.stockWeight }}/{{ row.returnWeight }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="76" align="center">
            <template #default="{ row }">
              <StatusTag :value="row.status === 1 ? '生效' : '失效'" :override="row.status === 1 ? 'ok' : 'n'" />
            </template>
          </el-table-column>
          <el-table-column label="生效时间" min-width="120">
            <template #default="{ row }">{{ fmtDate(row.effectTime) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtDate, fmtTime } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const WEIGHTS = [
  { key: 'rateWeight', label: '汇率波动幅度' },
  { key: 'routeWeight', label: '航线时效偏差' },
  { key: 'clearWeight', label: '清关时长' },
  { key: 'stockWeight', label: '海外仓库存分布' },
  { key: 'returnWeight', label: '退件率' }
]

const current = ref({})
const history = ref([])
const saving = ref(false)
const form = reactive({
  rateWeight: 25, routeWeight: 25, clearWeight: 25, stockWeight: 15, returnWeight: 10,
  aMax: 39, bMax: 59, cMax: 79, remark: ''
})

const totalWeight = computed(() => WEIGHTS.reduce((s, w) => s + Number(form[w.key] || 0), 0))

/** 拖动某一项后，把余量按比例分摊到其它项，保证合计恒为 100 */
function syncTail(changed) {
  const others = WEIGHTS.filter((w) => w.key !== changed)
  const rest = 100 - Number(form[changed] || 0)
  const oldSum = others.reduce((s, w) => s + Number(form[w.key] || 0), 0)
  if (oldSum === 0) {
    others.forEach((w) => { form[w.key] = Math.round(rest / others.length) })
  } else {
    others.forEach((w) => { form[w.key] = Math.round((Number(form[w.key]) / oldSum) * rest) })
  }
  const diff = 100 - WEIGHTS.reduce((s, w) => s + Number(form[w.key] || 0), 0)
  if (diff !== 0) form[others[0].key] = Number(form[others[0].key]) + diff
}

async function load() {
  const d = await http.get('/risk/rule')
  current.value = d.current || {}
  history.value = d.history || []
  reset()
}

function reset() {
  const c = current.value
  if (!c.ruleVersion) return
  WEIGHTS.forEach((w) => { form[w.key] = Number(c[w.key]) || 0 })
  form.aMax = c.amax ?? 39
  form.bMax = c.bmax ?? 59
  form.cMax = c.cmax ?? 79
  form.remark = ''
}

async function save() {
  if (totalWeight.value !== 100) return ElMessage.warning('权重合计必须为 100%')
  if (!(form.aMax < form.bMax && form.bMax < form.cMax)) return ElMessage.warning('分档阈值需满足 A < B < C')
  saving.value = true
  try {
    await http.post('/risk/rule', { ...form })
    ElMessage.success('新版本已生效')
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.wrow { display: flex; align-items: center; gap: 12px; margin-bottom: 8px; }
.wlb { width: 118px; font-size: 12.5px; color: #5b6770; }
.sum { font-size: 12.5px; color: #5b6770; padding: 6px 0 2px; }
.sum b { color: #2b7955; font-size: 14px; }
.sum.bad b { color: #b02a37; }
.bad-txt { color: #b02a37; font-size: 12px; }
.btn-row { display: flex; gap: 8px; padding-left: 118px; }
.cur-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
.cur-item { background: #f7f9fa; border: 1px solid #eef1f3; border-radius: 7px; padding: 8px 10px; }
.cur-lb { font-size: 11px; color: #5b6770; }
.cur-v { font-size: 19px; font-weight: 700; color: #12334f; font-variant-numeric: tabular-nums; }
.cur-v small { font-size: 11px; color: #98a2ab; margin-left: 2px; }
.cur-meta { font-size: 11.5px; color: #5b6770; margin-top: 10px; line-height: 1.9; }
</style>
