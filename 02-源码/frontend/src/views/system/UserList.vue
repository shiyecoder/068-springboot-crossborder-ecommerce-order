<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="q.keyword" placeholder="账号 / 姓名 / 手机号" clearable @keyup.enter="load(1)" />
        <el-select v-model="q.roleId" placeholder="角色" clearable>
          <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
        </el-select>
        <el-select v-model="q.status" placeholder="状态" clearable>
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <span class="grow"></span>
        <el-button type="primary" plain @click="openCreate">新增用户</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">用户管理 <span class="sub">共 {{ total }} 个账号，按角色加载菜单与按钮权限</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column label="头像" width="66" align="center">
          <template #default="{ row }">
            <img v-if="row.avatar" :src="row.avatar" class="thumb ava" alt="头像" />
            <div v-else class="thumb ava fb">{{ (row.realName || 'U').slice(0, 1) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="username" label="账号" min-width="112" />
        <el-table-column prop="realName" label="姓名" min-width="96" />
        <el-table-column prop="roleName" label="角色" min-width="112" />
        <el-table-column prop="deptName" label="部门" min-width="102" />
        <el-table-column prop="phone" label="手机号" min-width="124" />
        <el-table-column prop="email" label="邮箱" min-width="180" />
        <el-table-column label="数据范围" width="96" align="center">
          <template #default="{ row }">{{ row.dataScope === 'ALL' ? '全部' : row.dataScope === 'DEPT' ? '本部门' : '本人' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="82" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.status === 1 ? '启用' : '停用'" :override="row.status === 1 ? 'ok' : 'n'" />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="140">
          <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="196" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
            <el-button link type="primary" @click="resetPwd(row)">重置密码</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑用户' : '新增用户'" width="620px" destroy-on-close>
      <el-form :model="form" label-width="92px">
        <el-row :gutter="14">
          <el-col :span="12"><el-form-item label="账号" required><el-input v-model="form.username" :disabled="!!form.id" placeholder="3-20 位" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="姓名" required><el-input v-model="form.realName" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="手机号" required><el-input v-model="form.phone" maxlength="11" placeholder="11 位手机号" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="角色" required>
              <el-select v-model="form.roleId" style="width: 100%">
                <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12"><el-form-item label="部门"><el-input v-model="form.deptName" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item></el-col>
          <el-col v-if="!form.id" :span="12"><el-form-item label="初始密码"><el-input v-model="form.password" placeholder="默认 123456" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="头像">
              <ImageUpload v-model="form.avatar" biz-type="avatar" :size="88" tip="1024x1024，jpg/png" />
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
import { fmtTime } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'
import ImageUpload from '../../components/ImageUpload.vue'

const rows = ref([])
const total = ref(0)
const roles = ref([])
const loading = ref(false)
const saving = ref(false)
const dlg = ref(false)
const q = reactive({ page: 1, size: 10, keyword: '', roleId: '', status: '' })
const form = reactive({
  id: null, username: '', password: '123456', realName: '', phone: '', email: '',
  avatar: '', deptName: '', roleId: null, status: 1
})

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.keyword) params.keyword = q.keyword
    if (q.roleId) params.roleId = q.roleId
    if (q.status !== '') params.status = q.status
    const data = await http.get('/system/user/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function reset() {
  q.keyword = ''
  q.roleId = ''
  q.status = ''
  load(1)
}

function openCreate() {
  Object.assign(form, {
    id: null, username: '', password: '123456', realName: '', phone: '', email: '',
    avatar: '', deptName: '', roleId: (roles.value[0] || {}).id || null, status: 1
  })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, username: row.username, password: '', realName: row.realName, phone: row.phone,
    email: row.email, avatar: row.avatar, deptName: row.deptName, roleId: row.roleId, status: row.status
  })
  dlg.value = true
}

async function save() {
  if (!form.username || !form.realName) return ElMessage.warning('请填写账号与姓名')
  if (!/^1\d{10}$/.test(form.phone || '')) return ElMessage.warning('手机号需为 11 位')
  if (!form.roleId) return ElMessage.warning('请选择角色')
  saving.value = true
  try {
    const body = { ...form }
    delete body.id
    if (form.id) await http.put('/system/user/' + form.id, body)
    else await http.post('/system/user', body)
    ElMessage.success('保存成功')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  await http.post('/system/user/' + row.id + '/status', { status: row.status === 1 ? 0 : 1 })
  ElMessage.success('状态已更新')
  load()
}

async function resetPwd(row) {
  try {
    await ElMessageBox.confirm('确认将「' + row.realName + '」的密码重置为 123456？', '重置密码', { type: 'warning' })
  } catch (e) { return }
  await http.post('/system/user/' + row.id + '/reset-password')
  ElMessage.success('密码已重置为 123456')
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('确认删除账号「' + row.username + '」？', '删除确认', { type: 'warning' })
  } catch (e) { return }
  await http.delete('/system/user/' + row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  roles.value = await http.get('/system/role')
  load()
})
</script>

<style scoped>
.ava { border-radius: 50%; }
.fb { background: #12334f; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 13px; }
</style>
