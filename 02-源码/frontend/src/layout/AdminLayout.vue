<template>
  <div class="app">
    <!-- 左侧菜单 220px -->
    <aside class="side">
      <div class="brand">
        <span class="logo">CB</span>
        <div class="brand-txt">
          <b>跨境电商</b>
          <i>商品与订单管理</i>
        </div>
      </div>
      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="active"
          router
          background-color="#12334f"
          text-color="#c7d6e0"
          active-text-color="#ffffff"
          :collapse="false"
          class="side-menu"
        >
          <el-sub-menu v-for="g in menus" :key="g.id" :index="g.path || String(g.id)">
            <template #title>
              <el-icon><component :is="iconOf(g.icon)" /></el-icon>
              <span>{{ g.name }}</span>
            </template>
            <el-menu-item
              v-for="m in (g.children || [])"
              :key="m.id"
              :index="'/' + m.path"
            >
              {{ m.name }}
            </el-menu-item>
          </el-sub-menu>
        </el-menu>
      </el-scrollbar>
      <div class="side-foot">
        <span class="dot"></span> 数据口径：近 30 天
      </div>
    </aside>

    <!-- 右侧主区 -->
    <div class="main">
      <header class="top">
        <div class="top-left">
          <h1>{{ title }}</h1>
          <span class="crumb muted">首页 / {{ title }}</span>
        </div>
        <div class="top-right">
          <el-tooltip content="站内消息" placement="bottom">
            <el-badge :value="unread" :hidden="unread === 0" class="bell">
              <el-button text circle @click="$router.push('/message')">
                <el-icon :size="17"><Bell /></el-icon>
              </el-button>
            </el-badge>
          </el-tooltip>

          <el-dropdown trigger="click" @command="onCommand">
            <div class="user">
              <img v-if="avatar" :src="avatar" class="avatar" alt="头像" />
              <div v-else class="avatar avatar-fb">{{ (realName || 'U').slice(0, 1) }}</div>
              <div class="user-txt">
                <b>{{ realName }}</b>
                <i>{{ roleName }}</i>
              </div>
              <el-icon :size="12"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人资料</el-dropdown-item>
                <el-dropdown-item command="message">站内消息</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <section class="content">
        <router-view v-slot="{ Component }">
          <component :is="Component" :key="$route.fullPath" />
        </router-view>
      </section>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { store, clearAuth } from '../utils/store'
import http from '../utils/http'
import { ElMessageBox } from 'element-plus'
import * as EIcons from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const unread = ref(0)

const menus = computed(() => store.menus || [])
const active = computed(() => route.path)
const title = computed(() => route.meta.title || '工作台')
const realName = computed(() => store.user?.realName || store.user?.username || '未登录')
const roleName = computed(() => store.user?.roleName || store.roleCode || '')
const avatar = computed(() => store.user?.avatar || '')

/** 后端菜单 icon 是业务语义名，映射到 Element 图标；未知的走默认 */
const MAP = {
  dashboard: 'Odometer', chart: 'DataLine', plane: 'Promotion', sku: 'Goods',
  warehouse: 'House', stock: 'Box', trade: 'Tickets', risk: 'WarnTriangleFilled',
  system: 'Setting', mine: 'User', message: 'ChatDotRound', order: 'List',
  customs: 'Document', rate: 'Money', track: 'Van', returns: 'RefreshLeft',
  menu: 'Menu', role: 'Avatar', dict: 'Notebook', log: 'Tickets', profile: 'User'
}
const FALLBACK = ['Grid', 'Files', 'Folder', 'Collection']
function iconOf(name) {
  const key = MAP[name]
  if (key && EIcons[key]) return EIcons[key]
  const f = EIcons[FALLBACK[(name || '').length % FALLBACK.length]]
  return f || EIcons.Menu
}

async function loadUnread() {
  try {
    const d = await http.get('/system/message/unread')
    unread.value = Number(d?.count ?? d ?? 0) || 0
  } catch (e) {
    unread.value = 0
  }
}

async function onCommand(cmd) {
  if (cmd === 'profile') return router.push('/profile')
  if (cmd === 'message') return router.push('/message')
  if (cmd === 'logout') {
    try {
      await ElMessageBox.confirm('确认退出当前账号？', '退出登录', { type: 'warning' })
    } catch (e) {
      return
    }
    clearAuth()
    router.push('/login')
  }
}

onMounted(loadUnread)
</script>

<style scoped>
.app { display: flex; height: 100vh; overflow: hidden; }

/* 侧栏 */
.side {
  width: 220px; flex: 0 0 220px;
  background: #12334f;
  display: flex; flex-direction: column;
}
.brand {
  height: 56px; display: flex; align-items: center; gap: 9px;
  padding: 0 16px; border-bottom: 1px solid rgba(255, 255, 255, .08);
}
.logo {
  width: 28px; height: 28px; border-radius: 7px; background: #d9822b;
  color: #fff; font-weight: 800; font-size: 13px;
  display: flex; align-items: center; justify-content: center;
}
.brand-txt { display: flex; flex-direction: column; line-height: 1.25; }
.brand-txt b { color: #fff; font-size: 14px; letter-spacing: .5px; }
.brand-txt i { color: #8fa9ba; font-size: 10.5px; font-style: normal; }

.menu-scroll { flex: 1; overflow: hidden; }
.side-menu { border-right: none; padding: 8px 0; }
.side-menu :deep(.el-sub-menu__title) { height: 40px; line-height: 40px; font-size: 13px; }
.side-menu :deep(.el-menu-item) { height: 34px; line-height: 34px; font-size: 12.5px; padding-left: 46px !important; }
.side-menu :deep(.el-menu-item.is-active) {
  background: #1d4560 !important; font-weight: 600;
  border-left: 3px solid #d9822b; padding-left: 43px !important;
}
.side-menu :deep(.el-sub-menu.is-active > .el-sub-menu__title) { color: #fff; }
.side-foot {
  height: 34px; display: flex; align-items: center; gap: 6px;
  padding: 0 16px; font-size: 11px; color: #7f97a7;
  border-top: 1px solid rgba(255, 255, 255, .08);
}
.dot { width: 6px; height: 6px; border-radius: 50%; background: #2b7955; }

/* 顶栏 */
.main { flex: 1; display: flex; flex-direction: column; min-width: 0; }
.top {
  height: 56px; flex: 0 0 56px; background: #fff;
  border-bottom: 1px solid #e3e6e8;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 24px;
}
.top-left { display: flex; align-items: baseline; gap: 14px; }
.top-left h1 { margin: 0; font-size: 16px; font-weight: 600; color: #12334f; }
.crumb { font-size: 11.5px; }
.top-right { display: flex; align-items: center; gap: 14px; }
.bell { display: inline-flex; }
.user { display: flex; align-items: center; gap: 8px; cursor: pointer; outline: none; }
.avatar { width: 30px; height: 30px; border-radius: 50%; object-fit: cover; border: 1px solid #e3e6e8; }
.avatar-fb {
  background: #12334f; color: #fff; font-size: 12px;
  display: flex; align-items: center; justify-content: center;
}
.user-txt { display: flex; flex-direction: column; line-height: 1.2; }
.user-txt b { font-size: 12.5px; color: #1f2933; font-weight: 600; }
.user-txt i { font-size: 10.5px; color: #98a2ab; font-style: normal; }

.content { flex: 1; overflow: auto; padding: 18px 24px 22px; background: #f5f6f7; }
</style>
