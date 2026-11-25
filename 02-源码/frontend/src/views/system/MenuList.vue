<template>
  <div class="page">
    <div class="card">
      <div class="sec-h">
        菜单管理
        <span>
          <el-button size="small" @click="expandAll = !expandAll">{{ expandAll ? '收起全部' : '展开全部' }}</el-button>
          <el-button type="primary" size="small" @click="openCreate">新增菜单</el-button>
        </span>
      </div>
      <div class="muted" style="font-size: 11.5px; margin-bottom: 10px">
        菜单按角色动态下发，登录接口返回该角色可见的菜单树；按钮权限对应 perms 字段。
      </div>
      <el-table
        ref="tableRef" :data="tree" v-loading="loading" border row-key="id"
        :default-expand-all="expandAll" :tree-props="{ children: 'children' }"
      >
        <el-table-column prop="menuName" label="菜单名称" min-width="180" />
        <el-table-column label="类型" width="82" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.type === 'DIR' ? '目录' : row.type === 'MENU' ? '菜单' : '按钮'" :override="row.type === 'DIR' ? 'info' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column prop="path" label="路由路径" min-width="140" />
        <el-table-column prop="component" label="组件" min-width="150" />
        <el-table-column prop="perms" label="权限标识" min-width="150" />
        <el-table-column label="排序" width="72" align="center">
          <template #default="{ row }">{{ row.sortNo }}</template>
        </el-table-column>
        <el-table-column label="显示" width="82" align="center">
          <template #default="{ row }">
            <el-switch :model-value="row.visible === 1" size="small" @change="(v) => toggle(row, v)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="132" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑菜单' : '新增菜单'" width="560px" destroy-on-close>
      <el-form :model="form" label-width="96px">
        <el-form-item label="上级菜单">
          <el-tree-select
            v-model="form.parentId" :data="dirOptions" check-strictly
            :props="{ label: 'menuName', children: 'children' }" node-key="id"
            placeholder="顶级菜单选 0" style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="菜单名称" required><el-input v-model="form.menuName" /></el-form-item>
        <el-form-item label="类型" required>
          <el-radio-group v-model="form.type">
            <el-radio value="DIR">目录</el-radio>
            <el-radio value="MENU">菜单</el-radio>
            <el-radio value="BUTTON">按钮</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="路由路径"><el-input v-model="form.path" placeholder="如 order-list" /></el-form-item>
        <el-form-item label="组件路径"><el-input v-model="form.component" placeholder="如 order/list" /></el-form-item>
        <el-form-item label="权限标识"><el-input v-model="form.perms" placeholder="如 order:list" /></el-form-item>
        <el-form-item label="图标"><el-input v-model="form.icon" placeholder="如 order" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sortNo" :min="0" style="width: 140px" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import StatusTag from '../../components/StatusTag.vue'

const tree = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const expandAll = ref(true)
const form = reactive({
  id: null, parentId: 0, menuName: '', path: '', component: '', perms: '', type: 'MENU', icon: '', sortNo: 10, visible: 1, status: 1
})

const dirOptions = computed(() => [{ id: 0, menuName: '顶级菜单', children: tree.value }])

async function load() {
  loading.value = true
  try {
    tree.value = await http.get('/system/menu/tree')
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, {
    id: null, parentId: 0, menuName: '', path: '', component: '', perms: '',
    type: 'MENU', icon: '', sortNo: 10, visible: 1, status: 1
  })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, parentId: row.parentId, menuName: row.menuName, path: row.path,
    component: row.component, perms: row.perms, type: row.type, icon: row.icon,
    sortNo: row.sortNo, visible: row.visible, status: row.status
  })
  dlg.value = true
}

async function save() {
  if (!form.menuName) return ElMessage.warning('请填写菜单名称')
  saving.value = true
  try {
    const body = { ...form }
    delete body.id
    if (form.id) await http.put('/system/menu/' + form.id, body)
    else await http.post('/system/menu', body)
    ElMessage.success('保存成功，相关角色重新登录后生效')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row, v) {
  await http.post('/system/menu/' + row.id + '/visible', { status: v ? 1 : 0 })
  ElMessage.success(v ? '已显示' : '已隐藏')
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('确认删除菜单「' + row.menuName + '」？子菜单会一并移除。', '删除确认', { type: 'warning' })
  } catch (e) { return }
  await http.delete('/system/menu/' + row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
