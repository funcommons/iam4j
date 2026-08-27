<template>
  <el-container class="app-layout">
    <el-aside :width="appStore.sidebarCollapsed ? '64px' : '210px'" class="sidebar">
      <div class="logo" data-testid="app-logo">
        <i class="ri-shield-keyhole-line" />
        <span v-if="!appStore.sidebarCollapsed">iam4j 控制台</span>
      </div>
      <el-menu
        :default-active="route.path"
        :collapse="appStore.sidebarCollapsed"
        router
        background-color="#001529"
        text-color="#a6adb4"
        active-text-color="#fff"
      >
        <el-menu-item index="/">
          <i class="ri-dashboard-line" /><span>概览</span>
        </el-menu-item>
        <el-menu-item index="/users">
          <i class="ri-user-line" /><span>用户管理</span>
        </el-menu-item>
        <el-menu-item index="/realname">
          <i class="ri-file-shield-line" /><span>实名审核</span>
        </el-menu-item>
        <el-menu-item index="/accounts">
          <i class="ri-building-line" /><span>账户管理</span>
        </el-menu-item>
        <el-menu-item index="/platforms">
          <i class="ri-links-line" /><span>三方平台</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="topbar">
        <el-button text @click="appStore.toggleSidebar()">
          <i :class="appStore.sidebarCollapsed ? 'ri-menu-unfold-line' : 'ri-menu-fold-line'" />
        </el-button>
        <div class="spacer" />
        <el-tag v-for="r in userStore.roles" :key="r" size="small" class="role-tag" data-testid="role-tag">{{ r }}</el-tag>
        <el-button text data-testid="logout-btn" @click="logout">
          <i class="ri-logout-box-r-line" />&nbsp;退出
        </el-button>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/store/app'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()

function logout() {
  userStore.clearAuth()
  router.push({ name: 'Login' })
}
</script>

<style scoped>
.app-layout { height: 100vh; }
.sidebar { background: #001529; transition: width 0.2s; }
.sidebar .logo {
  height: 56px; display: flex; align-items: center; justify-content: center;
  color: #fff; font-weight: 600; gap: 6px; font-size: 16px;
}
.sidebar .el-menu { border-right: none; }
.topbar {
  background: #fff; display: flex; align-items: center; gap: 8px;
  border-bottom: 1px solid #e8e8e8; height: 56px;
}
.topbar .spacer { flex: 1; }
.role-tag { margin-right: 4px; }
</style>
