<template>
  <div class="login-page">
    <div class="login-left">
      <div class="brand-mark">
        <div class="brand-dot">鲜</div>
        <span>鲜味坊 · 连锁餐饮云</span>
      </div>
      <div class="login-hero">
        <h1>一套系统<br />管好总部与每一家门店</h1>
        <p>
          覆盖正餐、快餐、火锅多业态。总部统一菜品与价格，门店独立开台收银；
          会员、营销、库存、外卖、日结对账全链路打通，多租户数据严格隔离。
        </p>
        <div class="feature-list">
          <div class="feature"><b>多租户 + 多门店</b><span>L1 共享库强制 tenant_id 隔离，RBAC 细到按钮</span></div>
          <div class="feature"><b>堂食 / 外卖 / 团购</b><span>开台点餐结账，美团抖音订单接入与对账</span></div>
          <div class="feature"><b>经营看板</b><span>分时营收、品类占比、门店排行与异常告警</span></div>
          <div class="feature"><b>日结与交班</b><span>班次现金盘点、日结复核锁定、反结账留痕</span></div>
        </div>
      </div>
      <div class="login-footer">© 2026 鲜味坊餐饮科技 · v1.0.0</div>
    </div>

    <div class="login-right">
      <div class="login-card">
        <h2>登录后台</h2>
        <div class="sub">总部 / 门店 / 平台账号统一入口</div>
        <el-form @submit.prevent="submit">
          <el-form-item>
            <el-input v-model="form.username" size="large" placeholder="账号" :prefix-icon="User" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" size="large" type="password" show-password placeholder="密码" :prefix-icon="Lock" @keyup.enter="submit" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.tenantCode" size="large" placeholder="租户编码（多租户同名账号时填写）" :prefix-icon="OfficeBuilding" />
          </el-form-item>
          <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="submit">
            登录
          </el-button>
        </el-form>
        <div class="muted" style="margin-top: 16px">演示账号（密码 123456）</div>
        <div class="demo-accounts">
          <span class="demo-chip" @click="quick('hqadmin')">总部管理员</span>
          <span class="demo-chip" @click="quick('hqoper')">总部操作员</span>
          <span class="demo-chip" @click="quick('finance')">财务</span>
          <span class="demo-chip" @click="quick('sm01')">门店店长</span>
          <span class="demo-chip" @click="quick('cashier01')">收银员</span>
          <span class="demo-chip" @click="quick('wh01')">库管</span>
          <span class="demo-chip" @click="quick('admin')">平台管理员</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, OfficeBuilding } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { bootstrapRoutes, firstMenuPath } from '@/router'

const user = useUserStore()
const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'hqadmin', password: '123456', tenantCode: '' })

function quick(name: string) {
  form.username = name
  form.password = '123456'
  submit()
}

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号与密码')
    return
  }
  loading.value = true
  try {
    await user.login(form.username, form.password, form.tenantCode || undefined)
    await bootstrapRoutes()
    const target = firstMenuPath()
    await router.replace(user.user?.clientType === 2 && user.hasPerm('trade:pos:table') ? '/pos' : target)
    ElMessage.success(`欢迎回来，${user.user?.userName}`)
  } catch (e) {
    // 错误已由拦截器提示
  } finally {
    loading.value = false
  }
}
</script>
