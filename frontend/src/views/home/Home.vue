<template>
  <div class="page-card" data-testid="home-page">
    <h2>概览</h2>
    <p>当前登录角色：</p>
    <el-tag v-for="r in userStore.roles" :key="r" data-testid="home-role">{{ r }}</el-tag>
    <el-divider />
    <p class="hint">iam4j 管理控制台 — 用户 / 实名 / 账户 / 成员关系 / 三方平台 五域管理。</p>
  </div>
</template>

<script setup lang="ts">
import { useUserStore } from '@/store/user'
const userStore = useUserStore()
</script>

<style scoped>
.hint { color: #909399; }
</style>
