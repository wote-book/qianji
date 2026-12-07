<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">{{ data.ward?.nickname || '消费洞察' }}</h2>
        <p class="page-desc">
          {{ data.ward?.identityLabel || '未设置身份' }} · 仅展示被监护人授权范围内的聚合数据 · 当前授权：{{ scopeText }}
        </p>
      </div>
      <div class="head-actions">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" :clearable="false" @change="load" />
        <el-button :icon="Back" @click="router.push('/guardian/wards')">返回</el-button>
      </div>
    </div>

    <div class="grid grid-3">
      <div class="card stat-block">
        <div class="stat-label">本月结余</div>
        <div class="stat-value">{{ netText }}</div>
        <div class="stat-foot">{{ overviewModeText }}</div>
      </div>
      <div class="card stat-block">
        <div class="stat-label">储蓄率</div>
        <div class="stat-value">{{ data.overview?.savingsRate == null ? '—' : data.overview.savingsRate + '%' }}</div>
        <div class="stat-foot">结余 ÷ 收入</div>
      </div>
      <div class="card stat-block">
        <div class="stat-label">支出环比</div>
        <div class="stat-value">{{ changeText }}</div>
        <div class="stat-foot">相对上月支出</div>
      </div>
    </div>

    <div class="grid grid-2 section-gap">
      <div class="card">
        <div class="card-title">
          <span>支出结构</span>
          <span class="sub">{{ hasAmount ? '含金额与占比' : '仅占比，不含金额' }}</span>
        </div>
        <div v-if="!data.categories?.length" class="empty">对方未授权分类占比，或本月暂无支出</div>
        <div v-else class="cat-list">
          <div v-for="item in data.categories" :key="item.name" class="cat-row">
            <div class="cat-head">
              <span>{{ item.name }}</span>
              <span class="cat-ratio">
                <template v-if="item.amount != null">{{ formatAmount(item.amount) }} 元 · </template>{{ item.ratio }}%
              </span>
            </div>
            <div class="progress-line"><span class="bar" :style="{ width: Math.min(item.ratio, 100) + '%' }" /></div>
            <div class="cat-change" :class="{ up: item.change > 0, down: item.change < 0 }">
              <template v-if="item.change == null">上月无可比数据</template>
              <template v-else-if="item.change > 0">较上月上升 {{ item.change }} 个百分点</template>
              <template v-else-if="item.change < 0">较上月下降 {{ Math.abs(item.change) }} 个百分点</template>
              <template v-else>与上月持平</template>
            </div>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="card-title">
          <span>预算执行</span>
          <span class="sub">{{ hasAmount ? '执行率与金额' : '执行率与超支提醒' }}</span>
        </div>
        <div v-if="!data.budget" class="empty">对方未授权预算信息</div>
        <div v-else-if="!data.budget.hasBudget" class="empty">本月尚未设置预算</div>
        <div v-else class="budget-block">
          <div class="budget-line">
            <span>执行率</span>
            <b :class="levelClass">{{ data.budget.ratio }}%</b>
          </div>
          <div class="progress-line">
            <span class="bar" :class="levelClass" :style="{ width: Math.min(data.budget.ratio, 100) + '%' }" />
          </div>
          <div v-if="data.budget.limitAmt != null" class="budget-amount">
            <span>已用 {{ formatAmount(data.budget.usedAmt) }} / {{ formatAmount(data.budget.limitAmt) }} 元</span>
            <span>剩余 {{ formatAmount(data.budget.remainAmt) }} 元</span>
          </div>
          <div class="budget-hint" :class="levelClass">{{ levelText }}</div>
        </div>

        <div class="card-title sub-title">近 6 个月结余率</div>
        <EChart v-if="data.trend?.length" :option="trendOption" height="200px" />
        <div v-else class="empty">对方未授权趋势数据</div>
      </div>
    </div>

    <div class="card section-gap">
      <div class="card-title">
        <span>值得关注的信号</span>
        <span class="sub">规则生成，仅供参考</span>
      </div>
      <div v-if="!data.insights?.length" class="empty">本月没有发现明显异常</div>
      <div v-else class="insight-list">
        <div v-for="(item, index) in data.insights" :key="index" class="insight-item" :class="item.level.toLowerCase()">
          <div class="insight-title">{{ item.title }}</div>
          <div class="insight-detail">{{ item.detail }}</div>
        </div>
      </div>
      <div class="advice">
        <div class="advice-label">沟通建议</div>
        <p>{{ data.advice }}</p>
      </div>
    </div>

    <p class="privacy-foot">
      本次查看已记录访问日志，被监护人可在「个人设置 → 监护人」中查看。
    </p>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Back } from '@element-plus/icons-vue'
import { guardianApi } from '@/api'
import EChart from '@/components/EChart.vue'

const route = useRoute()
const router = useRouter()
const month = ref(new Date().toISOString().slice(0, 7))
const data = ref({})

const hasAmount = computed(() => data.value.overview?.mode === 'EXACT')

const scopeText = computed(() => {
  const mode = data.value.overview?.mode
  if (mode === 'EXACT') return '精确金额（含分类、预算与趋势金额）'
  if (mode === 'RANGE') return '金额区间（分类仅占比）'
  return '未授权金额'
})

