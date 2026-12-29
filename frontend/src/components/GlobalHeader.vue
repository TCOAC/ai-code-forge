<template>
  <a-layout-header class="header">
    <a-row :wrap="false">
      <!-- 左侧：Logo和标题 -->
      <a-col flex="none">
        <RouterLink to="/">
          <div class="header-left">
            <img class="logo" src="@/assets/logo.png" alt="Logo" />
            <h1 class="site-title">AI Code Forge</h1>
          </div>
        </RouterLink>
      </a-col>
      <!-- 中间：导航菜单 -->
      <a-col flex="auto" style="min-width: 0">
        <a-menu
          v-model:selectedKeys="selectedKeys"
          mode="horizontal"
          :items="menuItems"
          @click="handleMenuClick"
        />
      </a-col>
      <!-- 右侧：用户操作区域 -->
      <a-col flex="none">
        <div class="user-login-status">
          <div v-if="loginUserStore.loginUser.id">
            <a-dropdown :trigger="['click']">
              <a-space>
                <a-avatar :src="loginUserStore.loginUser.userAvatar">{{
                  (loginUserStore.loginUser.userName || '我').slice(0, 1)
                }}</a-avatar>
                <span class="account-name">{{
                  loginUserStore.loginUser.userName || '我的账号'
                }}</span>
              </a-space>
              <template #overlay>
                <a-menu>
                  <a-menu-item @click="doLogout">
                    <LogoutOutlined />
                    退出登录
                  </a-menu-item>
                </a-menu>
              </template>
            </a-dropdown>
          </div>
          <div v-else>
            <a-space :size="14">
              <RouterLink v-if="local" class="demo" :to="accountLink('/user/register', true)"
                >体验账号</RouterLink
              >
              <RouterLink class="signup" :to="accountLink('/user/register')">注册</RouterLink>
              <a-button type="primary" @click="router.push(accountLink('/user/login'))"
                >登录</a-button
              >
            </a-space>
          </div>
        </div>
      </a-col>
    </a-row>
  </a-layout-header>
</template>

<script setup lang="ts">
import { computed, h, ref } from 'vue'
import { useRouter } from 'vue-router'
import { type MenuProps, message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser.ts'
import { userLogout } from '@/api/userController.ts'
import { LogoutOutlined, HomeOutlined } from '@ant-design/icons-vue'

const loginUserStore = useLoginUserStore()
const router = useRouter()
const local = ['127.0.0.1', 'localhost', '[::1]'].includes(location.hostname)
const accountLink = (path: string, demo = false) => {
  const current = router.currentRoute.value
  const redirect = current.path.startsWith('/user/') ? current.query.redirect : current.fullPath
  return { path, query: { redirect, demo: demo ? '1' : undefined } }
}
// 当前选中菜单
const selectedKeys = ref<string[]>(['/'])
// 监听路由变化，更新当前选中菜单
router.afterEach((to, from, next) => {
  selectedKeys.value = [to.path + to.hash]
})

// 菜单配置项
const originItems = [
  {
    key: '/',
    icon: () => h(HomeOutlined),
    label: '主页',
    title: '主页',
  },
  { key: '/#works', label: '我的作品', title: '我的作品' },
  { key: '/#examples', label: '示例作品', title: '示例作品' },
  { key: '/#featured', label: '精选案例', title: '精选案例' },
  { key: '/admin/monitor', label: '系统监控', title: '系统监控' },
  {
    key: '/admin/userManage',
    label: '用户管理',
    title: '用户管理',
  },
  {
    key: '/admin/appManage',
    label: '应用管理',
    title: '应用管理',
  },
  {
    key: '/admin/chatManage',
    label: '对话管理',
    title: '对话管理',
  },
  {
    key: 'others',
    label: h('a', { href: 'https://github.com/TCOAC/ai-code-forge', target: '_blank' }, 'GitHub'),
    title: 'GitHub',
  },
]

// 过滤菜单项
const filterMenus = (menus = [] as MenuProps['items']) => {
  return menus?.filter((menu) => {
    const menuKey = menu?.key as string
    if (menuKey?.startsWith('/admin')) {
      const loginUser = loginUserStore.loginUser
      if (!loginUser || loginUser.userRole !== 'admin') {
        return false
      }
    }
    return true
  })
}

// 展示在菜单的路由数组
const menuItems = computed<MenuProps['items']>(() => filterMenus(originItems))

// 处理菜单点击
const handleMenuClick: MenuProps['onClick'] = (e) => {
  const key = e.key as string
  selectedKeys.value = [key]
  // 跳转到对应页面
  if (key.startsWith('/')) {
    if (key.startsWith('/#') && router.currentRoute.value.path === '/') {
      document.getElementById(key.substring(2))?.scrollIntoView({ behavior: 'smooth' })
      return
    }
    router.push(key)
  }
}

// 退出登录
const doLogout = async () => {
  const res = await userLogout()
  if (res.data.code === 0) {
    loginUserStore.setLoginUser({
      userName: '未登录',
    })
    message.success('退出登录成功')
    await router.push('/user/login')
  } else {
    message.error('退出登录失败，' + res.data.message)
  }
}
</script>

<style scoped>
.user-login-status :deep(.ant-avatar) {
  background: linear-gradient(125deg, #6275ed, #6852c1);
}
.user-login-status .account-name {
  max-width: 110px;
  display: inline-block;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  vertical-align: middle;
}
@media (max-width: 650px) {
  .user-login-status .account-name {
    display: none;
  }
}

.demo {
  font-size: 14px;
  color: #514dc4;
}
@media (max-width: 560px) {
  .demo {
    font-size: 13px;
  }
  .title {
    margin-left: 6px !important;
    font-size: 16px !important;
  }
  .logo-mark {
    width: 32px !important;
    height: 32px !important;
  }
  .account-name {
    display: none;
  }
}

.header-left {
  margin-right: 24px;
}
@media (max-width: 650px) {
  .header {
    padding: 0 12px !important;
  }
  .header-left {
    gap: 5px !important;
    margin-right: 8px;
  }
  .header-left .site-title {
    font-size: 15px;
  }
  .logo {
    height: 30px !important;
    width: 30px !important;
  }
}

.signup {
  color: #445178;
  font-size: 14px;
}
.user-login-status {
  cursor: pointer;
}
@media (max-width: 650px) {
  .signup {
    display: none;
  }
  .user-login-status {
    white-space: nowrap;
  }
}

.header {
  background: #fff;
  padding: 0 24px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo {
  height: 48px;
  width: 48px;
}

.site-title {
  margin: 0;
  font-size: 18px;
  color: #1890ff;
}

.ant-menu-horizontal {
  border-bottom: none !important;
}
</style>
