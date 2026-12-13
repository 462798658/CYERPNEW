import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as Icons from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import './styles.css'
import App from './App.vue'
import router, { bootstrapRoutes } from './router'
import { useUserStore } from './stores/user'

async function main() {
  const app = createApp(App)
  const pinia = createPinia()
  app.use(pinia)
  app.use(ElementPlus, { locale: zhCn })
  for (const [name, comp] of Object.entries(Icons)) {
    app.component(name, comp as any)
  }
  const user = useUserStore(pinia)
  if (user.token) {
    try {
      await user.loadMe()
      await bootstrapRoutes()
    } catch (e) {
      user.logout(false)
    }
  }
  app.use(router)
  await router.isReady()
  if (!user.token && location.hash !== '#/login') {
    router.replace('/login')
  }
  app.mount('#app')
}

main()
