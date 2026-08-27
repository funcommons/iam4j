import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'remixicon/fonts/remixicon.css'
import App from './App.vue'
import router from './router'
import i18n from './locales'
import { setAuthStoreGetter, setRedirectToLogin } from './api/request'
import { useUserStore } from './store/user'
import './style.css'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(i18n)
app.use(ElementPlus)

// userStore 懒注入请求层（避免 store → api → store 循环依赖）
setAuthStoreGetter(() => useUserStore())
// 401 无法续期时统一跳登录（带 redirect 回跳）
setRedirectToLogin(() => {
  const route = router.currentRoute.value
  if (route.name === 'Login') return // 已在登录页，避免 redirect 嵌套
  router.push({ name: 'Login', query: { redirect: route.fullPath } })
})

app.mount('#app')
