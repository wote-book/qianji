<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">
          智能财务简报
          <el-tag v-if="identityLabelText" size="small" effect="plain" class="identity-tag">{{ identityLabelText }}</el-tag>
        </h2>
        <p class="page-desc">系统先在本地聚合本月与上月收支、日常支出节奏、预算、目标与异常，再将脱敏摘要交给模型生成自然语言总结；失败时自动降级为规则简报。</p>
      </div>
      <div class="inline-form">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" :clearable="false" style="width: 150px" />
        <el-button type="primary" :icon="MagicStick" :loading="loading" @click="generate">
          {{ loading ? '生成中…' : '生成简报' }}
        </el-button>
      </div>
    </div>

    <div class="brief-guide">
      <span class="guide-label">简报包含</span>
      <span class="guide-item"><b>收支与储蓄</b>收入、支出、结余与储蓄率，并和上月对比</span>
      <span class="guide-item"><b>日常节奏</b>当月对比今天与昨天，历史月份看日均与最高支出日</span>
      <span class="guide-item"><b>消费结构</b>支出 TOP3 分类及占比</span>
      <span class="guide-item"><b>预算与目标</b>预算执行率、目标完成度、异常提示与 2 条建议</span>
    </div>

    <div v-if="brief" class="card section-gap brief-card">
      <div class="brief-head">
        <div>
          <div class="brief-title">{{ brief.period || month }} 财务简报</div>
          <div class="muted">生成时间：{{ generatedAt }}</div>
        </div>
        <div class="brief-tags">
          <el-tag :type="brief.source === 'MODEL' ? 'success' : 'info'" effect="light" class="tag-soft">
            {{ brief.source === 'MODEL' ? '模型生成' : '规则生成' }}
          </el-tag>
          <el-tag v-if="brief.degraded" type="warning" effect="light" class="tag-soft">已降级</el-tag>
        </div>
      </div>
      <el-divider />
      <div class="brief-content" v-html="renderContent(brief.content)"></div>
      <div class="brief-foot muted">
        简报基于当前账号在 {{ brief.period || month }} 的真实数据生成，仅作为个人理财参考，不构成投资建议。
      </div>
    </div>

    <div v-else class="card section-gap empty-card">
      <el-icon><MagicStick /></el-icon>
      <div class="empty-title">{{ loading ? '正在分析你的财务数据…' : '点击右上角生成简报' }}</div>
      <div class="muted">建议在每月月末生成，便于复盘当月消费结构与预算执行情况。</div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import { briefApi } from '@/api'
import { currentMonth } from '@/utils/format'
import { useUserStore } from '@/stores/user'
import { identityLabel } from '@/utils/identity'

const store = useUserStore()
const identityLabelText = computed(() => (store.identity ? identityLabel(store.identity) : ''))

const month = ref(currentMonth())
const brief = ref(null)
const loading = ref(false)
const generatedAt = ref('')

function renderContent(text) {
  if (!text) return ''
  const escaped = String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
  const lines = escaped.split(/\r?\n/)
  let html = ''
  let inList = false
  for (const raw of lines) {
    const line = raw.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    if (/^\s*[-•]\s+/.test(raw)) {
      if (!inList) {
        html += '<ul>'
        inList = true
      }
      html += `<li>${line.replace(/^\s*[-•]\s+/, '')}</li>`
      continue
    }
    if (inList) {
      html += '</ul>'
      inList = false
    }
    if (line.trim()) {
      html += `<p>${line}</p>`
    }
  }
  if (inList) {
    html += '</ul>'
  }
  return html
}

async function generate() {
  loading.value = true
  try {
    brief.value = await briefApi.generate(month.value)
    generatedAt.value = new Date().toLocaleString('zh-CN')
    if (brief.value.degraded) {
      ElMessage.info('模型不可用，已自动使用规则简报')
    }
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.brief-guide {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px 22px;
  padding: 12px 16px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--raised-bg);
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text-sub);
}

.brief-guide .guide-label {
  font-weight: 600;
  color: var(--text-main);
}

.brief-guide .guide-item b {
  margin-right: 6px;
  color: var(--text-main);
  font-weight: 600;
}

.brief-card {
  padding: 26px 30px;
  background: var(--card-bg);
}

.brief-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.brief-title {
  font-size: 18px;
  font-weight: 600;
}

.brief-tags {
  display: flex;
  gap: 8px;
}

.brief-content {
  line-height: 2;
  font-size: 15px;
  color: var(--text-main);
}

.brief-content :deep(p) {
  margin: 0 0 14px;
}

.brief-content :deep(strong) {
  font-weight: 700;
  color: #1f2937;
}

.brief-content :deep(ul) {
  margin: 0 0 14px;
  padding-left: 20px;
}

.brief-content :deep(li) {
  margin-bottom: 6px;
}

.brief-content :deep(p:last-child),
.brief-content :deep(ul:last-child) {
  margin-bottom: 0;
}

.brief-foot {
  margin-top: 22px;
  padding-top: 14px;
  border-top: 1px dashed var(--border);
  font-size: 11.5px;
}

.empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 220px;
  text-align: center;
}

.empty-card .el-icon {
  font-size: 32px;
  color: var(--text-muted);
}

.empty-title {
  font-size: 15px;
  font-weight: 600;
}

.identity-tag {
  margin-left: 6px;
  border-radius: 4px;
  vertical-align: middle;
}
</style>
