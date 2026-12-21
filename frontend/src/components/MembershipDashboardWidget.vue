<template>
  <section class="membership-overview-section">
    <div class="membership-overview-head">
      <div class="head-left">
        <h2>数字会员</h2>
        <span>独立统计，不计入上方硬件资产总值</span>
      </div>
      <RouterLink to="/memberships" class="head-link">查看全部 →</RouterLink>
    </div>

    <!-- 与总览顶部 4 个硬件 KPI 保持完全一致的卡片风格 -->
    <div class="metric-grid">
      <article class="card metric-card clickable" @click="go('/memberships')">
        <span>会员总支出</span>
        <strong>{{ summary ? money(summary.totalSpendCny) : '—' }}</strong>
        <small class="subtle-note">
          {{ summary ? (summary.undatedSpendCny > 0 ? `含未定日期 ${money(summary.undatedSpendCny)}` : '全时段累计') : (error ? '加载失败' : '加载中…') }}
        </small>
      </article>
      <article class="card metric-card clickable" @click="go('/memberships')">
        <span>会员数量</span>
        <strong>{{ summary ? `${summary.totalMembershipCount} 项` : '—' }}</strong>
        <small>{{ summary ? `使用中 ${summary.activeCount} 项` : '—' }}</small>
      </article>
      <article class="card metric-card clickable" @click="go('/memberships?tab=stats')">
        <span>预估月均订阅</span>
        <strong>{{ summary ? money(summary.estimatedMonthlyRecurringCny) : '—' }}</strong>
        <small>{{ summary ? `年化 ${money(summary.estimatedYearlyRecurringCny)}` : '—' }}</small>
      </article>
      <article class="card metric-card clickable" @click="go('/memberships?expireBucket=WITHIN_30')">
        <span>待关注提醒</span>
        <strong>{{ summary ? `${summary.noticeCount} 项` : '—' }}</strong>
        <small :class="{ warn: (summary?.noticeCount || 0) > 0 }">
          {{ noticeSubtitle }}
        </small>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchExpiringMemberships, fetchMembershipSummary } from '@/api/memberships'
import type { MembershipExpiringItem, MembershipSummary } from '@/types/membership'

const router = useRouter()
const summary = ref<MembershipSummary>()
const topExpiring = ref<MembershipExpiringItem | null>(null)
const error = ref(false)

const money = (value: unknown = 0) => {
  const num = Number(value)
  return `¥ ${(Number.isFinite(num) ? num : 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

const noticeSubtitle = computed(() => {
  if (!summary.value) return '—'
  if (summary.value.noticeCount === 0) return '近期无到期项'
  if (topExpiring.value) {
    return topExpiring.value.daysRemaining < 0
      ? `${topExpiring.value.name} · 已逾期 ${Math.abs(topExpiring.value.daysRemaining)} 天`
      : `${topExpiring.value.name} · 剩 ${topExpiring.value.daysRemaining} 天`
  }
  return `30 天内 ${summary.value.within30Count} 项`
})

const go = (path: string) => router.push(path)

onMounted(async () => {
  try {
    const [sum, exp] = await Promise.all([
      fetchMembershipSummary({ granularity: 'year' }),
      fetchExpiringMemberships({ limit: 1 }),
    ])
    summary.value = sum
    topExpiring.value = exp.items?.[0] || null
  } catch {
    error.value = true
  }
})
</script>

<style scoped>
.membership-overview-section {
  margin-top: 24px;
}
.membership-overview-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.head-left {
  display: flex;
  align-items: baseline;
  gap: 10px;
}
.head-left h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--dl-text);
}
.head-left span {
  font-size: 12px;
  color: var(--dl-muted);
}
.head-link {
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text);
  font-size: 12px;
  font-weight: 600;
  text-decoration: none;
  transition: background .15s;
}
.head-link:hover {
  background: #dfe2db;
}
.metric-card.clickable {
  cursor: pointer;
  transition: transform .15s ease, box-shadow .15s ease;
}
.metric-card.clickable:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 28px rgba(0, 0, 0, .07);
}
.metric-card small.subtle-note {
  color: var(--dl-muted);
}
.metric-card small.warn {
  color: #b77409;
}
</style>
