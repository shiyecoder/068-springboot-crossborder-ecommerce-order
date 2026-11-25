<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="q.module" placeholder="操作模块" clearable>
          <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
        </el-select>
        <el-input v-model="q.keyword" placeholder="业务编号 / 操作内容" clearable @keyup.enter="load(1)" />
        <el-button type="primary" @click="load(1)">查询</el-button>
        <el-button @click="() => { q.module = ''; q.keyword = ''; load(1) }">重置</el-button>
      </div>
    </div>

    <div class="card">
      <div class="sec-h">操作日志 <span class="sub">共 {{ total }} 条；关键单据流转全部留痕</span></div>
      <el-table :data="rows" v-loading="loading" border stripe>
        <el-table-column prop="operTime" label="操作时间" min-width="150">
          <template #default="{ row }">{{ fmtTime(row.operTime) }}</template>
        </el-table-column>
        <el-table-column prop="module" label="模块" width="112" />
        <el-table-column prop="operType" label="操作类型" width="106" />
        <el-table-column prop="bizNo" label="业务编号" min-width="140" />
        <el-table-column prop="content" label="操作内容" min-width="300" />
        <el-table-column prop="operName" label="操作人" width="96" />
        <el-table-column prop="ip" label="IP" width="118" />
        <el-table-column label="结果" width="86" align="center">
          <template #default="{ row }">
            <StatusTag :value="row.result === 'SUCCESS' ? '成功' : '失败'" :override="row.result === 'SUCCESS' ? 'ok' : 'bad'" />
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total"
          :current-page="q.page" :page-size="q.size" :page-sizes="[10, 20, 50]"
          @current-change="(p) => { q.page = p; load() }" @size-change="(s) => { q.size = s; load(1) }" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'
import StatusTag from '../../components/StatusTag.vue'

const modules = ['系统管理', '订单管理', '报关管理', '库存管理', '汇率管理', '物流管理', '退件管理', '风险管理']
const rows = ref([])
const total = ref(0)
const loading = ref(false)
const q = reactive({ page: 1, size: 10, module: '', keyword: '' })

async function load(page) {
  if (page) q.page = page
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.module) params.module = q.module
    if (q.keyword) params.keyword = q.keyword
    const data = await http.get('/system/log/page', { params })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

onMounted(() => load())
</script>
