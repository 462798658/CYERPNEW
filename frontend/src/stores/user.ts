import { defineStore } from 'pinia'
import http from '@/api/http'

export interface MenuNode {
  id: string
  parentId: string
  name: string
  type: number
  perm: string
  path: string
  component: string
  icon: string
  children?: MenuNode[]
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('cp_token') || '',
    user: JSON.parse(localStorage.getItem('cp_user') || 'null') as any,
    stores: [] as any[],
    perms: [] as string[],
    menus: [] as MenuNode[],
    currentStoreId: Number(localStorage.getItem('cp_store') || 0) || 0
  }),
  getters: {
    isPlatform: (s) => !!s.user?.platformAdmin,
    isHq: (s) => !s.user?.platformAdmin && (s.user?.dataScope ?? 5) <= 2,
    displayStore: (s) => {
      if (s.currentStoreId > 0) return s.stores.find((x) => Number(x.id) === s.currentStoreId)
      return s.user?.storeId ? s.stores.find((x) => Number(x.id) === Number(s.user.storeId)) : null
    }
  },
  actions: {
    async login(username: string, password: string, tenantCode?: string) {
      const data: any = await http.post('/auth/login', { username, password, tenantCode })
      this.token = data.token
      localStorage.setItem('cp_token', data.token)
      this.user = data.user
      localStorage.setItem('cp_user', JSON.stringify(data.user))
      await this.loadMe()
    },
    async loadMe() {
      const data: any = await http.get('/auth/me')
      this.user = data.user
      this.stores = data.stores || []
      this.perms = data.permissions || []
      localStorage.setItem('cp_user', JSON.stringify(data.user))
      if (!this.currentStoreId || !this.stores.some((s) => Number(s.id) === this.currentStoreId)) {
        this.currentStoreId = Number(data.user.storeId || (this.stores[0]?.id ?? 0))
        localStorage.setItem('cp_store', String(this.currentStoreId))
      }
    },
    async loadMenus() {
      this.menus = (await http.get('/auth/menus')) as unknown as MenuNode[]
      return this.menus
    },
    setStore(id: number) {
      this.currentStoreId = id
      localStorage.setItem('cp_store', String(id))
    },
    hasPerm(code: string) {
      if (!code) return true
      if (this.user?.platformAdmin) return true
      return this.perms.includes(code)
    },
    logout(callApi = true) {
      if (callApi) http.post('/auth/logout').catch(() => {})
      this.token = ''
      this.user = null
      this.perms = []
      this.menus = []
      localStorage.removeItem('cp_token')
      localStorage.removeItem('cp_user')
    }
  }
})
