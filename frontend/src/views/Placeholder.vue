<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2>{{ route.meta.title || '功能模块' }}</h2>
        <p>菜单 / 路由 / 权限已接入，业务页面按迭代计划开放</p>
      </div>
    </div>
    <div class="panel" style="padding: 60px 30px; text-align: center">
      <el-icon :size="46" color="#ffb899"><Tools /></el-icon>
      <h3 style="margin: 16px 0 8px">该模块已完成权限与路由编排</h3>
      <p class="muted" style="max-width: 520px; margin: 0 auto 20px; line-height: 1.9">
        当前交付聚焦连锁核心主链路：多租户与 RBAC、门店/菜品/桌台档案、开台点餐结账、支付退款、交班日结、会员、库存单据、报表与外卖对账。
        其余管理页面可基于通用 CRUD 引擎快速接入。
      </p>
      <el-button type="primary" plain @click="router.back()">返回上一页</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
const route = useRoute()
const router = useRouter()
</script>
