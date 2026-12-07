<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">个人设置</h2>
        <p class="page-desc">维护昵称、安全问答与登录密码。修改密码后当前会话会立即失效。</p>
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-title">
        <span>我的身份</span>
        <span class="sub">用于同身份结余对比与个性化建议</span>
      </div>
      <div class="identity-row">
        <el-select v-model="identityValue" style="width: 240px">
          <el-option v-for="item in identityOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-button type="primary" :loading="savingIdentity" @click="saveIdentity">保存身份</el-button>
      </div>
      <p class="muted identity-tip">身份只用于聚合对比，不会公开展示给其他用户。</p>
    </div>

    <div class="card section-gap">
      <div class="card-title">
        <span>监护人</span>
        <span class="sub">最多 2 位，仅能查看你授权的聚合信息</span>
      </div>

      <div class="guardian-invite">
        <div>
          <div class="invite-label">邀请监护人</div>
          <div class="muted">生成 6 位邀请码，交由监护人在其账号中输入。</div>
        </div>
        <el-button :loading="savingInvite" @click="createInvite">生成邀请码</el-button>
      </div>
      <div v-if="invite" class="invite-box">
        <span class="invite-code">{{ invite.code }}</span>
        <span class="muted">10 分钟内有效，使用一次后失效</span>
      </div>

      <div v-if="!activeBindings.length && !pendingBindings.length" class="empty-line">
        暂无监护人绑定
      </div>

      <div v-for="item in pendingBindings" :key="'p' + item.id" class="binding-row">
        <div class="binding-main">
          <b>{{ item.guardianNickname || item.guardianUsername }}</b>
          <el-tag size="small" effect="plain" class="pending-tag">待确认</el-tag>
        </div>
        <div class="binding-actions">
          <el-button size="small" type="primary" @click="approve(item)">同意</el-button>
          <el-button size="small" @click="reject(item)">拒绝</el-button>
        </div>
      </div>

      <div v-for="item in activeBindings" :key="item.id" class="binding-row">
        <div class="binding-main">
          <b>{{ item.guardianNickname || item.guardianUsername }}</b>
          <span class="muted">{{ scopeSummary(item) }}</span>
        </div>
        <div class="binding-actions">
          <el-button size="small" @click="openScope(item)">授权范围</el-button>
          <el-button size="small" text type="danger" @click="unbind(item)">解绑</el-button>
        </div>
      </div>

      <div class="access-line">
        <el-button text @click="openAccessLog">
          <el-icon><View /></el-icon>
          <span>谁查看过我的数据</span>
        </el-button>
      </div>
    </div>

    <div class="grid grid-2">
      <div class="card">
        <div class="card-title">基本信息</div>
        <div class="profile-head">
          <div class="avatar">{{ initial }}</div>
          <div>
            <div class="profile-name">{{ profile.nickname || profile.username }}</div>
            <div class="muted">{{ profile.username }} · {{ profile.role === 'ADMIN' ? '管理员' : '普通用户' }}</div>
          </div>
        </div>
        <el-form label-position="top" style="margin-top: 20px">
          <el-form-item label="用户名">
            <el-input :model-value="profile.username" disabled />
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="nickname" maxlength="30" placeholder="展示在系统右上角" />
          </el-form-item>
          <el-form-item label="注册时间">
            <el-input :model-value="(profile.createTime || '').replace('T', ' ')" disabled />
          </el-form-item>
          <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存基本信息</el-button>
        </el-form>
      </div>

      <div class="card">
        <div class="card-title">修改密码</div>
        <el-form ref="passwordRef" :model="passwordForm" :rules="passwordRules" label-position="top">
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入当前密码" />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="6~32 位" />
          </el-form-item>
          <el-form-item label="确认新密码" prop="confirm">
            <el-input v-model="passwordForm.confirm" type="password" show-password placeholder="再次输入新密码" />
          </el-form-item>
          <el-button type="primary" :loading="savingPassword" @click="changePassword">修改密码</el-button>
        </el-form>
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-title">
        <span>安全问题</span>
        <span class="sub">{{ profile.securityQuestion ? `当前问题：${profile.securityQuestion}` : '尚未设置' }}</span>
      </div>
      <el-alert
        title="设置安全问题后，忘记密码时可在登录页自助重置。答案将以 BCrypt 加密存储，管理员也无法查看。"
        type="info"
        show-icon
        :closable="false"
        style="margin-bottom: 18px"
      />
      <el-form label-position="top" class="security-form">
        <el-form-item label="安全问题">
          <el-input v-model="security.question" maxlength="100" placeholder="例如：我的第一只宠物名字？" />
        </el-form-item>
        <el-form-item label="安全问题答案">
          <el-input v-model="security.answer" maxlength="100" placeholder="设置新答案，留空则清除安全问题" />
        </el-form-item>
        <el-button type="primary" plain :loading="savingSecurity" @click="saveSecurity">保存安全问题</el-button>
      </el-form>
    </div>

    <el-dialog v-model="scopeVisible" title="监护人可见范围" width="460px">
      <div class="scope-list">
        <div class="scope-row">
          <span>分类消费占比</span>
          <el-switch v-model="scopeForm.categoryRatio" />
        </div>
        <div class="scope-row">
          <span>预算执行与超支提醒</span>
          <el-switch v-model="scopeForm.budget" />
        </div>
        <div class="scope-row">
          <span>金额区间（收支与结余以区间显示）</span>
          <el-switch v-model="scopeForm.incomeRange" @change="onRangeChange" />
        </div>
        <div class="scope-row">
          <span>精确金额（收支、结余、分类金额、预算余额与趋势金额）</span>
          <el-switch v-model="scopeForm.exactAmount" :disabled="!scopeForm.incomeRange" />
        </div>
        <div class="scope-row">
          <span>近 6 个月结余率趋势</span>
          <el-switch v-model="scopeForm.trend" />
        </div>
      </div>
      <template #footer>
        <el-button @click="scopeVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingScope" @click="saveScope">保存授权</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="accessVisible" title="数据访问记录" width="520px">
      <el-table :data="accessLogs" size="small" empty-text="暂无访问记录">
        <el-table-column label="访问时间" min-width="150">
          <template #default="{ row }">{{ (row.viewedAt || '').replace('T', ' ').slice(0, 16) }}</template>
        </el-table-column>
        <el-table-column label="查看者" prop="guardianNickname" min-width="110" />
        <el-table-column label="场景" width="90">
          <template #default>查看洞察</template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button type="primary" @click="accessVisible = false">知道了</el-button>
      </template>
    </el-dialog>

    <div class="card section-gap">
      <div class="card-title">账号安全建议</div>
      <ul class="notes">
        <li>密码建议包含字母、数字与符号，避免与其它网站重复。</li>
        <li>会话默认 30 分钟无操作过期，公共电脑使用后请主动退出。</li>
        <li>系统所有业务数据按 user_id 隔离，任何越权访问都会返回 404。</li>
        <li>如账号被管理员禁用，登录时会收到明确提示。</li>
      </ul>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { IDENTITY_OPTIONS } from '@/utils/identity'

