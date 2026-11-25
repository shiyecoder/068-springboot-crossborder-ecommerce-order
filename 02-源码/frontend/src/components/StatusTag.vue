<template>
  <span class="st" :class="'st-' + type">{{ value || '-' }}</span>
</template>

<script setup>
import { computed } from 'vue'
import { statusType } from '../utils/format'

const props = defineProps({
  value: { type: [String, Number], default: '' },
  override: { type: String, default: '' }
})
const type = computed(() => props.override || statusType(props.value))
</script>

<style scoped>
.st {
  display: inline-block;
  padding: 1px 9px;
  border-radius: 11px;
  font-size: 12px;
  line-height: 18px;
  border: 1px solid transparent;
  white-space: nowrap;
}
.st-ok { color: #2b7955; background: #eaf4ef; border-color: #cfe7da; }
.st-warn { color: #8a5310; background: #fdf3e6; border-color: #f3ddbd; }
.st-bad { color: #b02a37; background: #fbeced; border-color: #f0ccd0; }
.st-info { color: #1f5e84; background: #eaf2f7; border-color: #c9dfec; }
.st-n { color: #5b6770; background: #f1f3f4; border-color: #e0e4e6; }
</style>
