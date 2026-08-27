import { defineStore } from 'pinia'
import { ref } from 'vue'

/** UI 态：侧栏折叠 + 语言（不含业务数据）。 */
export const useAppStore = defineStore('app', () => {
  const sidebarCollapsed = ref<boolean>(localStorage.getItem('iam4j:sidebar') === '1')
  const locale = ref<string>(localStorage.getItem('iam4j:locale') || 'zh-CN')

  function toggleSidebar() {
    sidebarCollapsed.value = !sidebarCollapsed.value
    localStorage.setItem('iam4j:sidebar', sidebarCollapsed.value ? '1' : '0')
  }

  function setLocale(l: string) {
    locale.value = l
    localStorage.setItem('iam4j:locale', l)
  }

  return { sidebarCollapsed, locale, toggleSidebar, setLocale }
})