const router = useRouter()
const store = useUserStore()
const profile = ref({})
const nickname = ref('')
const security = reactive({ question: '', answer: '' })
const savingProfile = ref(false)
const savingPassword = ref(false)
const savingSecurity = ref(false)
const passwordRef = ref()

const passwordForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const identityOptions = IDENTITY_OPTIONS
const identityValue = ref('')
const savingIdentity = ref(false)
const invite = ref(null)
const savingInvite = ref(false)
const guardians = ref([])
const scopeVisible = ref(false)
const scopeBinding = ref(null)
const savingScope = ref(false)
const scopeForm = reactive({
  categoryRatio: true,
  budget: true,
  incomeRange: true,
  exactAmount: false,
  trend: true
})
const accessVisible = ref(false)
const accessLogs = ref([])

const activeBindings = computed(() => guardians.value.filter((item) => item.status === 'ACTIVE'))
const pendingBindings = computed(() => guardians.value.filter((item) => item.status === 'PENDING'))

function scopeSummary(item) {
  try {
    const scope = JSON.parse(item.scopeJson || '{}')
    const parts = []
    if (scope.categoryRatio !== false) parts.push('分类占比')
    if (scope.budget !== false) parts.push('预算')
    if (scope.incomeRange !== false) parts.push(scope.exactAmount ? '精确金额（含分类与预算）' : '金额区间')
    if (scope.trend !== false) parts.push('趋势')
    return parts.length ? `可见：${parts.join(' / ')}` : '未授权任何内容'
  } catch (e) {
    return '可见：分类占比 / 预算'
  }
}

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '新密码长度需在 6~32 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

const initial = computed(() => (profile.value.nickname || profile.value.username || 'U').slice(0, 1).toUpperCase())

async function load() {
  profile.value = await userApi.profile()
  nickname.value = profile.value.nickname
  identityValue.value = profile.value.identity || 'EMPLOYEE'
  security.question = ''
  security.answer = ''
  await loadGuardians()
}

async function loadGuardians() {
  const data = await userApi.guardians()
  guardians.value = data.bindings || []
  invite.value = data.invite
}

