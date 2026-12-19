import { reactive } from 'vue'

const TOKEN_KEY = 'workorder_token'

/**
 * 登录态：token 放 localStorage，当前用户信息放内存。
 * 角色只有 ADMIN / AGENT / VIEWER 三种，页面据此显示/隐藏操作按钮。
 */
export const auth = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: null,

  setToken(token) {
    this.token = token || ''
    if (token) {
      localStorage.setItem(TOKEN_KEY, token)
    } else {
      localStorage.removeItem(TOKEN_KEY)
    }
  },

  setUser(user) {
    this.user = user
  },

  clear() {
    this.token = ''
    this.user = null
    localStorage.removeItem(TOKEN_KEY)
  },

  /** 能建单/接单/解决/关闭 */
  canWrite() {
    return ['ADMIN', 'AGENT'].includes(this.user?.role)
  },

  /** 只有管理员能删 */
  canDelete() {
    return this.user?.role === 'ADMIN'
  }
})
