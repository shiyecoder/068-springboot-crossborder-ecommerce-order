import { createRouter, createWebHistory } from 'vue-router'
import { isLogin } from '../utils/store'
import Layout from '../layout/Layout.vue'

/**
 * 路由表与后端 sys_menu.component 一一对应（登录返回 menus 里的 component 字段），
 * 侧边栏按登录返回的菜单树渲染，前端不再硬编码角色菜单。
 */
const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', component: () => import('../views/dashboard/Dashboard.vue'), meta: { title: '数据看板' } },
      { path: 'stat-route', component: () => import('../views/stat/RouteStat.vue'), meta: { title: '航线时效报表' } },

      { path: 'sku-list', component: () => import('../views/sku/SkuList.vue'), meta: { title: '跨境商品SKU' } },
      { path: 'warehouse', component: () => import('../views/warehouse/WarehouseList.vue'), meta: { title: '海外仓档案' } },
      { path: 'stock-board', component: () => import('../views/stock/StockBoard.vue'), meta: { title: '库存看板' } },
      { path: 'replenish', component: () => import('../views/stock/Replenish.vue'), meta: { title: '补货申请' } },

      { path: 'order-list', component: () => import('../views/order/OrderList.vue'), meta: { title: '跨境订单' } },
      { path: 'order/:id', component: () => import('../views/order/OrderDetail.vue'), meta: { title: '订单详情' } },
      { path: 'customs-list', component: () => import('../views/customs/CustomsList.vue'), meta: { title: '报关单' } },
      { path: 'customs/:id', component: () => import('../views/customs/CustomsDetail.vue'), meta: { title: '报关单详情' } },

      { path: 'rate', component: () => import('../views/rate/RateList.vue'), meta: { title: '汇率管理' } },
      { path: 'track', component: () => import('../views/track/TrackList.vue'), meta: { title: '物流跟踪' } },
      { path: 'return-list', component: () => import('../views/returns/ReturnList.vue'), meta: { title: '退件处理' } },
      { path: 'risk', component: () => import('../views/risk/RiskScore.vue'), meta: { title: '订单风险评分' } },
      { path: 'risk-rule', component: () => import('../views/risk/RiskRule.vue'), meta: { title: '评分规则配置' } },
      { path: 'risk-calc', component: () => import('../views/risk/RiskSnapshot.vue'), meta: { title: '计算留痕' } },

      { path: 'user', component: () => import('../views/system/UserList.vue'), meta: { title: '用户管理' } },
      { path: 'role', component: () => import('../views/system/RoleList.vue'), meta: { title: '角色管理' } },
      { path: 'menu', component: () => import('../views/system/MenuList.vue'), meta: { title: '菜单管理', hide: true } },
      { path: 'dict', component: () => import('../views/system/DictList.vue'), meta: { title: '字典管理' } },
      { path: 'log', component: () => import('../views/system/LogList.vue'), meta: { title: '操作日志' } },

      { path: 'message', component: () => import('../views/mine/Message.vue'), meta: { title: '站内消息' } },
      { path: 'profile', component: () => import('../views/mine/Profile.vue'), meta: { title: '个人资料' } },

      // 买家门户
      { path: 'my-orders', component: () => import('../views/portal/MyOrders.vue'), meta: { title: '我的订单' } },

      // 5 个角色工作台（配置驱动，共用一个组件；路径与 sys_menu 的 wb-* 对齐）
      { path: 'wb-ops', component: () => import('../views/Workbench.vue'), props: { kind: 'ops' }, meta: { title: '运营工作台' } },
      { path: 'wb-warehouse', component: () => import('../views/Workbench.vue'), props: { kind: 'warehouse' }, meta: { title: '仓库作业台' } },
      { path: 'wb-customs', component: () => import('../views/Workbench.vue'), props: { kind: 'customs' }, meta: { title: '报关工作台' } },
      { path: 'wb-finance', component: () => import('../views/Workbench.vue'), props: { kind: 'finance' }, meta: { title: '财务工作台' } },
      { path: 'wb-logistics', component: () => import('../views/Workbench.vue'), props: { kind: 'logistics' }, meta: { title: '物流跟单台' } },
      { path: 'wb/:kind', component: () => import('../views/Workbench.vue'), meta: { title: '工作台' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({ history: createWebHistory(), routes })

router.beforeEach((to) => {
  if (to.meta.public) return true
  // 必须读 localStorage，不能只读 store 快照
  if (!isLogin()) return { path: '/login', query: { redirect: to.fullPath } }
  return true
})

export default router
