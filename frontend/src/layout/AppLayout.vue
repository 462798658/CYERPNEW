<template>
  <el-container style="height: 100vh">
    <el-aside :width="collapsed ? '64px' : '232px'" class="layout-aside">
      <div class="logo">
        <div class="dot">鲜</div>
        <span v-if="!collapsed">鲜味坊 · 连锁收银</span>
      </div>
      <div class="side-scroll">
        <el-menu
          class="side-menu"
          :collapse="collapsed"
          :default-active="route.path"
          router
          unique-opened
        >
          <MenuItem v-for="m in user.menus" :key="m.id" :item="m" />
        </el-menu>
      </div>
    </el-aside>

    <el-container>
      <el-header class="layout-header">
        <div class="header-left">
          <div class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </div>
          <div>
            <div style="font-size: 14.5px; font-weight: 600">{{ route.meta.title || '经营概况' }}</div>
            <div class="muted" style="font-size: 11.5px">{{ today }} · {{ user.user?.tenantName }}</div>
          </div>
        </div>
        <div class="header-right">
          <el-select
            v-if="user.stores.length > 1 && (user.isHq || user.isPlatform)"
            :model-value="user.currentStoreId"
            style="width: 180px"
            size="default"
            @change="changeStore"
          >
            <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
          </el-select>
          <el-tag v-else-if="user.displayStore" effect="plain" round>
            {{ user.displayStore.storeName }}
          </el-tag>
          <el-tag v-if="user.user?.roleCode" effect="plain" type="info" round>{{ roleLabel }}</el-tag>
          <el-dropdown trigger="click">
            <div class="user-chip">
              <div class="avatar">{{ (user.user?.userName || '客').slice(0, 1) }}</div>
              <div style="line-height: 1.2">
                <div style="font-size: 13px">{{ user.user?.userName }}</div>
                <div class="muted" style="font-size: 11px">{{ user.user?.roleCode }}</div>
              </div>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="pwdVisible = true">修改密码</el-dropdown-item>
                <el-dropdown-item divided @click="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="layout-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>

  <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
    <el-form label-width="90px">
      <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
      <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password /></el-form-item>
      <el-form-item label="确认新密码"><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdVisible = false">取消</el-button>
      <el-button type="primary" @click="changePwd">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import dayjs from 'dayjs'
import MenuItem from './MenuItem.vue'
import { useUserStore } from '@/stores/user'
import http from '@/api/http'
import { bootstrapRoutes } from '@/router'

const user = useUserStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const pwdVisible = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const today = dayjs().format('YYYY-MM-DD dddd')

const roleLabel = computed(() => {
  const map: Record<string, string> = {
    PLATFORM_ADMIN: '平台管理员', HQ_ADMIN: '总部管理员', HQ_OPERATOR: '总部操作员',
    FINANCE: '财务', STORE_MANAGER: '门店店长', CASHIER: '收银员', WAREHOUSE: '库管'
  }
  return map[user.user?.roleCode] || user.user?.roleCode || ''
})

onMounted(() => {
  if (route.path === '/') router.replace('/dashboard')
})

async function changeStore(id: number) {
  user.setStore(id)
  ElMessage.success('已切换门店')
  await bootstrapRoutes()
  router.go(0)
}

async function changePwd() {
  if (!pwd.newPassword || pwd.newPassword !== pwd.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  await http.post('/auth/change-password', { oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
  ElMessage.success('密码已修改')
  pwdVisible.value = false
  pwd.oldPassword = pwd.newPassword = pwd.confirm = ''
}

async function logout() {
  await ElMessageBox.confirm('确认退出当前账号？', '提示', { type: 'warning' })
  user.logout()
  router.replace('/login')
}
</script>
