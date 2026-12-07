import { defineStore } from 'pinia'
import service, { clearAuth } from '@/api/request'

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: localStorage.getItem('accessToken') || '',
    refreshToken: localStorage.getItem('refreshToken') || '',
    userInfo: {} as any,
    roles: [] as any[],
    perms: [] as string[],
    menus: [] as any[],
    routesLoaded: false
  }),
  actions: {
    async login(form: { username: string; password: string; uuid?: string; captcha?: string }) {
      const res: any = await service.post('/auth/login', form)
      const { accessToken, refreshToken } = res.data
      this.accessToken = accessToken
      this.refreshToken = refreshToken
      localStorage.setItem('accessToken', accessToken)
      localStorage.setItem('refreshToken', refreshToken)
    },
    async loadProfile() {
      const res: any = await service.get('/auth/me')
      this.userInfo = res.data.user
      this.roles = res.data.roles || []
      this.perms = res.data.perms || []
    },
    async loadMenus() {
      const res: any = await service.get('/auth/menus')
      this.menus = res.data || []
    },
    hasPerm(perm: string) {
      return this.perms.includes(perm)
    },
    reset() {
      clearAuth()
      this.accessToken = ''
      this.refreshToken = ''
      this.userInfo = {}
      this.roles = []
      this.perms = []
      this.menus = []
      this.routesLoaded = false
    },
    async logout() {
      try {
        await service.post('/auth/logout')
      } catch {
        // ignore
      }
      this.reset()
    }
  }
})