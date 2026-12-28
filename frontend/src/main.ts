import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router, { bootstrapRoutes, firstMenuPath } from './router'
import { useUserStore } from './stores/user'
import './styles.css'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

async function boot() {
  const user = useUserStore()
  if (user.token) {
    try {
      await user.loadMe()
      await user.loadMenus()
      bootstrapRoutes()
      const current = router.currentRoute.value
      if (current.path === '/login' || current.path === '/') {
        await router.replace(firstMenuPath())
      } else if (current.matched.length === 0) {
        await router.replace(current.fullPath)
      }
    } catch {
      user.logout()
    }
  }
  app.mount('#app')
}

boot()
