import { reactive } from 'vue'

const TOKEN_KEY = 'saas_token'
const USER_KEY = 'saas_user'

export const auth = reactive({
  token: localStorage.getItem(TOKEN_KEY) || '',
  user: JSON.parse(localStorage.getItem(USER_KEY) || 'null'),

  setToken(token) {
    this.token = token
    localStorage.setItem(TOKEN_KEY, token)
  },

  /** user 是 /auth/me 的返回：userId / tenantId / deptId / roles / perms / menus / dataScope */
  setUser(user) {
    this.user = user
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  },

  reset() {
    this.token = ''
    this.user = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  },

  /** 按钮级权限判断 */
  hasPerm(code) {
    return !!this.user?.perms?.includes(code)
  }
})
