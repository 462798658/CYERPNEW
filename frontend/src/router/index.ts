import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import Login from '@/views/Login.vue'
import AppLayout from '@/layout/AppLayout.vue'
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
import StoreAreas from '@/views/StoreAreas.vue'
import StoreTables from '@/views/StoreTables.vue'
import StoreCategories from '@/views/StoreCategories.vue'
import DishList from '@/views/DishList.vue'
import ComboList from '@/views/ComboList.vue'
import PracticeList from '@/views/PracticeList.vue'
import UnitList from '@/views/UnitList.vue'
import SpecList from '@/views/SpecList.vue'
import BadgeList from '@/views/BadgeList.vue'
import EatWayList from '@/views/EatWayList.vue'
import MustOrderList from '@/views/MustOrderList.vue'
import { useUserStore, type MenuNode } from '@/stores/user'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/login', component: Login },
    { path: '/', name: 'root', component: AppLayout }
  ]
})

function resolveComponent(component: string): { comp: any; props: any } {
  if (!component) return { comp: Placeholder, props: {} }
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
  if (component === 'store-areas') return { comp: StoreAreas, props: {} }
  if (component === 'store-tables') return { comp: StoreTables, props: {} }
  if (component === 'store-categories') return { comp: StoreCategories, props: {} }
  if (component === 'store-dishes') return { comp: DishList, props: {} }
  if (component === 'store-combos') return { comp: ComboList, props: {} }
  if (component === 'store-practices') return { comp: PracticeList, props: {} }
  if (component === 'store-units') return { comp: UnitList, props: {} }
  if (component === 'store-specs') return { comp: SpecList, props: {} }
  if (component === 'store-badges') return { comp: BadgeList, props: {} }
  if (component === 'store-eat-ways') return { comp: EatWayList, props: {} }
  if (component === 'store-must-orders') return { comp: MustOrderList, props: {} }
  if (component === 'stores') return { comp: CrudPage, props: { resource: 'sys_store', filters: {} } }
  if (component.startsWith('report:')) {
    return { comp: ReportPage, props: { code: component.slice(7) } }
  }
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
  return { comp: Placeholder, props: {} }
}

export function flattenMenus(nodes: MenuNode[], out: MenuNode[] = []): MenuNode[] {
  for (const n of nodes) {
    if (n.type === 2 && n.path) out.push(n)
    if (n.children?.length) flattenMenus(n.children, out)
  }
  return out
}

export function bootstrapRoutes() {
  const user = useUserStore()
  for (const menu of flattenMenus(user.menus)) {
    const { comp, props } = resolveComponent(menu.component)
    const path = menu.path.replace(/^\//, '')
    if (router.hasRoute(`menu-${menu.id}`)) continue
    router.addRoute('root', {
      path,
      name: `menu-${menu.id}`,
      component: comp,
      props,
      meta: { title: menu.name, perm: menu.perm }
    })
  }
}

export function firstMenuPath(): string {
  const user = useUserStore()
  const first = flattenMenus(user.menus)[0]
  return first?.path || '/dashboard'
}

export default router
