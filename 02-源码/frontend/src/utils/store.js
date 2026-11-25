import { reactive } from 'vue'

/** 读取 localStorage 快照（路由守卫必须直接读 localStorage，避免刷新后守卫拿到空 token 被弹回登录页） */
function ls(key, fallback) {
  try {
    const v = localStorage.getItem(key)
    return v ? JSON.parse(v) : fallback
  } catch (e) {
    return fallback
  }
}

export const store = reactive({
  token: localStorage.getItem('cb_token') || '',
  user: ls('cb_user', null),
  menus: ls('cb_menus', []),
  perms: ls('cb_perms', []),
  roleCode: localStorage.getItem('cb_role') || ''
})

/** 登录成功后写入会话 */
export function setAuth(data) {
  store.token = data.token
  store.user = data.user
  store.menus = data.menus || []
  store.perms = data.perms || []
  store.roleCode = data.user?.roleCode || ''
  localStorage.setItem('cb_token', data.token)
  localStorage.setItem('cb_user', JSON.stringify(data.user || {}))
  localStorage.setItem('cb_menus', JSON.stringify(data.menus || []))
  localStorage.setItem('cb_perms', JSON.stringify(data.perms || []))
  localStorage.setItem('cb_role', store.roleCode)
}

export function clearAuth() {
  store.token = ''
  store.user = null
  store.menus = []
  store.perms = []
  store.roleCode = ''
  ;['cb_token', 'cb_user', 'cb_menus', 'cb_perms', 'cb_role'].forEach((k) => localStorage.removeItem(k))
}

export function isLogin() {
  return !!localStorage.getItem('cb_token')
}

/** 按钮权限：admin 账号后端返回 *:* 时全部放行 */
export function hasPerm(code) {
  if (!code) return true
  const perms = ls('cb_perms', [])
  return perms.includes('*:*') || perms.includes(code)
}

/** 买家（普通用户）走前台门户，其余角色走后台管理；角色键缺失时回退读用户快照 */
export function isPortal() {
  const role = localStorage.getItem('cb_role') || (ls('cb_user', {}) || {}).roleCode || store.roleCode || ''
  return role === 'buyer'
}
