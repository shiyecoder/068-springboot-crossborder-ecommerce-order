<template>
  <component :is="isPortal() ? PortalLayout : AdminLayout" />
</template>

<script setup>
import AdminLayout from './AdminLayout.vue'
import PortalLayout from './PortalLayout.vue'
import { isPortal } from '../utils/store'
</script>