async function saveIdentity() {
  savingIdentity.value = true
  try {
    await userApi.updateIdentity(identityValue.value)
    ElMessage.success('身份已更新')
    store.setUser({ ...store.user, identity: identityValue.value })
  } finally {
    savingIdentity.value = false
  }
}

async function createInvite() {
  savingInvite.value = true
  try {
    invite.value = await userApi.createInvite()
    ElMessage.success(`邀请码 ${invite.value.code} 已生成，10 分钟内有效`)
  } finally {
    savingInvite.value = false
  }
}

async function approve(item) {
  await userApi.approveGuardian(item.id)
  ElMessage.success('已同意绑定')
  await loadGuardians()
}

async function reject(item) {
  await userApi.rejectGuardian(item.id)
  ElMessage.success('已拒绝申请')
  await loadGuardians()
}

async function unbind(item) {
  await ElMessageBox.confirm(`确认解绑监护人「${item.guardianNickname || item.guardianUsername}」？解绑后对方立即失去访问权限。`, '解绑监护人', {
    type: 'warning',
    confirmButtonText: '解绑',
    cancelButtonText: '取消'
  })
  await userApi.unbindGuardian(item.id)
  ElMessage.success('已解绑')
  await loadGuardians()
}

function openScope(item) {
  scopeBinding.value = item
  let scope = {}
  try {
    scope = JSON.parse(item.scopeJson || '{}')
  } catch (e) {
    scope = {}
  }
  Object.assign(scopeForm, {
    categoryRatio: scope.categoryRatio !== false,
    budget: scope.budget !== false,
    incomeRange: scope.incomeRange !== false,
    exactAmount: scope.exactAmount === true,
    trend: scope.trend !== false
  })
  scopeVisible.value = true
}

function onRangeChange(value) {
  if (!value) {
    scopeForm.exactAmount = false
  }
}

async function saveScope() {
  savingScope.value = true
  try {
    await userApi.updateScope(scopeBinding.value.id, { ...scopeForm })
    ElMessage.success('授权范围已保存')
    scopeVisible.value = false
    await loadGuardians()
  } finally {
    savingScope.value = false
  }
}

async function openAccessLog() {
  accessLogs.value = await userApi.privacyAccess()
  accessVisible.value = true
}

async function saveProfile() {
  if (!nickname.value.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  savingProfile.value = true
  try {
    await userApi.updateProfile({ nickname: nickname.value.trim() })
    ElMessage.success('昵称已更新')
    await load()
    store.setUser({ ...store.user, nickname: nickname.value.trim() })
  } finally {
    savingProfile.value = false
  }
}

async function changePassword() {
  const valid = await passwordRef.value.validate().catch(() => false)
  if (!valid) return
  savingPassword.value = true
  try {
    await userApi.changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    ElMessage.success('密码已修改，请重新登录')
    store.setUser(null)
    router.replace('/login')
  } finally {
    savingPassword.value = false
  }
}

async function saveSecurity() {
  if (!security.question.trim() && security.answer.trim()) {
    ElMessage.warning('设置答案时必须填写安全问题')
    return
  }
  savingSecurity.value = true
  try {
    await userApi.updateSecurity({
      question: security.question.trim(),
      answer: security.answer.trim()
    })
    ElMessage.success('安全问题已更新')
    await load()
  } finally {
    savingSecurity.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.profile-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px;
  background: var(--raised-bg);
  border: 1px solid var(--border);
  border-radius: 8px;
}

.avatar {
  width: 48px;
  height: 48px;
  border-radius: 8px;
  background: var(--el-color-primary);
  color: #fffdf8;
  font-size: 20px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.profile-name {
  font-size: 17px;
  font-weight: 600;
}

.security-form {
  max-width: 560px;
}

.notes {
  margin: 0;
  padding-left: 18px;
  color: var(--text-sub);
  font-size: 13px;
  line-height: 2;
}

.identity-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.identity-tip {
  margin: 12px 0 0;
  font-size: 12px;
}

.guardian-invite {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--raised-bg);
}

.invite-label {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 4px;
}

.invite-box {
  margin-top: 12px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px dashed var(--border-strong);
  border-radius: 8px;
  background: var(--raised-bg);
}

.invite-code {
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 3px;
  color: var(--el-color-primary);
  font-variant-numeric: tabular-nums;
}

.binding-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 2px;
  border-bottom: 1px solid var(--border);
}

.binding-main {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  flex-wrap: wrap;
}

.pending-tag {
  border-radius: 4px;
}

.access-line {
  margin-top: 10px;
}

.empty-line {
  padding: 18px 0;
  font-size: 13px;
  color: var(--text-muted);
}

.scope-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.scope-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 0;
  border-bottom: 1px solid var(--border);
  font-size: 13px;
}
</style>
