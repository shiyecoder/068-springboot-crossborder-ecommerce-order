<template>
  <div class="page">
    <div class="grid2u">
      <div class="card">
        <div class="sec-h">
          站内消息
          <span>
            <el-select v-model="readFlag" size="small" style="width: 128px" @change="load(1)">
              <el-option label="全部" value="" />
              <el-option label="未读" :value="0" />
              <el-option label="已读" :value="1" />
            </el-select>
            <el-button size="small" @click="readAll">全部已读</el-button>
          </span>
        </div>
        <div v-if="!rows.length" class="muted" style="font-size: 12px">暂无消息</div>
        <div v-for="m in rows" :key="m.id" class="msg" :class="{ unread: m.readFlag === 0 }" @click="readOne(m)">
          <div class="msg-top">
            <span class="dot" v-if="m.readFlag === 0"></span>
            <b>{{ m.title }}</b>
            <span class="muted time">{{ fmtTime(m.createTime) }}</span>
          </div>
          <div class="msg-body">{{ m.content }}</div>
          <div class="msg-meta">
            <el-tag size="small" effect="plain">{{ typeText(m.msgType) }}</el-tag>
          </div>
        </div>
        <div class="pager">
          <el-pagination background layout="total, prev, pager, next" :total="total"
            :current-page="q.page" :page-size="q.size"
            @current-change="(p) => { q.page = p; load() }" />
        </div>
      </div>

      <div class="card">
        <div class="sec-h">平台公告 <span class="sub">{{ notices.length }} 条</span></div>
        <div v-for="n in notices" :key="n.id" class="notice">
          <div class="n-title">{{ n.title }}</div>
          <div class="n-body">{{ n.content }}</div>
          <div class="muted" style="font-size: 11px">{{ fmtTime(n.publishTime || n.createTime) }}</div>
        </div>
        <div v-if="!notices.length" class="muted" style="font-size: 12px">暂无公告</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../utils/http'
import { fmtTime } from '../../utils/format'

const rows = ref([])
const notices = ref([])
const total = ref(0)
const readFlag = ref('')
const q = reactive({ page: 1, size: 10 })

function typeText(t) {
  return { SYSTEM: '系统通知', ORDER: '订单提醒', RISK: '风险预警', CUSTOMS: '报关提醒' }[t] || (t || '通知')
}

async function load(page) {
  if (page) q.page = page
  const params = { page: q.page, size: q.size }
  if (readFlag.value !== '') params.readFlag = readFlag.value
  const data = await http.get('/system/message/page', { params })
  rows.value = data.records || []
  total.value = data.total || 0
}

async function readOne(m) {
  if (m.readFlag === 1) return
  await http.post('/system/message/' + m.id + '/read')
  m.readFlag = 1
}

async function readAll() {
  await http.post('/system/message/read-all')
  ElMessage.success('已全部标记为已读')
  load()
}

onMounted(async () => {
  load()
  try {
    notices.value = await http.get('/meta/notices')
  } catch (e) { notices.value = [] }
})
</script>

<style scoped>
.msg {
  border-bottom: 1px solid #f0f2f4; padding: 10px 2px; cursor: pointer;
}
.msg:last-child { border-bottom: none; }
.msg.unread { background: #fbfdff; }
.msg-top { display: flex; align-items: center; gap: 7px; margin-bottom: 4px; }
.msg-top b { font-size: 13px; color: #1f2933; font-weight: 600; }
.dot { width: 6px; height: 6px; border-radius: 50%; background: #d9822b; flex: 0 0 6px; }
.time { margin-left: auto; font-size: 11px; }
.msg-body { font-size: 12px; color: #5b6770; line-height: 1.7; }
.msg-meta { margin-top: 5px; }
.notice { border-bottom: 1px dashed #eef1f3; padding: 9px 0; }
.notice:last-child { border-bottom: none; }
.n-title { font-size: 12.5px; font-weight: 600; color: #12334f; margin-bottom: 3px; }
.n-body { font-size: 12px; color: #5b6770; line-height: 1.7; margin-bottom: 3px; }
</style>
