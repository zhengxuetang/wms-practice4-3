<template>
  <el-container class="wms-layout">
    <el-aside :width="isCollapse ? '68px' : '224px'" class="wms-aside">
      <div class="wms-logo" @click="router.push('/dashboard')">
        <span class="logo-mark" aria-hidden="true">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="9.5" stroke="#1f2328" stroke-width="1.5" />
            <path d="M12 12L16.2 7.8" stroke="#1f2328" stroke-width="1.6" stroke-linecap="round" />
            <circle cx="12" cy="12" r="1.6" fill="#7dd3fc" stroke="#1f2328" stroke-width="1.1" />
            <path d="M6.5 14.5A6.2 6.2 0 0 1 17.5 14.5" stroke="#94a3b8" stroke-width="1.2" stroke-linecap="round" stroke-dasharray="2 2.5" />
          </svg>
        </span>
        <span v-if="!isCollapse" class="logo-text">压力仪表 WMS</span>
      </div>

      <el-menu
        :default-active="route.path"
        :collapse="isCollapse"
        :collapse-transition="false"
        router
        class="wms-menu"
      >
        <el-menu-item index="/dashboard">
          <el-icon><Odometer /></el-icon>
          <template #title>工作台</template>
        </el-menu-item>

        <el-sub-menu v-for="group in userStore.menuRoutes" :key="group.path" :index="group.path">
          <template #title>
            <el-icon v-if="group.meta?.icon"><component :is="group.meta.icon" /></el-icon>
            <span>{{ group.meta?.title }}</span>
            <span v-if="group.path === '/rag' && !isCollapse" class="nav-ai-pill">AI</span>
          </template>
          <el-menu-item
            v-for="child in group.children || []"
            :key="`${group.path}/${child.path}`"
            :index="`${group.path}/${child.path}`"
          >
            <el-icon v-if="child.meta?.icon"><component :is="child.meta.icon" /></el-icon>
            <template #title>{{ child.meta?.title }}</template>
          </el-menu-item>
        </el-sub-menu>
      </el-menu>
    </el-aside>

    <el-container class="wms-body">
      <el-header class="wms-header">
        <div class="header-left">
          <el-button text circle class="collapse-btn" @click="isCollapse = !isCollapse">
            <el-icon :size="18"><component :is="isCollapse ? 'Expand' : 'Fold'" /></el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-for="item in breadcrumbs" :key="item.path">
              {{ item.meta?.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-user">
          <button type="button" class="ai-pill-btn" @click="router.push('/rag/chat')">
            <span class="ai-spark">✦</span>
            <span>AI 助手</span>
          </button>
          <el-button text size="small" class="header-link" @click="router.push('/face')">人脸管理</el-button>
          <el-button text size="small" class="header-link" @click="router.push('/profile')">个人中心</el-button>
          <span class="user-chip">
            <span class="user-avatar">{{ userInitial }}</span>
            <span class="user-name">{{ userStore.realName || userStore.username || '已登录用户' }}</span>
          </span>
          <el-button text size="small" class="logout-link" @click="handleLogout">退出</el-button>
        </div>
      </el-header>

      <el-main class="wms-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const isCollapse = ref(false)
const breadcrumbs = computed(() =>
  route.matched.filter(r => r.meta?.title && r.path !== '/dashboard')
)
const userInitial = computed(() => {
  const name = userStore.realName || userStore.username || 'U'
  return String(name).slice(0, 1).toUpperCase()
})

async function handleLogout() {
  await userStore.logout()
  router.replace('/login')
}
</script>

<style scoped lang="scss">
.wms-layout {
  height: 100%;
  background: var(--wms-bg-page);
}

.wms-aside {
  background: var(--wms-bg-surface);
  border-right: 1px solid var(--wms-border);
  display: flex;
  flex-direction: column;
  transition: width 0.2s ease;
  overflow-x: hidden;
  padding: 0 10px 16px;

  .wms-logo {
    height: 60px;
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    cursor: pointer;
    user-select: none;
    margin-bottom: 6px;

    .logo-mark {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      flex-shrink: 0;
    }
    .logo-text {
      font-size: 15.5px;
      font-weight: 600;
      letter-spacing: -0.01em;
      color: var(--wms-ink);
      white-space: nowrap;
    }
  }

  .wms-menu {
    border-right: none;
    background: transparent;
    --el-menu-bg-color: transparent;
    --el-menu-text-color: var(--wms-ink-secondary);
    --el-menu-hover-bg-color: var(--wms-bg-subtle);
    --el-menu-active-color: var(--wms-ink);
    --el-menu-item-height: 42px;
    --el-menu-sub-item-height: 38px;

    :deep(.el-menu-item),
    :deep(.el-sub-menu__title) {
      border-radius: 10px;
      margin-bottom: 2px;
      font-size: 13.5px;
      font-weight: 500;
      color: var(--wms-ink-secondary);
    }

    :deep(.el-menu-item.is-active) {
      background-color: var(--wms-bg-subtle);
      color: var(--wms-ink);
      font-weight: 600;
    }
  }

  .nav-ai-pill {
    margin-left: auto;
    margin-right: 18px;
    padding: 1px 7px;
    font-size: 11px;
    font-weight: 600;
    border-radius: 999px;
    background: var(--wms-sky-bg);
    color: var(--wms-sky-fg);
    line-height: 1.5;
  }
}

.wms-body {
  min-width: 0;
  background: var(--wms-bg-page);
}

.wms-header {
  height: 60px;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid var(--wms-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 22px;

  .header-left {
    display: flex;
    align-items: center;
    gap: 10px;
  }

  .collapse-btn {
    color: var(--wms-ink-secondary);
    &:hover {
      background: var(--wms-bg-subtle);
      color: var(--wms-ink);
    }
  }

  .header-user {
    display: flex;
    align-items: center;
    gap: 8px;

    .ai-pill-btn {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      border: none;
      border-radius: 999px;
      padding: 6px 14px;
      background: var(--wms-ink);
      color: #ffffff;
      font-size: 12.5px;
      font-weight: 500;
      cursor: pointer;
      transition: background 0.16s ease, transform 0.16s ease;

      &:hover {
        background: #323841;
        transform: translateY(-1px);
      }

      .ai-spark {
        color: var(--wms-sky-dot);
        font-size: 12px;
      }
    }

    .header-link {
      color: var(--wms-ink-secondary);
      font-size: 13px;
      &:hover {
        color: var(--wms-ink);
        background: var(--wms-bg-subtle);
      }
    }

    .logout-link {
      color: var(--wms-ink-muted);
      font-size: 13px;
      &:hover {
        color: #be123c;
        background: #fff1f2;
      }
    }

    .user-chip {
      display: inline-flex;
      align-items: center;
      gap: 7px;
      padding: 4px 10px 4px 5px;
      border-radius: 999px;
      background: var(--wms-bg-subtle);

      .user-avatar {
        width: 24px;
        height: 24px;
        border-radius: 50%;
        background: #e5e9f0;
        color: var(--wms-ink);
        font-size: 12px;
        font-weight: 600;
        display: inline-flex;
        align-items: center;
        justify-content: center;
      }

      .user-name {
        font-size: 13px;
        font-weight: 500;
        color: var(--wms-ink);
      }
    }
  }
}

.wms-main {
  background: var(--wms-bg-page);
  padding: 20px 24px 28px;
}
</style>
