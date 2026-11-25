<template>
  <div class="up">
    <el-upload
      :show-file-list="false"
      :http-request="doUpload"
      :before-upload="beforeUpload"
      accept="image/jpeg,image/png,image/webp"
      class="up-box"
    >
      <div class="up-inner" :style="{ width: size + 'px', height: size + 'px' }">
        <img v-if="modelValue" :src="modelValue" class="up-img" alt="已上传图片" />
        <div v-else class="up-empty">
          <el-icon><Plus /></el-icon>
          <span>上传图片</span>
        </div>
        <div v-if="loading" class="up-loading">上传中…</div>
      </div>
    </el-upload>
    <div v-if="modelValue && clearable" class="up-tip">
      <el-link type="danger" :underline="false" @click="$emit('update:modelValue', '')">移除</el-link>
    </div>
    <div v-else class="up-tip muted">{{ tip }}</div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../utils/http'

const props = defineProps({
  modelValue: { type: String, default: '' },
  bizType: { type: String, default: 'sku' },
  size: { type: Number, default: 96 },
  tip: { type: String, default: 'jpg / png，≤5MB' },
  clearable: { type: Boolean, default: true }
})
const emit = defineEmits(['update:modelValue'])
const loading = ref(false)

function beforeUpload(file) {
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('图片不能超过 5MB')
    return false
  }
  return true
}

/** 统一走后端 /api/file/upload，落盘到项目根 uploads/，返回站内相对路径 */
async function doUpload(opt) {
  const fd = new FormData()
  fd.append('file', opt.file)
  fd.append('bizType', props.bizType)
  loading.value = true
  try {
    const data = await http.post('/file/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    emit('update:modelValue', data.url)
    ElMessage.success('上传成功')
  } catch (e) {
    /* 错误提示已由拦截器统一处理 */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.up { display: flex; flex-direction: column; gap: 4px; }
.up-inner {
  position: relative;
  border: 1px dashed #c8d2d9;
  border-radius: 8px;
  background: #fafbfc;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  cursor: pointer;
  transition: border-color .2s;
}
.up-inner:hover { border-color: #12334f; }
.up-img { width: 100%; height: 100%; object-fit: cover; }
.up-empty { display: flex; flex-direction: column; align-items: center; gap: 4px; color: #98a2ab; font-size: 12px; }
.up-loading {
  position: absolute; inset: 0; background: rgba(18, 51, 79, .55);
  color: #fff; font-size: 12px; display: flex; align-items: center; justify-content: center;
}
.up-tip { font-size: 11px; color: #98a2ab; }
</style>
