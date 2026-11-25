<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="SKU 编号 / 中文名 / 英文名" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.categoryCode" placeholder="商品类目" clearable>
          <el-option v-for="o in dicts.category_code || []" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
        <el-select v-model="q.status" placeholder="上架状态" clearable>
          <el-option label="在售" :value="1" />
          <el-option label="停售" :value="0" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">新增 SKU</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">跨境商品 SKU <span class="sub">共 {{ total }} 条，含申报价与海关编码</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column label="主图" width="62" align="center">
          <template #default="{ row }">
            <img v-if="row.coverUrl" :src="row.coverUrl" class="thumb" alt="商品主图" />
            <div v-else class="thumb"></div>
          </template>
        </el-table-column>
        <el-table-column label="SKU 编号" min-width="136">
          <template #default="{ row }">
            <div>{{ row.skuNo }}</div>
            <div class="muted" style="font-size: 10.5px">{{ fmtTime(row.createTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="商品名称" min-width="154">
          <template #default="{ row }">
            <div>{{ row.nameCn }}</div>
            <div class="muted" style="font-size: 11.5px">{{ row.nameEn }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="categoryCode" label="类目" min-width="70">
          <template #default="{ row }">{{ labelOf('category_code', row.categoryCode) }}</template>
        </el-table-column>
        <el-table-column prop="hsCode" label="海关编码" min-width="104" />
        <el-table-column label="申报价" min-width="78" align="right">
          <template #default="{ row }">{{ money(row.declarePrice, '$') }}</template>
        </el-table-column>
        <el-table-column label="售价" min-width="78" align="right">
          <template #default="{ row }"><span class="num-strong">{{ money(row.salePrice) }}</span></template>
        </el-table-column>
        <el-table-column label="重量" min-width="70" align="right">
          <template #default="{ row }">{{ row.weightGram }} g</template>
        </el-table-column>
        <el-table-column label="电池" min-width="84">
          <template #default="{ row }">{{ labelOf('battery_type', row.batteryType) }}</template>
        </el-table-column>
        <el-table-column label="特殊航线" width="84" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.specialRoute === 1 ? '需报备' : '普货'" :override="row.specialRoute === 1 ? 'warn' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="70" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status === 1 ? '在售' : '停售'" :override="row.status === 1 ? 'ok' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="112" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          background layout="total, sizes, prev, pager, next, jumper"
          :total="total" :current-page="q.page" :page-size="q.size"
          :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }"
          @size-change="(s) => { q.size = s; load(1) }"
        />
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑 SKU' : '新增 SKU'" width="720px" destroy-on-close>
      <el-form :model="form" label-width="98px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="中文名称" required><el-input v-model="form.nameCn" placeholder="如：无线充电宝 20000mAh" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称" required><el-input v-model="form.nameEn" placeholder="Wireless Power Bank" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="海关编码" required><el-input v-model="form.hsCode" placeholder="10 位 HS Code" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="类目" required>
              <el-select v-model="form.categoryCode" style="width: 100%">
                <el-option v-for="o in dicts.category_code || []" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="申报价 USD" required><el-input-number v-model="form.declarePrice" :min="0" :precision="2" :step="1" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="售价 CNY" required><el-input-number v-model="form.salePrice" :min="0" :precision="2" :step="10" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="重量(g)" required><el-input-number v-model="form.weightGram" :min="1" :step="10" style="width: 100%" /></el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="电池类型">
              <el-select v-model="form.batteryType" style="width: 100%">
                <el-option v-for="o in dicts.battery_type || []" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="特殊航线">
              <el-switch v-model="form.specialRoute" :active-value="1" :inactive-value="0" active-text="需报备" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上架状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="在售" inactive-text="停售" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="商品主图">
              <ImageUpload v-model="form.coverUrl" biz-type="sku" :size="104" tip="建议 1024x768，jpg/png，≤5MB" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import { fmtTime, money } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'
import ImageUpload from '../../components/ImageUpload.vue'

const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const dicts = ref({})

const q = reactive({ page: 1, size: 10, keyword: '', categoryCode: '', status: '' })
const blank = () => ({
  id: null, nameCn: '', nameEn: '', hsCode: '', categoryCode: '3C',
  declarePrice: 0, salePrice: 0, weightGram: 100, batteryType: 'NONE',
  specialRoute: 0, status: 1, coverUrl: ''
})
const form = reactive(blank())

function labelOf(type, value) {
  const list = dicts.value[type] || []
  const hit = list.find((x) => x.value === value)
  return hit ? hit.label : (value || '-')
}

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.categoryCode) params.categoryCode = q.categoryCode
    if (q.status !== '') params.status = q.status
    const data = await http.get('/cross-sku/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function reset() {
  q.keyword = ''
  q.categoryCode = ''
  q.status = ''
  load(1)
}

function openCreate() {
  Object.assign(form, blank())
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, blank(), row)
  dlg.value = true
}

async function save() {
  if (!form.nameCn || !form.nameEn || !form.hsCode) return ElMessage.warning('请填写名称与海关编码')
  saving.value = true
  try {
    const body = { ...form }
    delete body.id
    if (form.id) await http.put('/cross-sku/' + form.id, body)
    else await http.post('/cross-sku', body)
    ElMessage.success('保存成功')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('确认删除 SKU「' + row.nameCn + '」？删除后不可恢复。', '删除确认', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete('/cross-sku/' + row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  dicts.value = await http.get('/meta/dicts')
  load()
})
</script>
