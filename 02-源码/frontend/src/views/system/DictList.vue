<template>
  <div class="page">
    <div class="dict-wrap">
      <div class="card">
        <div class="sec-h">
          字典类型
          <el-button type="primary" link @click="openType()">新增</el-button>
        </div>
        <div class="tlist">
          <div
            v-for="t in types" :key="t.id" class="titem"
            :class="{ on: t.dictType === curType }" @click="pick(t)"
          >
            <div>
              <div class="tn">{{ t.dictName }}</div>
              <div class="tc muted">{{ t.dictType }}</div>
            </div>
            <el-icon class="edit" @click.stop="openType(t)"><Edit /></el-icon>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="sec-h">
          字典数据 · {{ curName }}
          <span>
            <el-button size="small" @click="openData()">新增字典项</el-button>
          </span>
        </div>
        <el-table :data="items" v-loading="loading" border stripe>
          <el-table-column prop="dictLabel" label="显示名称" min-width="150" />
          <el-table-column prop="dictCode" label="字典值" min-width="130" />
          <el-table-column label="排序" width="82" align="center">
            <template #default="{ row }">{{ row.sortNo }}</template>
          </el-table-column>
          <el-table-column label="状态" width="86" align="center">
            <template #default="{ row }">
              <StatusTag :value="row.status === 1 ? '启用' : '停用'" :override="row.status === 1 ? 'ok' : 'n'" />
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="180" />
          <el-table-column label="操作" width="132" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openData(row)">编辑</el-button>
              <el-button link type="danger" @click="removeData(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="typeDlg" :title="typeForm.id ? '编辑字典类型' : '新增字典类型'" width="460px" destroy-on-close>
      <el-form :model="typeForm" label-width="92px">
        <el-form-item label="类型名称" required><el-input v-model="typeForm.dictName" /></el-form-item>
        <el-form-item label="类型编码" required><el-input v-model="typeForm.dictType" placeholder="如 order_status" :disabled="!!typeForm.id" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="typeForm.status" :active-value="1" :inactive-value="0" active-text="启用" />
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="typeForm.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDlg = false">取消</el-button>
        <el-button type="primary" @click="saveType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dataDlg" :title="dataForm.id ? '编辑字典项' : '新增字典项'" width="460px" destroy-on-close>
      <el-form :model="dataForm" label-width="92px">
        <el-form-item label="所属类型"><el-input :model-value="dataForm.dictType" disabled /></el-form-item>
        <el-form-item label="显示名称" required><el-input v-model="dataForm.dictLabel" /></el-form-item>
        <el-form-item label="字典值" required><el-input v-model="dataForm.dictCode" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="dataForm.sortNo" :min="0" style="width: 130px" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0" active-text="启用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dataDlg = false">取消</el-button>
        <el-button type="primary" @click="saveData">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import StatusTag from '../../components/StatusTag.vue'

const types = ref([])
const items = ref([])
const curType = ref('')
const loading = ref(false)
const typeDlg = ref(false)
const dataDlg = ref(false)
const typeForm = reactive({ id: null, dictName: '', dictType: '', status: 1, remark: '' })
const dataForm = reactive({ id: null, dictType: '', dictLabel: '', dictCode: '', sortNo: 10, status: 1 })

const curName = computed(() => (types.value.find((t) => t.dictType === curType.value) || {}).dictName || '—')

async function loadTypes() {
  types.value = await http.get('/system/dict/type')
  if (!curType.value && types.value.length) pick(types.value[0])
}

async function pick(t) {
  curType.value = t.dictType
  loading.value = true
  try {
    items.value = await http.get('/system/dict/data/' + t.dictType)
  } finally {
    loading.value = false
  }
}

function openType(t) {
  Object.assign(typeForm, t
    ? { id: t.id, dictName: t.dictName, dictType: t.dictType, status: t.status, remark: t.remark }
    : { id: null, dictName: '', dictType: '', status: 1, remark: '' })
  typeDlg.value = true
}

async function saveType() {
  if (!typeForm.dictName || !typeForm.dictType) return ElMessage.warning('请填写类型名称与编码')
  const body = { dictName: typeForm.dictName, dictType: typeForm.dictType, status: typeForm.status, remark: typeForm.remark }
  if (typeForm.id) await http.put('/system/dict/type/' + typeForm.id, body)
  else await http.post('/system/dict/type', body)
  ElMessage.success('保存成功')
  typeDlg.value = false
  loadTypes()
}

function openData(row) {
  Object.assign(dataForm, row
    ? { id: row.id, dictType: row.dictType, dictLabel: row.dictLabel, dictCode: row.dictCode, sortNo: row.sortNo, status: row.status }
    : { id: null, dictType: curType.value, dictLabel: '', dictCode: '', sortNo: 10, status: 1 })
  dataDlg.value = true
}

async function saveData() {
  if (!dataForm.dictLabel || !dataForm.dictCode) return ElMessage.warning('请填写显示名称与字典值')
  const body = {
    dictType: dataForm.dictType, dictLabel: dataForm.dictLabel, dictCode: dataForm.dictCode,
    sortNo: dataForm.sortNo, status: dataForm.status
  }
  if (dataForm.id) await http.put('/system/dict/data/' + dataForm.id, body)
  else await http.post('/system/dict/data', body)
  ElMessage.success('保存成功')
  dataDlg.value = false
  const t = types.value.find((x) => x.dictType === curType.value)
  if (t) pick(t)
}

async function removeData(row) {
  try {
    await ElMessageBox.confirm('确认删除字典项「' + row.dictLabel + '」？', '删除确认', { type: 'warning' })
  } catch (e) { return }
  await http.delete('/system/dict/data/' + row.id)
  ElMessage.success('已删除')
  const t = types.value.find((x) => x.dictType === curType.value)
  if (t) pick(t)
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-wrap { display: grid; grid-template-columns: 290px 1fr; gap: 12px; align-items: start; }
.tlist { display: flex; flex-direction: column; gap: 4px; max-height: 660px; overflow: auto; }
.titem {
  display: flex; align-items: center; justify-content: space-between;
  padding: 8px 10px; border-radius: 7px; cursor: pointer; border: 1px solid transparent;
}
.titem:hover { background: #f7f9fa; }
.titem.on { background: #e9f0f5; border-color: #c9dbe7; }
.tn { font-size: 12.5px; color: #1f2933; }
.tc { font-size: 11px; }
.edit { color: #98a2ab; font-size: 13px; }
</style>
