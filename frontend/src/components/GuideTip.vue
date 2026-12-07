<template>
  <div v-if="content && !dismissed" class="guide-tip">
    <div class="guide-icon">
      <el-icon><Compass /></el-icon>
    </div>
    <div class="guide-body">
      <div class="guide-title">
        {{ content.title }}
        <span class="guide-badge">新手引导</span>
      </div>
      <div class="guide-desc">{{ content.desc }}</div>
    </div>
    <div class="guide-actions">
      <el-button
        v-if="key === 'categories'"
        type="primary"
        size="small"
        :loading="saving"
        @click="useSystemCategories"
      >
        使用系统分类并返回
      </el-button>
      <el-button size="small" @click="backToGuide">
        {{ key === 'categories' ? '我稍后再弄' : '完成，返回引导' }}
      </el-button>
    </div>
    <button class="guide-close" type="button" aria-label="关闭提示" @click="dismissed = true">×</button>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { userApi } from '@/api'

const route = useRoute()
const router = useRouter()
const saving = ref(false)
const dismissed = ref(false)

const key = computed(() => (typeof route.query.guide === 'string' ? route.query.guide : ''))

const guides = {
  accounts: {
    title: '先创建一个账户',
    desc: '点击右上角「新建账户」，填写账户名称与期初余额。账户是余额的唯一载体，记一笔时必须选择用哪个账户支付。'
  },
  categories: {
    title: '确认你的分类',
    desc: '系统已准备好 12 个预设分类，可直接使用；也可以点击右上角「新增分类」添加自己的用途，例如「早餐」「房租」「副业收入」。分类步骤在你使用系统分类或新增分类后自动完成。'
  },
  records: {
    title: '记录第一笔流水',
    desc: '点击右上角「记一笔」，金额、支付方式（账户）、用途（分类）为必填项，日期、时间与备注按需填写；保存后账户余额会自动更新。'
  },
  budgets: {
    title: '设置本月预算',
    desc: '点击右上角「设置预算」，可以选择总预算或按分类设置；预算只统计支出，执行率会按当月支出实时计算。'
  },
  goals: {
    title: '建立理财目标',
    desc: '点击「新建目标」，填写目标名称、目标金额与截止日期；之后可以手工存入，进度会同步更新。'
  },
  guardian: {
    title: '绑定监护人（可选）',
    desc: '在「监护管理」中生成 6 位邀请码并发给监护人；对方绑定并经你批准后，只能查看你授权范围内的消费结构与比例。'
  }
}

const content = computed(() => guides[key.value] || null)

watch(
  () => route.query.guide,
  () => {
    dismissed.value = false
  }
)

async function useSystemCategories() {
  saving.value = true
  try {
    await userApi.confirmCategory()
    ElMessage.success('已使用系统分类')
    window.dispatchEvent(new CustomEvent('finance:onboarding-refresh'))
    router.push('/onboarding')
  } finally {
    saving.value = false
  }
}

function backToGuide() {
  router.push('/onboarding')
}
</script>

<style scoped>
.guide-tip {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin: 16px 28px 0;
  padding: 14px 16px;
  border: 1px solid rgba(143, 166, 184, 0.45);
  border-left: 3px solid var(--el-color-primary);
  border-radius: 8px;
  background: var(--raised-bg);
}

.guide-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 6px;
  background: var(--card-bg);
  border: 1px solid var(--border);
  color: var(--el-color-primary);
  flex-shrink: 0;
}

.guide-body {
  flex: 1;
  min-width: 0;
}

.guide-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--text-main);
}

.guide-badge {
  padding: 1px 7px;
  border-radius: 10px;
  background: var(--card-bg);
  border: 1px solid var(--border);
  color: var(--text-sub);
  font-size: 11px;
  font-weight: 400;
}

.guide-desc {
  margin-top: 5px;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--text-sub);
}

.guide-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  padding-right: 18px;
}

.guide-close {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 22px;
  height: 22px;
  border: none;
  background: transparent;
  color: var(--text-muted);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
}

.guide-close:hover {
  color: var(--text-main);
}

@media (max-width: 900px) {
  .guide-tip {
    flex-wrap: wrap;
    margin: 12px 16px 0;
  }

  .guide-actions {
    width: 100%;
    justify-content: flex-end;
    padding-right: 0;
    margin-top: 4px;
  }
}
</style>
