<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="logo">个人投资记账</div>
      <el-menu
        :default-active="activeMenu"
        router
        background-color="transparent"
        text-color="#c3cad9"
        active-text-color="#ffffff"
        class="menu"
      >
        <SidebarItem v-for="item in store.menuTree" :key="item.id" :menu="item" />
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="page-title">{{ route.meta.title || '' }}</span>
        <div class="header-actions">
          <el-button text class="privacy-toggle" @click="store.toggleAmountHidden()">
            <el-icon><Hide v-if="store.amountHidden" /><View v-else /></el-icon>
            {{ store.amountHidden ? '显示金额' : '隐藏金额' }}
          </el-button>
          <el-dropdown @command="onCommand">
            <span class="user">
              {{ store.userInfo?.realName || store.userInfo?.username || '未登录' }}
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { Hide, View } from '@element-plus/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import SidebarItem from './SidebarItem.vue'

const store = useUserStore()
const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => route.path)

function onCommand(command) {
  if (command === 'logout') {
    store.logout()
    router.replace('/login')
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}

.aside {
  background: #001529;
  display: flex;
  flex-direction: column;
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 56px;
  padding: 0 20px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
}

.logo::before {
  content: '';
  flex: none;
  width: 24px;
  height: 24px;
  border-radius: 4px;
  background: var(--brand-500);
}

.menu {
  flex: 1;
  padding: 8px;
  border-right: none;
  background: transparent;
}

.menu :deep(.el-menu-item),
.menu :deep(.el-sub-menu__title) {
  height: 40px;
  line-height: 40px;
  margin-bottom: 2px;
  border-radius: 4px;
  color: rgba(255, 255, 255, 0.65);
  transition: background 0.18s ease, color 0.18s ease;
}

.menu :deep(.el-menu-item:hover),
.menu :deep(.el-sub-menu__title:hover) {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.menu :deep(.el-menu-item.is-active) {
  background: var(--brand-500);
  color: #fff;
}

.menu :deep(.el-sub-menu .el-menu) {
  background: transparent;
}

.menu :deep(.el-sub-menu .el-menu-item) {
  min-width: 0;
  padding-left: 44px !important;
}

.header {
  position: sticky;
  top: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid #f0f0f0;
}

.page-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--app-text);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.privacy-toggle {
  margin: 0;
  color: var(--app-text-secondary);
}

.user {
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 4px;
  color: var(--app-text);
  font-size: 13px;
  transition: background 0.18s ease;
}

.user:hover {
  background: #f5f7fa;
}

.main {
  padding: 16px 24px 24px;
  background: transparent;
  overflow: auto;
}
</style>
