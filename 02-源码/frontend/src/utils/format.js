/**
 * 全局时间/金额格式化（需求第 9 条：全系统统一调用，禁止各页面自己拼字符串）。
 * 后端返回 ISO 字符串（2026-11-01T10:00:00）或纯日期（2026-11-01）。
 */
function pad(n) {
  return n < 10 ? '0' + n : '' + n
}

export function fmtTime(v) {
  if (!v) return '-'
  if (typeof v === 'string' && v.length >= 19) {
    return v.slice(0, 10) + ' ' + v.slice(11, 19)
  }
  if (typeof v === 'string' && v.length === 10) return v + ' 00:00:00'
  const d = new Date(v)
  if (isNaN(d.getTime())) return String(v)
  return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()) +
    ' ' + pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds())
}

export function fmtDate(v) {
  if (!v) return '-'
  return fmtTime(v).slice(0, 10)
}

export function fmtShort(v) {
  if (!v) return '-'
  return fmtTime(v).slice(0, 16)
}

/** 金额：千分位 + 两位小数，默认人民币 */
export function money(v, symbol) {
  if (v === null || v === undefined || v === '') return '-'
  const n = Number(v)
  if (isNaN(n)) return String(v)
  return (symbol === undefined ? '¥' : symbol) + n.toLocaleString('zh-CN', {
    minimumFractionDigits: 2, maximumFractionDigits: 2
  })
}

export function num(v) {
  if (v === null || v === undefined || v === '') return '-'
  const n = Number(v)
  return isNaN(n) ? String(v) : n.toLocaleString('zh-CN')
}

const DICT = {
  // 订单
  待审核: 'warn', 待报关: 'info', 清关中: 'info', 运输中: 'info', 已签收: 'ok', 已退件: 'bad',
  // 报关
  待申报: 'warn', 已申报: 'info', 查验中: 'warn', 已放行: 'ok', 已退单: 'bad',
  // 退件
  待确认: 'warn', 退回中: 'info', 已入仓: 'ok', 已重发: 'ok', 已销毁: 'n',
  // 补货
  待审核发货: 'warn', 已发出: 'info', 已到仓: 'ok', 差异待处理: 'bad',
  // 风险等级
  A: 'ok', B: 'warn', C: 'warn', D: 'bad'
}

/** 状态 → 语义色（颜色只是辅助，标签必须同时显示中文） */
export function statusType(status) {
  return DICT[status] || 'n'
}

/** 通用下载：把表格数据导出为 CSV（带 BOM，Excel 打开不乱码） */
export function toCsv(filename, rows) {
  const csv = rows.map((r) => r.map((c) => '"' + String(c === null || c === undefined ? '' : c).replace(/"/g, '""') + '"').join(',')).join('\r\n')
  const blob = new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = filename
  a.click()
  URL.revokeObjectURL(a.href)
}
