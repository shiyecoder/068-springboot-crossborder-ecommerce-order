<template>
  <div class="page">
    <div class="grid2u">
      <div class="card">
        <div class="sec-h">基本资料 <span class="sub">头像与资料修改后右上角同步显示</span></div>
        <div class="pf-top">
          <ImageUpload v-model="form.avatar" biz-type="avatar" :size="92" tip="建议 1024x1024" />
          <div class="pf-brief">
            <div class="pf-name">{{ user.realName || user.username }}</div>
            <div class="muted">{{ roleName }} · {{ user.deptName || '—' }}</div>
            <div class="muted" style="font-size: 11.5px">账号 {{ user.username }}</div>
          </div>
        </div>

        <el-form :model="form" label-width="88px" style="margin-top: 16px">
          <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="form.phone" maxlength="11" /></el-form-item>
          <el-form-item label="邮箱"><el-input v-model="form.email" /></el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
          </el-form-item>
        </el-form>

        <el-divider content-position="left">修改密码</el-divider>
        <el-form ref="pwdRef" :model="pwd" :rules="rules" label-width="88px">
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="pwd.oldPassword" type="password" show-password />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="pwd.newPassword" type="password" show-password placeholder="8-20 位" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirm">
            <el-input v-model="pwd.confirm" type="password" show-password />
          </el-form-item>
          <el-form-item>
            <el-button :loading="saving" @click="savePassword">修改密码</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="card">
        <div class="sec-h">账号信息</div>
        <div class="desc-list" style="grid-template-columns: 92px 1fr">
          <span class="lb">账号</span><span class="vl">{{ user.username }}</span>
          <span class="lb">姓名</span><span class="vl">{{ user.realName }}</span>
          <span class="lb">角色</span><span class="vl">{{ roleName }}</span>
          <span class="lb">数据范围</span><span class="vl">{{ dataScope }}</span>
          <span class="lb">部门</span><span class="vl">{{ user.deptName || '—' }}</span>
          <span class="lb">手机号</span><span class="vl">{{ user.phone || '—' }}</span>
          <span class="lb">邮箱</span><span class="vl">{{ user.email || '—' }}</span>
          <span class="lb">信用分</span><span class="vl">{{ user.creditScore ?? '—' }}</span>
          <span class="lb">创建时间</span><span class="vl">{{ fmtTime(user.createTime) }}</span>
        </div>

        <div class="sec-h" style="margin-top: 18px">我的权限</div>
        <div class="perms">
          <el-tag v-for="p in perms" :key="p" size="small" effect="plain" class="ptag">{{ p }}</el-tag>
          <span v-if="!perms.length" class="muted" style="font-size: 12px">暂无权限标识</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'
import { store, setAuth } from '../../utils/store'
import ImageUpload from '../../components/ImageUpload.vue'

const user = ref({})
const roleName = ref('')
const dataScope = ref('')
const perms = ref([])
const saving = ref(false)
const pwdRef = ref(null)
const form = reactive({ realName: '', phone: '', email: '', avatar: '' })
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const rules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [{ required: true, min: 8, max: 20, message: '新密码 8-20 位', trigger: 'blur' }],
  confirm: [{
    validator: (r, v, cb) => (v === pwd.newPassword ? cb() : cb(new Error('两次输入不一致'))),
    trigger: 'blur'
  }]
}

async function load() {
  const d = await http.get('/me')
  user.value = d.user || {}
  roleName.value = d.roleName || ''
  dataScope.value = d.dataScope || ''
  perms.value = d.perms || store.perms || []
  Object.assign(form, {
    realName: user.value.realName || '',
    phone: user.value.phone || '',
    email: user.value.email || '',
    avatar: user.value.avatar || ''
  })
}

async function saveProfile() {
  saving.value = true
  try {
    await http.put('/me/profile', { ...form })
    // 同步本地会话与顶栏头像
    const merged = { ...store.user, ...form }
    store.user = merged
    localStorage.setItem('cb_user', JSON.stringify(merged))
    ElMessage.success('资料已更新')
    load()
  } finally {
    saving.value = false
  }
}

async function savePassword() {
  try {
    await pwdRef.value.validate()
  } catch (e) { return }
  saving.value = true
  try {
    await http.put('/me/password', { oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    ElMessage.success('密码已修改，请重新登录')
    pwd.oldPassword = ''
    pwd.newPassword = ''
    pwd.confirm = ''
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.pf-top { display: flex; gap: 16px; align-items: center; }
.pf-brief { display: flex; flex-direction: column; gap: 2px; }
.pf-name { font-size: 16px; font-weight: 600; color: #12334f; }
.perms { display: flex; flex-wrap: wrap; gap: 6px; }
.ptag { font-size: 11px; }
</style>
