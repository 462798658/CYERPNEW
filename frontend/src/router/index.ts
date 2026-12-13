import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore, type MenuNode } from '@/stores/user'
import AppLayout from '@/layout/AppLayout.vue'
import Login from '@/views/Login.vue'
import Dashboard from '@/views/Dashboard.vue'
import CrudPage from '@/views/CrudPage.vue'
import ReportPage from '@/views/ReportPage.vue'
import Placeholder from '@/views/Placeholder.vue'
import Pos from '@/views/Pos.vue'
import Orders from '@/views/Orders.vue'
import Shift from '@/views/Shift.vue'
import DayClose from '@/views/DayClose.vue'
import BillPage from '@/views/BillPage.vue'
import Users from '@/views/Users.vue'
import Roles from '@/views/Roles.vue'
import Tenants from '@/views/Tenants.vue'
import O2o from '@/views/O2o.vue'
import Groupon from '@/views/Groupon.vue'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/login', name: 'login', component: Login },
    {
      path: '/',
      name: 'root',
      component: AppLayout,
      children: []
    },
    { path: '/:pathMatch(.*)*', name: 'notfound', component: Placeholder }
  ]
})

export function resolveComponent(component: string) {
  if (!component || component === 'placeholder') {
    return { comp: Placeholder, props: {} }
  }
  if (component === 'dashboard') return { comp: Dashboard, props: {} }
  if (component === 'pos') return { comp: Pos, props: {} }
  if (component === 'orders') return { comp: Orders, props: {} }
  if (component === 'shift') return { comp: Shift, props: {} }
  if (component === 'dayclose') return { comp: DayClose, props: {} }
  if (component === 'users') return { comp: Users, props: {} }
  if (component === 'roles') return { comp: Roles, props: {} }
  if (component === 'tenants') return { comp: Tenants, props: {} }
  if (component === 'o2o') return { comp: O2o, props: {} }
  if (component === 'groupon') return { comp: Groupon, props: {} }
  if (component === 'stores') return { comp: CrudPage, props: { resource: 'sys_store', filters: {} } }
  if (component.startsWith('crud:')) {
    const [resource, query] = component.slice(5).split('|')
    const filters: Record<string, any> = {}
    if (query) {
      query.split('&').forEach((kv) => {
        const [k, v] = kv.split('=')
        filters[k] = v
      })
    }
    if (resource === 'inv_bill') {
      return { comp: BillPage, props: { billType: Number(filters.billType || 2) } }
    }
    return { comp: CrudPage, props: { resource, filters } }
  }
  if (component.startsWith('report:')) {
    return { comp: ReportPage, props: { code: component.slice(7) } }
  }
  return { comp: Placeholder, props: {} }
}

function flatten(nodes: MenuNode[], out: MenuNode[] = []) {
  for (const n of nodes) {
    if (n.type === 2 && n.path) out.push(n)
    if (n.children?.length) flatten(n.children, out)
  }
  return out
}

export async function bootstrapRoutes() {
  const user = useUserStore()
  const menus = await user.loadMenus()
  const leaves = flatten(menus)
  router.getRoutes()
    .filter((r) => r.name && String(r.name).startsWith('m-'))
    .forEach((r) => router.removeRoute(r.name as string))
  const seen = new Set<string>()
  for (const leaf of leaves) {
    if (seen.has(leaf.path)) continue
    seen.add(leaf.path)
    const { comp, props } = resolveComponent(leaf.component)
    router.addRoute('root', {
      path: leaf.path,
      name: 'm-' + leaf.id,
      component: comp,
      props,
      meta: { title: leaf.name, perm: leaf.perm }
    })
  }
  if (!seen.has('/dashboard') && leaves.length) {
    // 没有首页权限时给一个兜底
    router.addRoute('root', {
      path: '/welcome',
      name: 'm-welcome',
      component: Dashboard,
      meta: { title: '经营概况' }
    })
  }
  user.menus = menus
  return leaves
}

export function firstMenuPath() {
  const user = useUserStore()
  const leaves = flatten(user.menus)
  return leaves[0]?.path || '/welcome'
}

export default router
