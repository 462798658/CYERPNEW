<template>
  <el-sub-menu v-if="item.children && item.children.length" :index="String(item.id)">
    <template #title>
      <span>{{ item.name }}</span>
    </template>
    <MenuItem v-for="child in item.children" :key="child.id" :item="child" />
  </el-sub-menu>
  <el-menu-item v-else :index="item.path || '/dashboard'">
    <span>{{ item.name }}</span>
  </el-menu-item>
</template>

<script setup lang="ts">
import type { MenuNode } from '@/stores/user'
defineOptions({ name: 'MenuItem' })
defineProps<{ item: MenuNode }>()
</script>
