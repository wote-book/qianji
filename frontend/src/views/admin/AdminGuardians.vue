<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">监护关系</h2>
        <p class="page-desc">管理监护人与被监护人的绑定关系。管理员只能看到关系元数据，无法查看任何用户的账目内容。</p>
      </div>
      <el-button :loading="exporting" @click="exportCsv">
        <el-icon><Download /></el-icon>
        <span>导出 CSV</span>
      </el-button>
    </div>

    <div class="card">
      <div class="filter-bar">
        <el-input v-model="filters.keyword" placeholder="监护人 / 被监护人用户名或昵称" clearable style="width: 260px" @keyup.enter="search" />
        <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="待确认" value="PENDING" />
          <el-option label="生效中" value="ACTIVE" />
          <el-option label="已拒绝" value="REJECTED" />
          <el-option label="已解绑" value="UNBOUND" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" empty-text="暂无监护关系">
        <el-table-column label="ID" prop="id" width="70" />
        <el-table-column label="监护人" min-width="130">
          <template #default="{ row }">
            {{ row.guardianNickname || row.guardianUsername }}
            <div class="muted small">@{{ row.guardianUsername }}</div>
          </template>
        </el-table-column>
        <el-table-column label="被监护人" min-width="130">
          <template #default="{ row }">
            {{ row.wardNickname || row.wardUsername }}
            <div class="muted small">@{{ row.wardUsername }} · {{ row.identityLabel }}</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" effect="plain" size="small" class="status-tag">
              {{ row.statusLabel }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="申请时间" min-width="150">
          <template #default="{ row }">{{ datetime(row.requestedAt) }}</template>
        </el-table-column>
        <el-table-column label="生效时间" min-width="150">
          <template #default="{ row }">{{ datetime(row.activatedAt) }}</template>
        </el-table-column>
        <el-table-column label="解绑原因" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.unbindReason || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING' || row.status === 'ACTIVE'"
              text
              type="danger"
              size="small"
              @click="openUnbind(row)"
            >
              强制解绑
            </el-button>
            <span v-else class="muted small">—</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <span class="muted">共 {{ total }} 条关系</span>
        <el-pagination
          v-model:current-page="pageNum"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="sizes, prev, pager, next"
          background
          @current-change="load"
          @size-change="onSizeChange"
        />
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-title">治理说明</div>
      <ul class="notes">
        <li>强制解绑会立即使监护人失去访问权限，并在关系日志中记录操作人与原因。</li>
        <li>管理员不参与绑定审批，绑定需由被监护人在用户端确认。</li>
        <li>本页仅展示账号、状态与时间，不包含任何消费数据。</li>
      </ul>
    </div>

    <el-dialog v-model="unbindVisible" title="强制解绑监护关系" width="440px">
      <p class="muted">
        即将解绑「{{ current?.guardianNickname || current?.guardianUsername }}」与
        「{{ current?.wardNickname || current?.wardUsername }}」的关系，解绑后对方立即失去访问权限。
      </p>
      <el-input
        v-model="reason"
        type="textarea"
        :rows="3"
        maxlength="200"
        show-word-limit
        placeholder="请填写解绑原因（必填），将写入操作日志"
      />
      <template #footer>
        <el-button @click="unbindVisible = false">取消</el-button>
        <el-button type="danger" :loading="unbinding" @click="confirmUnbind">确认解绑</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi, downloadBlob } from '@/api'

const filters = reactive({ keyword: '', status: '' })
const rows = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const exporting = ref(false)

const unbindVisible = ref(false)
const unbinding = ref(false)
const current = ref(null)
const reason = ref('')

async function load() {
  loading.value = true
  try {
    const data = await adminApi.guardianBindings({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    rows.value = data.list || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  pageNum.value = 1
  load()
}

function reset() {
  filters.keyword = ''
  filters.status = ''
  pageNum.value = 1
  load()
}

function onSizeChange(size) {
  pageSize.value = size
  pageNum.value = 1
  load()
}

function statusType(status) {
  if (status === 'ACTIVE') return 'success'
  if (status === 'PENDING') return 'warning'
  if (status === 'UNBOUND') return 'info'
  return 'danger'
}

function openUnbind(row) {
  current.value = row
  reason.value = ''
  unbindVisible.value = true
}

async function confirmUnbind() {
  if (!reason.value.trim()) {
    ElMessage.warning('请填写解绑原因')
    return
  }
  unbinding.value = true
  try {
    await adminApi.unbindGuardian(current.value.id, reason.value.trim())
    ElMessage.success('已强制解绑')
    unbindVisible.value = false
    await load()
  } finally {
    unbinding.value = false
  }
}

async function exportCsv() {
  exporting.value = true
  try {
    const blob = await adminApi.exportGuardianBindings({
      keyword: filters.keyword || undefined,
      status: filters.status || undefined
    })
    downloadBlob(blob, '监护关系.csv')
    ElMessage.success('已导出 CSV')
  } finally {
    exporting.value = false
  }
}

function datetime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—'
}

onMounted(load)
</script>

<style scoped>
.small {
  font-size: 11.5px;
}

.status-tag {
  border-radius: 4px;
}

.notes {
  margin: 0;
  padding-left: 18px;
  color: var(--text-sub);
  font-size: 13px;
  line-height: 2;
}
</style>
