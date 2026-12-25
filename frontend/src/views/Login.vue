<template>
  <div class="login-wrap">
    <div class="login-left">
      <div class="brand"><div class="logo-dot">鲜</div> 鲜味坊 · 连锁餐饮 SaaS</div>
      <div>
        <h1>多门店统一收银<br />让经营数据一目了然</h1>
        <p>覆盖正餐、快餐、火锅业态，打通点餐收银、会员营销、库存成本、外卖团购与日结对账，总部与门店一套系统协同经营。</p>
        <div class="features">
          <div class="feature"><b>开台点餐</b><span>桌台看板 / 加菜退菜 / 多种支付</span></div>
          <div class="feature"><b>多租户隔离</b><span>总部 + 门店 / 角色权限 / 数据隔离</span></div>
          <div class="feature"><b>经营看板</b><span>营收趋势 / 品类分析 / 门店排行</span></div>
          <div class="feature"><b>库存成本</b><span>采购审核 / 配方扣料 / 库存预警</span></div>
        </div>
      </div>
      <div style="color: rgba(255,255,255,.38); font-size: 12px">© 2026 鲜味坊餐饮科技 · 演示环境</div>
    </div>
    <div class="login-right">
      <div class="login-box">
        <h2>登录后台</h2>
        <div class="sub">使用总部、门店或平台账号登录</div>
        <el-form @keyup.enter="submit">
          <el-form-item>
            <el-input v-model="form.username" size="large" placeholder="登录账号" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.password" size="large" type="password" show-password placeholder="登录密码" />
          </el-form-item>
          <el-form-item>
            <el-input v-model="form.tenantCode" size="large" placeholder="租户编码（可选，多租户同名账号时填写）" />
          </el-form-item>
          <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="submit">登录</el-button>
        </el-form>
        <div class="demo-users">
          <span class="muted">演示账号（密码均为 123456）：</span>
          <el-tag v-for="d in demos" :key="d.u" size="small" effect="plain" style="cursor: pointer" @click="fill(d.u)">
            {{ d.n }} {{ d.u }}
          </el-tag>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { bootstrapRoutes, firstMenuPath } from '@/router'

const router = useRouter()
const user = useUserStore()
const loading = ref(false)
const form = reactive({ username: 'hqadmin', password: '123456', tenantCode: '' })
const demos = [
  { n: '平台', u: 'admin' }, { n: '总部', u: 'hqadmin' }, { n: '财务', u: 'finance' },
  { n: '店长', u: 'sm01' }, { n: '收银', u: 'cashier01' }, { n: '库管', u: 'wh01' }
]

function fill(u: string) {
  form.username = u
  form.password = '123456'
}

async function submit() {
  if (!form.username || !form.password) return ElMessage.warning('请输入账号与密码')
  loading.value = true
  try {
    await user.login(form.username, form.password, form.tenantCode || undefined)
    bootstrapRoutes()
    await router.replace(firstMenuPath())
  } finally {
    loading.value = false
  }
}
</script>
