<template>
  <div class="lgn">
    <!-- 左：品牌区（背景为本地生成的跨境物流实景图，断网可用） -->
    <section class="lgn-left">
      <div class="lgn-bg"></div>
      <div class="lgn-left-in">
        <div class="lgn-brand">
          <span class="lgn-mark">CB</span>
          <span>CrossBorder OMS</span>
        </div>

        <h1 class="lgn-h1">跨境电商商品<br />与订单管理系统</h1>
        <p class="lgn-lead">
          从商品上架、跨境订单、报关清关到海外仓库存、物流轨迹与退件处理，
          一单到底的业务链路与可解释的风险评分。
        </p>

        <ul class="lgn-points">
          <li><b>23</b><span>业务与系统数据表</span></li>
          <li><b>7</b><span>角色权限体系</span></li>
          <li><b>5</b><span>风险评分因子</span></li>
        </ul>

        <div class="lgn-note">
          <el-icon><Promotion /></el-icon>
          <span>覆盖 US / DE / GB / JP / AU 五国海外仓，8 条主干航线时效基线</span>
        </div>
      </div>
    </section>

    <!-- 右：登录表单 -->
    <section class="lgn-right">
      <div class="lgn-card">
        <div class="lgn-card-h">
          <h2>账号登录</h2>
          <p class="muted">请使用企业分配的账号，登录后按角色加载菜单</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="submit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="账号" clearable>
              <template #prefix><el-icon><User /></el-icon></template>
            </el-input>
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" type="password" placeholder="密码" show-password>
              <template #prefix><el-icon><Lock /></el-icon></template>
            </el-input>
          </el-form-item>

          <div class="lgn-row">
            <el-checkbox v-model="remember">记住账号</el-checkbox>
            <span class="muted" style="font-size: 12px">忘记密码请联系系统管理员</span>
          </div>

          <el-button type="primary" class="lgn-btn" :loading="loading" @click="submit">登 录</el-button>
        </el-form>

        <div class="lgn-demo">
          <div class="lgn-demo-h">
            <span>演示账号（密码均为 123456）</span>
            <span class="muted">点击直接填入</span>
          </div>
          <div class="lgn-chips">
            <span v-for="d in demos" :key="d.u" class="chip" @click="fill(d)">
              {{ d.n }}<i>{{ d.u }}</i>
            </span>
          </div>
        </div>
      </div>

      <p class="lgn-foot muted">© 2026 CrossBorder OMS · 毕业设计演示系统 · 数据均为模拟数据</p>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../utils/http'
import { setAuth } from '../utils/store'

const router = useRouter()
const route = useRoute()
const formRef = ref(null)
const loading = ref(false)
const remember = ref(true)

const form = reactive({
  username: localStorage.getItem('cb_last_user') || 'admin',
  password: '123456'
})

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const demos = [
  { u: 'admin', n: '系统管理员' },
  { u: 'operator', n: '运营专员' },
  { u: 'wh01', n: '仓库管理员' },
  { u: 'customs01', n: '报关专员' },
  { u: 'finance01', n: '财务人员' },
  { u: 'logi01', n: '物流跟单' },
  { u: 'user', n: '普通买家' }
]

/** 各角色登录后的落地页：职员进工作台，买家进门户 */
const LANDING = {
  admin: '/dashboard',
  operator: '/wb/ops',
  warehouse: '/wb/warehouse',
  customs: '/wb/customs',
  finance: '/wb/finance',
  logistics: '/wb/logistics',
  buyer: '/my-orders'
}

