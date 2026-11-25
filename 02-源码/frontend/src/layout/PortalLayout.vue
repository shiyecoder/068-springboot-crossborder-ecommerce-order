<template>
  <div class="portal">
    <header class="pnav">
      <div class="pnav-in">
        <div class="plogo" @click="$router.push('/my-orders')">
          <span class="mark">CB</span>
          <span class="ptxt">跨境优选 · 我的订单</span>
        </div>
        <nav class="plinks">
          <a
            v-for="it in flatMenus"
            :key="it.id"
            :class="{ on: $route.path === '/' + it.path }"
            @click="$router.push('/' + it.path)"
          >{{ it.name }}</a>
        </nav>
        <div class="pright">
          <el-badge :value="unread" :hidden="unread === 0">
            <a class="ic" @click="$router.push('/message')"><el-icon :size="16"><ChatDotRound /></el-icon></a>
          </el-badge>
          <div class="puser">
            <img v-if="avatar" :src="avatar" class="pavatar" alt="头像" />
            <div v-else class="pavatar pfb">{{ (realName || 'U').slice(0, 1) }}</div>
            <span>{{ realName }}</span>
          </div>
          <a class="quit" @click="logout">退出</a>
        </div>
      </div>
    </header>

    <main class="pbody">
      <div class="pwrap">
        <router-view v-slot="{ Component }">
          <component :is="Component" :key="$route.fullPath" />
        </router-view>
      </div>
    </main>

    <footer class="pfoot">
      <span>跨境电商商品与订单管理系统 · 毕业设计演示</span>
      <span class="muted">数据口径：近 30 天</span>
    </footer>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { store, clearAuth } from '../utils/store'
import http from '../utils/http'

const router = useRouter()
const unread = ref(0)

/** 门户侧导航：我的订单（门户自有页）+ 后端下发的个人中心菜单 */
const flatMenus = computed(() => {
  const out = [{ id: 'my-orders', name: '我的订单', path: 'my-orders' }]
  const walk = (list) => (list || []).forEach((m) => {
    if (m.children && m.children.length) walk(m.children)
    else if (m.path) out.push(m)
  })
  walk(store.menus)
  return out
})
const realName = computed(() => store.user?.realName || store.user?.username || '')
const avatar = computed(() => store.user?.avatar || '')

function logout() {
  clearAuth()
  router.push('/login')
}

onMounted(async () => {
  try {
    const d = await http.get('/system/message/unread')
    unread.value = Number(d?.count ?? d ?? 0) || 0
  } catch (e) { unread.value = 0 }
})
</script>

<style scoped>
.portal { min-height: 100vh; display: flex; flex-direction: column; background: #f5f6f7; }
.pnav {
  height: 64px; background: #fff; border-bottom: 1px solid #e3e6e8;
  position: sticky; top: 0; z-index: 20;
}
.pnav-in {
  max-width: 1200px; margin: 0 auto; height: 100%;
  display: flex; align-items: center; gap: 34px; padding: 0 20px;
}
.plogo { display: flex; align-items: center; gap: 9px; cursor: pointer; }
.mark {
  width: 30px; height: 30px; border-radius: 8px; background: #12334f; color: #fff;
  font-weight: 800; font-size: 13px; display: flex; align-items: center; justify-content: center;
}
.ptxt { font-size: 14.5px; font-weight: 600; color: #12334f; }
.plinks { display: flex; gap: 26px; flex: 1; }
.plinks a {
  font-size: 13.5px; color: #5b6770; cursor: pointer; padding: 4px 0;
  border-bottom: 2px solid transparent; transition: color .15s;
}
.plinks a:hover { color: #12334f; }
.plinks a.on { color: #12334f; font-weight: 600; border-bottom-color: #d9822b; }
.pright { display: flex; align-items: center; gap: 16px; }
.ic { color: #5b6770; display: inline-flex; cursor: pointer; }
.puser { display: flex; align-items: center; gap: 7px; font-size: 12.5px; color: #1f2933; }
.pavatar { width: 28px; height: 28px; border-radius: 50%; object-fit: cover; border: 1px solid #e3e6e8; }
.pfb { background: #12334f; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 12px; }
.quit { font-size: 12.5px; color: #98a2ab; cursor: pointer; }
.quit:hover { color: #b02a37; }
.pbody { flex: 1; }
.pwrap { max-width: 1200px; margin: 0 auto; padding: 20px 20px 28px; }
.pfoot {
  height: 52px; border-top: 1px solid #e3e6e8; background: #fff;
  display: flex; align-items: center; justify-content: space-between;
  padding: 0 40px; font-size: 11.5px; color: #5b6770;
}
</style>
