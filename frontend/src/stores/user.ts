import { defineStore } from 'pinia'
import http from '@/api/http'

export interface MenuNode {
  id: number
  parentId: number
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
    user: null as any,
    stores: [] as any[],
    permissions: [] as string[],
    menus: [] as MenuNode[],
    currentStoreId: Number(localStorage.getItem('cp_store') || 0)
  }),
  getters: {
    isPlatform: (s) => !!s.user?.platformAdmin,
    isStoreScoped: (s) => Number(s.user?.dataScope || 5) >= 4,
    displayStore: (s) => s.stores.find((x) => Number(x.id) === Number(s.currentStoreId)) || s.stores[0] || null
  },
  actions: {
    async login(username: string, password: string, tenantCode?: string) {
      const data: any = await http.post('/auth/login', { username, password, tenantCode })
      this.token = data.token
      localStorage.setItem('cp_token', data.token)
      await this.loadMe()
      await this.loadMenus()
      if (!this.currentStoreId || !this.stores.some((s) => Number(s.id) === this.currentStoreId)) {
        this.currentStoreId = Number(this.stores[0]?.id || 0)
        localStorage.setItem('cp_store', String(this.currentStoreId))
      }
    },
    async loadMe() {
      const data: any = await http.get('/auth/me')
      this.user = data.user
      this.stores = data.stores || []
      this.permissions = data.permissions || []
      if (!this.currentStoreId && this.stores.length) {
        this.currentStoreId = Number(this.stores[0].id)
        localStorage.setItem('cp_store', String(this.currentStoreId))
      }
    },
    async loadMenus() {
      this.menus = ((await http.get('/auth/menus')) as any) || []
    },
    setStore(id: number) {
      this.currentStoreId = id
      localStorage.setItem('cp_store', String(id))
      location.reload()
    },
    hasPerm(code: string) {
      if (this.isPlatform) return true
      return this.permissions.includes(code)
    },
    logout() {
      this.token = ''
      this.user = null
      this.stores = []
      this.menus = []
      this.permissions = []
      localStorage.removeItem('cp_token')
      location.hash = '#/login'
    }
  }
})
