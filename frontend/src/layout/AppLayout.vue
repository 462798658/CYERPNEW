<template>
  <el-container style="height: 100vh">
    <el-aside width="232px" class="app-aside">
      <div class="sidebar-brand">
        <div class="logo-dot">鲜</div>
        <div>
          <div style="font-size: 14px; line-height: 1.2">鲜味坊 SaaS</div>
          <div style="font-size: 11px; color: #8491a7">连锁餐饮收银后台</div>
        </div>
      </div>
      <el-scrollbar style="height: calc(100vh - 60px)">
        <el-menu :default-active="route.path" router unique-opened style="padding: 8px 0">
          <MenuItem v-for="m in user.menus" :key="m.id" :item="m" />
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <el-header class="app-header">
        <div class="left">
          <span style="font-weight: 600">{{ currentStoreText }}</span>
          <el-tag v-if="user.isPlatform" type="danger" effect="plain" size="small">平台端</el-tag>
          <el-tag v-else :type="user.user?.clientType === 2 ? 'warning' : 'success'" effect="plain" size="small">
            {{ user.user?.clientType === 2 ? '门店端' : '总部端' }}
          </el-tag>
        </div>
        <div style="display: flex; align-items: center; gap: 16px">
          <el-select v-if="!user.isStoreScoped && user.stores.length" :model-value="user.currentStoreId"
                     size="small" style="width: 160px" @change="user.setStore">
            <el-option v-for="s in user.stores" :key="s.id" :label="s.storeName" :value="Number(s.id)" />
          </el-select>
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <div class="avatar">{{ (user.user?.userName || 'U').slice(0, 1) }}</div>
              <div>
                <div style="font-size: 13px; font-weight: 600">{{ user.user?.userName }}</div>
                <div style="font-size: 11px; color: var(--muted)">{{ roleText }}</div>
              </div>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">修改密码</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main style="padding: 0; background: var(--bg)">
        <router-view />
      </el-main>
    </el-container>
  </el-container>

  <el-dialog v-model="pwdDialog" title="修改密码" width="420px">
    <el-form label-width="88px">
      <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
      <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password /></el-form-item>
      <el-form-item label="确认密码"><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="pwdDialog = false">取消</el-button>
      <el-button type="primary" @click="changePassword">确定</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { useUserStore } from '@/stores/user'
import MenuItem from './MenuItem.vue'

const route = useRoute()
const router = useRouter()
const user = useUserStore()
const pwdDialog = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const currentStoreText = computed(() => user.displayStore?.storeName || user.user?.tenantName || '未选择门店')
const roleText = computed(() => {
  const map: Record<string, string> = {
    PLATFORM_ADMIN: '平台管理员', HQ_ADMIN: '总部管理员', HQ_OPERATOR: '总部操作员',
    FINANCE: '财务', STORE_MANAGER: '门店店长', CASHIER: '收银员', WAREHOUSE: '库管'
  }
  return map[user.user?.roleCode] || '操作员'
})

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    ElMessageBox.confirm('确认退出登录？', '提示', { type: 'warning' }).then(() => {
      http.post('/auth/logout').catch(() => {})
      user.logout()
      router.replace('/login')
    }).catch(() => {})
  } else if (cmd === 'password') {
    pwd.oldPassword = ''
    pwd.newPassword = ''
    pwd.confirm = ''
    pwdDialog.value = true
  }
}

async function changePassword() {
  if (!pwd.oldPassword || !pwd.newPassword) return ElMessage.warning('请填写完整')
  if (pwd.newPassword !== pwd.confirm) return ElMessage.warning('两次密码不一致')
  await http.post('/auth/change-password', { oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
  ElMessage.success('密码已修改')
  pwdDialog.value = false
}
</script>
