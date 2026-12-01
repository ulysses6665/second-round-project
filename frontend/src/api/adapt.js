/**
 * 后端字段 → 页面字段 的唯一对照表
 *
 * 页面组件是早先按另一套接口写的，字段名和金额单位都不一样；
 * 现在模板统一按后端字段命名，转换集中放在这一个文件里。
 * 想看真实接口返回什么，打开浏览器「网络」面板看 /api/... 的原始响应即可。
 *
 * 后端金额一律是「整数元」（applyAmount / approveAmount / settledAmount），
 * 页面也统一按元显示，不做分与元的换算。
 */

const ROLE_TEXT = { MEMBER: '成员', TEACHER: '老师', FINANCE: '财务' }

export function roleText(role) {
  return ROLE_TEXT[role] || role || '未知'
}

export function memberName(members, id) {
  return members.find(m => m.memberId === id)?.name || ('成员 #' + id)
}

/** 金额统一保留两位小数显示 */
export function money(yuan) {
  return Number(yuan || 0).toFixed(2)
}

/** 一张申请单 */
export function toApp(a, members = []) {
  return {
    id: a.applicationId,
    project_id: a.projectId,
    title: a.purpose,
    applicant: memberName(members, a.memberId),
    status: a.status,
    reason: a.reason,

    amount: a.applyAmount,
    approved: a.approveAmount > 0 ? a.approveAmount : null,
    actual: a.settledAmount > 0 ? a.settledAmount : null,

    applicationId: a.applicationId,
    memberId: a.memberId,
    approvalRoute: a.approvalRoute
  }
}

/** 项目列表里的一项（卡片、下拉、管理员表格共用） */
export function toProject(p) {
  return {
    id: p.id,
    project_id: p.id,
    name: p.name,
    owner: '—',
    budget: p.total,
    available: p.available,
    frozen: p.frozen,
    used: p.used
  }
}

/** 经费卡片：后端 /projects 已经把三个罐子一起返回，不必再单独请求 */
export function toSummary(p) {
  return {
    project_id: p.id,
    budget: p.total,
    available: p.available,
    frozen: p.frozen,
    used: p.used
  }
}

/** 成员列表里的一项（管理员页叫「账号」） */
export function toUser(m) {
  const cap = m.role
    ? m.role.charAt(0) + m.role.slice(1).toLowerCase()
    : ''
  return {
    id: m.memberId,
    memberId: m.memberId,
    username: m.name,
    role: cap,
    roleRaw: m.role,
    studentId: m.studentId
  }
}
