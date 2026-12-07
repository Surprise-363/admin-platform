import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const modules = import.meta.glob('../views/**/*.vue')

function buildRoutes(menus: any[]) {
  const result: any[] = []
  const walk = (list: any[]) => {
    for (const menu of list || []) {
      if (menu.type === 'C' && menu.component) {
        const key = `../views/${menu.component}.vue`
        const component = modules[key]
        if (!component) {
          console.warn('未找到页面组件:', key)
          continue
        }
        result.push({
          path: menu.path,
          name: menu.path,
          component,
          meta: { title: menu.name, icon: menu.icon, perms: menu.perms }
        })
      }
      if (menu.children?.length) {
        walk(menu.children)
      }
    }
  }
  walk(menus)
  return result
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'Login',
      component: () => import('../views/login/index.vue')
    },
    {
      path: '/',
      name: 'Layout',
      component: () => import('../layout/index.vue'),
      redirect: '/dashboard',
      children: []
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'NotFound',
      component: () => import('../views/error/404.vue')
    }
  ]
})

router.beforeEach(async (to) => {
  const store = useUserStore()
  if (to.path === '/login') {
    return store.accessToken ? '/' : true
  }
  if (!store.accessToken) {
    return '/login'
  }
  if (!store.routesLoaded) {
    try {
      await store.loadProfile()
      await store.loadMenus()
      const routes = buildRoutes(store.menus)
      routes.forEach((route) => router.addRoute('Layout', route))
      store.routesLoaded = true
      if (to.path === '/') {
        return { path: '/dashboard', replace: true }
      }
      return { path: to.fullPath, replace: true }
    } catch (e) {
      store.reset()
      return '/login'
    }
  }
  return true
})

export default router