function fill(d) {
  form.username = d.u
  form.password = '123456'
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    const data = await http.post('/auth/login', { username: form.username, password: form.password })
    setAuth(data)
    if (remember.value) localStorage.setItem('cb_last_user', form.username)
    ElMessage.success('欢迎回来，' + (data.user?.realName || data.user?.username))
    const target = route.query.redirect || LANDING[data.user?.roleCode] || '/dashboard'
    router.push(target)
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.lgn { min-height: 100vh; display: flex; background: #0c2538; }

/* 左侧品牌区 */
.lgn-left { position: relative; flex: 1.08; overflow: hidden; min-height: 100vh; }
.lgn-bg {
  position: absolute; inset: 0;
  background-image: url('/login-bg.jpg');
  background-size: cover;
  background-position: center;
  background-color: #0c2538;
}
.lgn-left::after {
  content: '';
  position: absolute; inset: 0;
  background: linear-gradient(148deg, rgba(12, 37, 56, .95) 0%, rgba(18, 51, 79, .86) 46%, rgba(18, 51, 79, .52) 100%);
}
.lgn-left-in {
  position: relative; z-index: 2;
  height: 100%; padding: 54px 64px;
  display: flex; flex-direction: column; justify-content: center;
  color: #eaf1f6;
}
.lgn-brand {
  display: flex; align-items: center; gap: 10px;
  font-size: 13px; letter-spacing: 2px; color: #a9c2d3;
  margin-bottom: 34px;
}
.lgn-mark {
  width: 32px; height: 32px; border-radius: 8px; background: #d9822b; color: #fff;
  font-weight: 800; font-size: 13px; letter-spacing: 0;
  display: flex; align-items: center; justify-content: center;
}
.lgn-h1 {
  font-size: 36px; line-height: 1.32; margin: 0 0 16px;
  font-weight: 700; letter-spacing: .5px; color: #fff;
}
.lgn-lead {
  font-size: 13.5px; line-height: 1.95; color: #bed2df;
  max-width: 460px; margin: 0 0 34px;
}
.lgn-points {
  list-style: none; padding: 0; margin: 0 0 36px;
  display: flex; gap: 44px;
}
.lgn-points li { display: flex; flex-direction: column; gap: 3px; }
.lgn-points b {
  font-size: 26px; font-weight: 700; color: #f0b46a;
  font-variant-numeric: tabular-nums; line-height: 1;
}
.lgn-points span { font-size: 11.5px; color: #9db6c7; }
.lgn-note {
  display: flex; align-items: center; gap: 7px;
  font-size: 12px; color: #8ea9bb;
  border-top: 1px solid rgba(255, 255, 255, .12);
  padding-top: 18px; max-width: 470px;
}

/* 右侧表单 */
.lgn-right {
  flex: .92; background: #f5f6f7;
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  padding: 40px 32px;
}
.lgn-card {
  width: 100%; max-width: 396px; background: #fff;
  border: 1px solid #e3e6e8; border-radius: 12px;
  padding: 30px 30px 24px;
  box-shadow: 0 2px 4px rgba(31, 41, 51, .05), 0 14px 40px rgba(18, 51, 79, .08);
  margin-bottom: 18px;
}
.lgn-card-h { margin-bottom: 22px; }
.lgn-card-h h2 { margin: 0 0 6px; font-size: 21px; font-weight: 700; color: #12334f; }
.lgn-card-h p { margin: 0; font-size: 12px; }
.lgn-row {
  display: flex; align-items: center; justify-content: space-between;
  margin: -4px 0 16px;
}
.lgn-btn {
  width: 100%; height: 42px; font-size: 14.5px; letter-spacing: 3px;
  border-radius: 7px; margin-bottom: 4px;
}
.lgn-demo { margin-top: 18px; border-top: 1px dashed #e3e6e8; padding-top: 14px; }
.lgn-demo-h {
  display: flex; justify-content: space-between; align-items: center;
  font-size: 11.5px; color: #5b6770; margin-bottom: 9px;
}
.lgn-demo-h .muted { font-size: 11px; }
.lgn-chips { display: flex; flex-wrap: wrap; gap: 7px; }
.chip {
  display: inline-flex; align-items: center; gap: 5px;
  padding: 4px 9px; border-radius: 13px;
  border: 1px solid #dbe2e7; background: #fafbfc;
  font-size: 11.5px; color: #2c6e8f; cursor: pointer;
  transition: all .15s;
}
.chip:hover { border-color: #12334f; background: #e9f0f5; color: #12334f; }
.chip i { font-style: normal; color: #98a2ab; font-size: 10.5px; }
.lgn-foot { font-size: 11px; margin: 0; }

@media (max-width: 1080px) {
  .lgn-left { display: none; }
  .lgn-right { flex: 1; }
}
</style>
