<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="仓库名称 / 编号" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.country" placeholder="所在国家" clearable>
          <el-option v-for="c in countries" :key="c" :label="c" :value="c" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.keyword = ''; q.country = ''; load(1) }">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">新增海外仓</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">海外仓档案 <span class="sub">共 {{ total }} 个仓库，容积单位 m³</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="warehouseNo" label="仓库编号" min-width="118" />
        <el-table-column prop="name" label="仓库名称" min-width="140" />
        <el-table-column prop="countryCode" label="国家" width="86" align="center" />
        <el-table-column prop="city" label="城市" min-width="120" />
        <el-table-column prop="warehouseType" label="类型" width="92" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.warehouseType" :override="row.warehouseType === '自营' ? 'info' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column label="库容占用" min-width="180">
          <template #default="{ row }">
            <div class="bar-row">
              <div class="bar"><i :style="{ width: rateOf(row) + '%', background: rateOf(row) > 88 ? '#b02a37' : '#2c6e8f' }"></i></div>
              <span class="mono">{{ rateOf(row) }}%</span>
            </div>
            <div class="muted" style="font-size: 11px">{{ num(row.usedVolume) }} / {{ num(row.availableVolume) }} m³</div>
          </template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" min-width="106" />
        <el-table-column prop="contactPhone" label="联系电话" min-width="140" />
        <el-table-column label="状态" width="82" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status === 1 ? '启用' : '停用'" :override="row.status === 1 ? 'ok' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑海外仓' : '新增海外仓'" width="640px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-row :gutter="14">
          <el-col :span="12"><el-form-item label="仓库名称" required><el-input v-model="form.name" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="国家代码" required>
              <el-select v-model="form.countryCode" style="width: 100%">
                <el-option v-for="c in countries" :key="c" :label="c" :value="c" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="城市" required><el-input v-model="form.city" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="仓库类型" required>
              <el-select v-model="form.warehouseType" style="width: 100%">
                <el-option label="自营" value="自营" />
                <el-option label="第三方" value="第三方" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="可用容积" required><el-input-number v-model="form.availableVolume" :min="0" :step="500" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="已用容积"><el-input-number v-model="form.usedVolume" :min="0" :step="100" style="width: 100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系人" required><el-input v-model="form.contactName" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系电话" required><el-input v-model="form.contactPhone" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" />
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
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { num } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const countries = ['US', 'DE', 'GB', 'JP', 'AU', 'CA', 'FR']
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const q = reactive({ page: 1, size: 10, keyword: '', country: '' })
const blank = () => ({
  id: null, name: '', countryCode: 'US', city: '', warehouseType: '自营',
  availableVolume: 5000, usedVolume: 0, contactName: '', contactPhone: '', status: 1
})
const form = reactive(blank())

function rateOf(row) {
  const a = Number(row.availableVolume) || 0
  const u = Number(row.usedVolume) || 0
  if (!a) return 0
  return Math.min(100, Math.round((u / a) * 100))
}

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.country) params.country = q.country
    const data = await http.get('/oversea-warehouse/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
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
  if (!form.name || !form.city || !form.contactName) return ElMessage.warning('请补全仓库名称、城市与联系人')
  saving.value = true
  try {
    const body = { ...form }
    delete body.id
    if (form.id) await http.put('/oversea-warehouse/' + form.id, body)
    else await http.post('/oversea-warehouse', body)
    ElMessage.success('保存成功')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(() => load())
</script>

<style scoped>
.bar-row { display: flex; align-items: center; gap: 8px; }
.bar { flex: 1; height: 6px; background: #eef1f3; border-radius: 3px; overflow: hidden; }
.bar i { display: block; height: 100%; border-radius: 3px; }
</style>
