/**
 * 「当前操作人」的存取
 * 后端没有登录系统，本地只是记住「我现在扮演哪个成员」。
 * 审批、结算时页面把这个 memberId 作为 operatorId 传给后端，
 * 由后端校验「不能自己批自己」「必须是指定审批人」。
 */
const KEY = 'currentMember'

export function setCurrentMember(member) {
  localStorage.setItem(KEY, JSON.stringify(member))
}

export function currentMember() {
  try {
    return JSON.parse(localStorage.getItem(KEY) || 'null')
  } catch (e) {
    return null
  }
}

export function operatorId() {
  return currentMember()?.memberId ?? 1
}

// 下面三个名字沿用工程里已有的写法，避免每个页面都改一遍
export function setToken(member) { setCurrentMember(member) }
export function getToken() { return localStorage.getItem(KEY) }
export function clearToken() { localStorage.removeItem(KEY) }

export function isLoggedIn() {
  return !!currentMember()
}
