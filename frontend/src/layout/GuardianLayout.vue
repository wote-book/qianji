<template>
  <el-container class="layout">
    <el-aside width="240px" class="aside">
      <div class="brand">
        <div class="brand-mark">Q</div>
        <div>
          <div class="brand-name">钱迹</div>
          <div class="brand-sub">监护人 · 仅看授权聚合</div>
        </div>
      </div>
      <el-menu
        :default-active="active"
        class="menu"
        background-color="transparent"
        text-color="#9ca3af"
        active-text-color="#ffffff"
        router
      >
        <el-menu-item index="/guardian/wards">
          <el-icon><UserFilled /></el-icon>
          <span>我的被监护人</span>
        </el-menu-item>
      </el-menu>
      <div class="aside-note">
        监护人只能查看被监护人授权范围内的分类占比与预算情况，无法查看流水明细、账户余额与备注。
      </div>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <div class="header-title">{{ pageTitle }}</div>
          <el-tag size="small" effect="plain" class="role-tag">监护人</el-tag>
        </div>
        <div class="header-right">
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <div class="avatar">{{ initial }}</div>
              <div class="user-meta">
                <div class="user-name">{{ store.nickname }}</div>
                <div class="user-role">监护人账号</div>
              </div>
              <el-icon class="chev"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const store = useUserStore()

const active = computed(() => route.path)
const pageTitle = computed(() => route.meta.title || '我的被监护人')
const initial = computed(() => (store.nickname || 'G').slice(0, 1).toUpperCase())

async function onCommand(command) {
  if (command !== 'logout') {
    return
  }
  await ElMessageBox.confirm('确认退出当前账号？', '退出登录', {
    confirmButtonText: '退出',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await store.logout()
  router.replace('/login')
}
</script>

<style scoped>
.layout {
  height: 100vh;
  background: var(--page-bg);
}

.aside {
  background: var(--sidebar-bg);
  display: flex;
  flex-direction: column;
  color: #e9e5dc;
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 20px 20px 16px;
}

.brand-mark {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 17px;
  color: #e9e5dc;
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  color: #fffdf8;
  letter-spacing: 0.5px;
}

.brand-sub {
  font-size: 11px;
  color: #7d776d;
  margin-top: 2px;
}

.menu {
  border-right: none;
  padding: 10px 12px;
  flex: 1;
}

.menu :deep(.el-menu-item) {
  height: 36px;
  border-radius: 6px;
  font-size: 13px;
}

.menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06);
  color: #fff;
}

.menu :deep(.el-menu-item.is-active) {
  background: var(--sidebar-surface);
  color: #fffdf8;
  box-shadow: inset 2px 0 0 0 #8fa6b8;
}

.aside-note {
  margin: 12px 16px 20px;
  padding: 12px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 6px;
  font-size: 11.5px;
  line-height: 1.8;
  color: #948d81;
}

.header {
  height: 64px;
  background: var(--card-bg);
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-title {
  font-size: 16px;
  font-weight: 600;
}

.role-tag {
  border-radius: 4px;
  color: #8a6a2f;
  border-color: #ddd0b4;
  background: #faf5e9;
}

.header-right {
  display: flex;
  align-items: center;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 10px 6px 6px;
  border-radius: 8px;
  cursor: pointer;
}

.user-chip:hover {
  background: #f2eee3;
}

.avatar {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: var(--sidebar-active);
  color: #fffdf8;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
}

.user-role {
  font-size: 11px;
  color: var(--text-sub);
  margin-top: 2px;
}

.chev {
  color: var(--text-muted);
  font-size: 12px;
}

.main {
  padding: 0;
  overflow-y: auto;
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.18s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
