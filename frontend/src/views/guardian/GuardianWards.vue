<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">我的被监护人</h2>
        <p class="page-desc">只展示对方授权范围内的消费结构，不包含流水明细、账户余额与备注。</p>
      </div>
      <el-button type="primary" @click="bindVisible = true">绑定新用户</el-button>
    </div>

    <div v-if="!wards.length && !pending.length" class="card empty-card">
      <el-icon class="empty-icon"><UserFilled /></el-icon>
      <div class="empty-title">还没有绑定任何用户</div>
      <p class="muted">请让被监护人在「个人设置 → 监护人」中生成 6 位邀请码，然后在这里输入。</p>
      <el-button type="primary" @click="bindVisible = true">输入邀请码</el-button>
    </div>

    <div v-else class="grid grid-2">
      <div v-for="item in wards" :key="item.id" class="card ward-card">
        <div class="ward-head">
          <div class="ward-avatar">{{ (item.nickname || item.username || 'U').slice(0, 1) }}</div>
          <div>
            <div class="ward-name">{{ item.nickname || item.username }}</div>
            <div class="muted">@{{ item.username }} · {{ identityLabel(item.identity) }}</div>
          </div>
        </div>
        <div class="ward-meta">
          <span>绑定时间</span>
          <b>{{ datetime(item.activatedAt) }}</b>
        </div>
        <div class="ward-actions">
          <el-button type="primary" plain @click="router.push(`/guardian/wards/${item.wardUserId}`)">查看消费洞察</el-button>
          <el-button text type="danger" @click="unbind(item)">解除绑定</el-button>
        </div>
      </div>

      <div v-for="item in pending" :key="'p' + item.id" class="card ward-card pending">
        <div class="ward-head">
          <div class="ward-avatar pending-avatar">{{ (item.nickname || item.username || 'U').slice(0, 1) }}</div>
          <div>
            <div class="ward-name">{{ item.nickname || item.username }}</div>
            <div class="muted">等待对方确认绑定</div>
          </div>
        </div>
        <div class="ward-meta">
          <span>申请时间</span>
          <b>{{ datetime(item.activatedAt || item.requestedAt) }}</b>
        </div>
        <div class="ward-actions">
          <el-tag size="small" effect="plain" class="pending-tag">待确认</el-tag>
          <el-button text @click="cancelPending(item)">撤销申请</el-button>
        </div>
      </div>
    </div>

    <div class="card section-gap note-card">
      <div class="card-title">监护边界说明</div>
      <ul class="notes">
        <li>监护人只能看到分类消费占比、预算执行率与结余区间，默认看不到具体金额。</li>
        <li>被监护人可随时调整授权范围或直接解除绑定，解除后本页立即失效。</li>
        <li>每次查看都会记录访问日志，被监护人可在自己的设置里看到。</li>
        <li>每位监护人最多绑定 3 位用户，每位用户最多绑定 2 位监护人。</li>
      </ul>
    </div>

    <el-dialog v-model="bindVisible" title="输入被监护人邀请码" width="420px">
      <p class="muted">邀请码为 6 位，有效期 10 分钟，由被监护人在个人设置中生成。</p>
      <el-input v-model="code" maxlength="6" size="large" placeholder="例如 A7K2M9" style="text-transform: uppercase" />
      <template #footer>
        <el-button @click="bindVisible = false">取消</el-button>
        <el-button type="primary" :loading="binding" @click="doBind">提交申请</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { guardianApi } from '@/api'
import { identityLabel } from '@/utils/identity'

const router = useRouter()
const list = ref([])
const bindVisible = ref(false)
const binding = ref(false)
const code = ref('')

const wards = computed(() => list.value.filter((item) => item.activatedAt))
const pending = computed(() => list.value.filter((item) => !item.activatedAt))

async function load() {
  const data = await guardianApi.wards()
  list.value = data.wards || []
}

async function doBind() {
  if (!/^[A-Za-z0-9]{6}$/.test(code.value.trim())) {
    ElMessage.warning('请输入 6 位邀请码')
    return
  }
  binding.value = true
  try {
    const data = await guardianApi.bind(code.value.trim())
    ElMessage.success(data.message || '申请已发送')
    bindVisible.value = false
    code.value = ''
    await load()
  } finally {
    binding.value = false
  }
}

async function unbind(item) {
  await ElMessageBox.confirm(`确认解除与「${item.nickname || item.username}」的监护关系？`, '解除绑定', {
    type: 'warning',
    confirmButtonText: '解除',
    cancelButtonText: '取消'
  })
  await guardianApi.unbind(item.id)
  ElMessage.success('已解除绑定')
  await load()
}

async function cancelPending(item) {
  await guardianApi.unbind(item.id)
  ElMessage.success('已撤销申请')
  await load()
}

function datetime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

onMounted(load)
</script>

<style scoped>
.empty-card {
  text-align: center;
  padding: 56px 20px;
}

.empty-icon {
  font-size: 32px;
  color: var(--text-muted);
}

.empty-title {
  margin-top: 12px;
  font-size: 15px;
  font-weight: 600;
}

.empty-card .muted {
  margin: 8px auto 18px;
  max-width: 460px;
  line-height: 1.8;
}

.ward-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.ward-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.ward-avatar {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  background: var(--el-color-primary);
  color: #fffdf8;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.pending-avatar {
  background: #b08948;
}

.ward-name {
  font-size: 15px;
  font-weight: 600;
}

.ward-meta {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  color: var(--text-sub);
  padding: 10px 12px;
  background: var(--raised-bg);
  border: 1px solid var(--border);
  border-radius: 6px;
}

.ward-meta b {
  font-weight: 500;
  color: var(--text-main);
  font-variant-numeric: tabular-nums;
}

.ward-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.pending-tag {
  border-radius: 4px;
}

.note-card .notes {
  margin: 0;
  padding-left: 18px;
  color: var(--text-sub);
  font-size: 13px;
  line-height: 2;
}
</style>