function formatAmount(value) {
  const num = Number(value || 0)
  return num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })
}

const netText = computed(() => {
  const overview = data.value.overview || {}
  if (overview.mode === 'EXACT') return `${overview.net} 元`
  if (overview.mode === 'RANGE') return overview.netRange || '—'
  return '未授权'
})

const overviewModeText = computed(() => {
  const mode = data.value.overview?.mode
  if (mode === 'EXACT') return '用户已授权精确金额'
  if (mode === 'RANGE') return '仅显示金额区间'
  return '对方未授权金额信息'
})

const changeText = computed(() => {
  const rate = data.value.overview?.expenseChangeRate
  if (rate == null) return '—'
  return `${rate > 0 ? '+' : ''}${rate}%`
})

const levelClass = computed(() => {
  const level = data.value.budget?.level
  if (level === 'RED') return 'danger'
  if (level === 'YELLOW') return 'warn'
  return 'ok'
})

const levelText = computed(() => {
  const level = data.value.budget?.level
  if (level === 'RED') return '已超出预算，建议一起盘点固定支出'
  if (level === 'YELLOW') return '接近预算上限，后续支出需要留意'
  return '预算处于安全区间'
})

const trendOption = computed(() => ({
  tooltip: {
    trigger: 'axis',
    formatter: (params) => {
      const item = (data.value.trend || [])[params[0].dataIndex] || {}
      const lines = [`${item.month || ''}<br/>结余率 ${item.savingsRate ?? '—'}%`]
      if (item.net != null) {
        lines.push(`结余 ${formatAmount(item.net)} 元`)
      }
      return lines.join('<br/>')
    }
  },
  grid: { left: 8, right: 16, top: 20, bottom: 8, containLabel: true },
  xAxis: {
    type: 'category',
    data: (data.value.trend || []).map((item) => item.month.slice(5) + ' 月'),
    axisTick: { show: false },
    axisLabel: { fontSize: 11 }
  },
  yAxis: { type: 'value', axisLabel: { formatter: '{value}%', fontSize: 11 }, splitLine: { lineStyle: { color: '#efece3' } } },
  series: [{
    type: 'line',
    smooth: false,
    symbolSize: 5,
    lineStyle: { width: 2, color: '#2b4257' },
    itemStyle: { color: '#2b4257' },
    areaStyle: { color: 'rgba(43,66,87,0.06)' },
    data: (data.value.trend || []).map((item) => item.savingsRate)
  }]
}))

async function load() {
  data.value = await guardianApi.insights(route.params.id, month.value)
}

onMounted(load)
</script>

<style scoped>
.head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.stat-block {
  padding: 18px;
}

.stat-label {
  font-size: 12.5px;
  color: var(--text-sub);
}

.stat-value {
  margin-top: 10px;
  font-size: 24px;
  font-weight: 600;
  color: var(--text-main);
  font-variant-numeric: tabular-nums;
}

.stat-foot {
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--text-muted);
}

.cat-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cat-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  margin-bottom: 6px;
}

.cat-ratio {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.bar {
  background: #2b4257;
}

.cat-change {
  margin-top: 6px;
  font-size: 11.5px;
  color: var(--text-muted);
}

.cat-change.up {
  color: #a8472f;
}

.cat-change.down {
  color: #2f7a5a;
}

.budget-line {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  margin-bottom: 8px;
}

.budget-amount {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-sub);
  font-variant-numeric: tabular-nums;
}

.budget-hint {
  margin-top: 10px;
  font-size: 12.5px;
}

.budget-hint.ok,
.budget-line b.ok {
  color: var(--money-income);
}

.budget-hint.warn,
.budget-line b.warn {
  color: #a8843f;
}

.budget-hint.danger,
.budget-line b.danger {
  color: var(--money-expense);
}

.budget-block .bar {
  margin-bottom: 0;
}

.sub-title {
  margin-top: 26px;
}

.insight-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.insight-item {
  padding: 12px 14px;
  border: 1px solid var(--border);
  border-left: 2px solid var(--border-strong);
  border-radius: 6px;
  background: var(--raised-bg);
}

.insight-item.high {
  border-left-color: #a8472f;
}

.insight-item.medium {
  border-left-color: #a8843f;
}

.insight-item.good {
  border-left-color: #2f7a5a;
}

.insight-title {
  font-size: 13px;
  font-weight: 600;
}

.insight-detail {
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--text-sub);
  line-height: 1.8;
}

.advice {
  margin-top: 18px;
  padding: 14px 16px;
  background: var(--raised-bg);
  border: 1px solid var(--border);
  border-radius: 8px;
}

.advice-label {
  font-size: 12px;
  color: var(--text-muted);
}

.advice p {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-main);
}

.privacy-foot {
  margin: 18px 0 0;
  font-size: 11.5px;
  color: var(--text-muted);
  text-align: center;
}

.empty {
  color: var(--text-muted);
  font-size: 13px;
  padding: 18px 0;
}

@media (max-width: 1100px) {
  .grid-3 {
    grid-template-columns: 1fr;
  }
}
</style>
