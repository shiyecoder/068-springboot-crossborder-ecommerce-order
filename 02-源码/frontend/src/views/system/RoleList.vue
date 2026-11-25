<template>
  <div class="page">
    <div class="card">
      <div class="sec-h">
        角色管理
        <span>
          <el-button size="small" @click="$router.push('/menu')">菜单管理</el-button>
          <el-button type="primary" size="small" @click="openCreate">新增角色</el-button>
        </span>
      </div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="roleName" label="角色名称" min-width="130" />
        <el-table-column prop="roleCode" label="角色编码" min-width="120" />
        <el-table-column label="数据范围" width="112" align="center">
          <template #default="{ row }">
            {{ row.dataScope === 'ALL' ? '全部数据' : row.dataScope === 'DEPT' ? '本部门' : '本人' }}
          </template>
        </el-table-column>
        <el-table-column label="已分配菜单" width="112" align="right">
          <template #default="{ row }">{{ row.menuCount }} 项</template>
        </el-table-column>
        <el-table-column label="状态" width="86" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status === 1 ? '启用' : '停用'" :override="row.status === 1 ? 'ok' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="200" />
        <el-table-column label="操作" width="196" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openAssign(row)">分配菜单</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑角色' : '新增角色'" width="480px" destroy-on-close>
      <el-form :model="form" label-width="92px">
        <el-form-item label="角色名称" required><el-input v-model="form.roleName" /></el-form-item>
        <el-form-item label="角色编码" required><el-input v-model="form.roleCode" placeholder="如 operator" /></el-form-item>
        <el-form-item label="数据范围" required>
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option label="全部数据" value="ALL" />
            <el-option label="本部门" value="DEPT" />
            <el-option label="本人" value="SELF" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" />
        </el-form-item>
        <el-form-item label="说明"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="drawer" title="为角色分配菜单" size="430px">
      <div class="asg-head">
        <span>角色：<b>{{ cur.roleName }}</b></span>
        <el-checkbox v-model="expandAll" @change="toggleExpand">展开全部</el-checkbox>
      </div>
      <div class="muted" style="font-size: 11.5px; margin-bottom: 8px">
        勾选后该角色登录即可看到对应菜单；「菜单管理」为系统内置维护入口，不在此处分配。
      </div>
      <el-tree
        ref="treeRef"
        :data="tree"
        show-checkbox
        node-key="id"
        :props="{ label: 'menuName', children: 'children' }"
        :default-expand-all="false"
        :expand-on-click-node="false"
        class="asg-tree"
      />
      <div class="asg-foot">
        <el-button @click="drawer = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAssign">保存分配</el-button>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../utils/http'
import StatusTag from '../../components/StatusTag.vue'

const rows = ref([])
const tree = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const drawer = ref(false)
const expandAll = ref(false)
const treeRef = ref(null)
const cur = ref({})
const form = reactive({ id: null, roleName: '', roleCode: '', dataScope: 'DEPT', status: 1, remark: '' })

/** 过滤掉「菜单管理」节点：它属于系统维护入口，不在分配范围内 */
function filterMenu(list) {
  return (list || [])
    .filter((m) => m.menuName !== '菜单管理' && m.path !== '/system-menu')
    .map((m) => ({ ...m, children: filterMenu(m.children) }))
}

async function load() {
  loading.value = true
  try {
    rows.value = await http.get('/system/role')
    tree.value = filterMenu(await http.get('/system/menu/tree'))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, { id: null, roleName: '', roleCode: '', dataScope: 'DEPT', status: 1, remark: '' })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, row)
  dlg.value = true
}

async function save() {
  if (!form.roleName || !form.roleCode) return ElMessage.warning('请填写角色名称与编码')
  saving.value = true
  try {
    const body = { ...form }
    delete body.id
    delete body.menuCount
    if (form.id) await http.put('/system/role/' + form.id, body)
    else await http.post('/system/role', body)
    ElMessage.success('保存成功')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('确认删除角色「' + row.roleName + '」？删除前请确认该角色下已无账号。', '删除确认', { type: 'warning' })
  } catch (e) { return }
  await http.delete('/system/role/' + row.id)
  ElMessage.success('已删除')
  load()
}

async function openAssign(row) {
  cur.value = row
  drawer.value = true
  const ids = await http.get('/system/role/' + row.id + '/menus')
  await nextTick()
  treeRef.value.setCheckedKeys([])
  // 只勾选叶子，父节点由组件自动置为半选，避免保存时把父级 id 混进来
  const leafIds = []
  const walk = (list) => (list || []).forEach((m) => {
    if (m.children && m.children.length) walk(m.children)
    else if (ids.includes(m.id)) leafIds.push(m.id)
  })
  walk(tree.value)
  treeRef.value.setCheckedKeys(leafIds)
}

function toggleExpand(v) {
  const nodes = treeRef.value.store._getAllNodes()
  nodes.forEach((n) => { n.expanded = v })
}

async function saveAssign() {
  const checked = treeRef.value.getCheckedKeys()
  const half = treeRef.value.getHalfCheckedKeys()
  saving.value = true
  try {
    await http.post('/system/role/' + cur.value.id + '/menus', [...half, ...checked])
    ElMessage.success('菜单分配已保存，该角色下次登录生效')
    drawer.value = false
    load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.asg-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 6px; }
.asg-tree { border: 1px solid #eef1f3; border-radius: 7px; padding: 8px; max-height: calc(100vh - 250px); overflow: auto; }
.asg-foot { display: flex; justify-content: flex-end; gap: 8px; margin-top: 14px; }
</style>
