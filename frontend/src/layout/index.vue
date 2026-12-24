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
  background: linear-gradient(180deg, #111827 0%, #1a2231 60%, #16202e 100%);
  display: flex;
  flex-direction: column;
  box-shadow: inset -1px 0 0 rgba(255, 255, 255, 0.05);
}

.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  padding: 0 20px;
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.6px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
}

.logo::before {
  content: '';
  flex: none;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: linear-gradient(135deg, #6366f1 0%, #22d3ee 100%);
  box-shadow: 0 6px 16px rgba(99, 102, 241, 0.45);
}

.menu {
  flex: 1;
  padding: 12px;
  border-right: none;
  background: transparent;
}

.menu :deep(.el-menu-item),
.menu :deep(.el-sub-menu__title) {
  height: 44px;
  line-height: 44px;
  margin-bottom: 4px;
  border-radius: 10px;
  color: #c3cad9;
  transition: background 0.18s ease, color 0.18s ease;
}

.menu :deep(.el-menu-item:hover),
.menu :deep(.el-sub-menu__title:hover) {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.menu :deep(.el-menu-item.is-active) {
  background: linear-gradient(135deg, rgba(99, 102, 241, 0.95), rgba(139, 92, 246, 0.9));
  color: #fff;
  box-shadow: 0 8px 20px rgba(79, 70, 229, 0.35);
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
  height: 64px;
  padding: 0 24px;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid var(--app-border);
}

.page-title {
  font-size: 17px;
  font-weight: 650;
  letter-spacing: 0.2px;
  color: var(--app-text);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.privacy-toggle {
  margin: 0;
  color: var(--app-text-secondary);
}

.user {
  cursor: pointer;
  padding: 6px 14px;
  border-radius: 999px;
  background: #f1f2ff;
  color: var(--brand-500);
  font-size: 13px;
  font-weight: 500;
  transition: background 0.18s ease;
}

.user:hover {
  background: #e7e8ff;
}

.main {
  padding: 20px 24px 32px;
  background: transparent;
  overflow: auto;
}
</style>
