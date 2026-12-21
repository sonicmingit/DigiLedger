<template>
  <AsyncState :loading="loading" :error="error" :empty="!summary" @retry="load">
    <div v-if="summary" class="stats-panel">
      <section class="metric-grid">
        <article class="card metric-card dark-card">
          <span>总支出（全时段）</span>
          <strong>{{ money(summary.totalSpendCny) }}</strong>
          <small class="muted-on-dark">
            {{ summary.undatedSpendCny > 0 ? `含未定日期 ${money(summary.undatedSpendCny)}` : '全部已标注日期' }}
          </small>
        </article>
        <article class="card metric-card">
          <span>预估月均固定订阅</span>
          <strong>{{ money(summary.estimatedMonthlyRecurringCny) }}</strong>
          <small>年化 {{ money(summary.estimatedYearlyRecurringCny) }}（{{ summary.activePricedRecurringCount }} 项有价）</small>
        </article>
        <article class="card metric-card">
          <span>30 天 / 90 天内到期</span>
          <strong>{{ summary.within30Count }} / {{ summary.within90Count }} 项</strong>
          <small class="warn-text">待关注 {{ summary.noticeCount }} 项</small>
        </article>
        <article class="card metric-card">
          <span>数据质量提示</span>
          <strong>{{ summary.missingAmountRecordCount }} / {{ summary.pendingFxRecordCount }} / {{ summary.noRecordMembershipCount }}</strong>
          <small class="muted-text">缺原价 / 待折算 / 无流水</small>
        </article>
      </section>

      <div class="stats-bento">
        <article class="card bento-card">
          <div class="card-head">
            <h2>按分类总支出（合计 {{ money(summary.totalSpendCny) }}）</h2>
            <span class="subtle">截至 {{ summary.asOfDate }}</span>
          </div>
          <div v-if="summary.byCategory.length" class="cat-bars">
            <div v-for="cat in summary.byCategory" :key="cat.categoryCode" class="cat-bar-row">
              <div class="cat-bar-meta">
                <span>
                  <i class="cat-dot" :style="{ background: cat.color || '#7a8075' }" />
                  <strong>{{ cat.categoryName }}</strong>
                  <small>· {{ cat.membershipCount }} 项</small>
                </span>
                <strong>{{ money(cat.totalSpendCny) }} <small>({{ percent(cat.totalSpendCny) }}%)</small></strong>
              </div>
              <div class="progress-track">
                <div
                  class="progress-fill"
                  :style="{
                    width: `${cat.totalSpendCny > 0 ? Math.max(4, (cat.totalSpendCny / maxCategorySpend) * 100) : 0}%`,
                    background: cat.color || '#b7ff3c',
                  }"
                />
              </div>
            </div>
          </div>
          <div v-else class="empty-inline">暂无分类支出数据</div>
          <p v-if="summary.pendingFxRecordCount > 0" class="fx-hint">
            注：有 {{ summary.pendingFxRecordCount }} 条外币流水尚未填写汇率/折算金额，暂未计入 CNY 合计。
          </p>
        </article>

        <div class="stats-side">
          <article class="card bento-card">
            <div class="card-head"><h2>按计费类型拆分</h2></div>
            <div class="type-list">
              <div v-for="row in summary.byBillingType" :key="row.billingType" class="type-row">
                <span>{{ BILLING_TYPE_LABEL[row.billingType] }} · {{ row.count }} 项</span>
                <strong>{{ money(row.totalSpendCny) }}</strong>
              </div>
            </div>
          </article>

          <article class="card bento-card">
            <div class="card-head">
              <h2>支出趋势</h2>
              <div class="gran-switch">
                <button type="button" :class="{ active: granularity === 'year' }" @click="setGran('year')">按年</button>
                <button type="button" :class="{ active: granularity === 'month' }" @click="setGran('month')">按月</button>
              </div>
            </div>
            <div v-if="trendSlice.length" class="trend-bars">
              <div v-for="b in trendSlice" :key="b.bucket" class="trend-col">
                <span class="trend-val">{{ shortMoney(b.amountCny) }}</span>
                <div
                  class="trend-pill"
                  :class="{ current: b.bucket === trendSlice[trendSlice.length - 1]?.bucket }"
                  :style="{ height: `${trendHeight(b.amountCny)}px` }"
                />
                <span class="trend-label">{{ b.bucket }}</span>
              </div>
            </div>
            <div v-else class="empty-inline">暂无带日期流水</div>
          </article>
        </div>
      </div>

      <div class="export-bar card">
        <span class="subtle">导出严格采用脱敏白名单，不包含激活码、密文、账号提示与备注。</span>
        <div class="export-actions">
          <button type="button" class="secondary-button export-link" :disabled="exporting" @click="downloadExport('csv', 'memberships')">导出会员 CSV</button>
          <button type="button" class="secondary-button export-link" :disabled="exporting" @click="downloadExport('csv', 'records')">导出流水 CSV</button>
          <button type="button" class="secondary-button export-link" :disabled="exporting" @click="downloadExport('json', 'memberships')">导出 JSON</button>
        </div>
      </div>
    </div>
  </AsyncState>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AsyncState from './AsyncState.vue'
import { exportMemberships, fetchMembershipSummary } from '@/api/memberships'
import { BILLING_TYPE_LABEL, type MembershipSummary } from '@/types/membership'

const loading = ref(true)
const exporting = ref(false)
const error = ref('')
const summary = ref<MembershipSummary>()
const granularity = ref<'year' | 'month'>('year')

const money = (v = 0) => `¥ ${Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
const shortMoney = (v = 0) => (v >= 1000 ? `¥${(v / 1000).toFixed(1)}k` : `¥${Math.round(v)}`)
const maxCategorySpend = computed(() => Math.max(1, ...(summary.value?.byCategory.map(c => c.totalSpendCny) || [1])))
const percent = (amount: number) => {
  const total = summary.value?.totalSpendCny || 0
  if (!total) return '0.0'
  return ((amount / total) * 100).toFixed(1)
}
const trendSlice = computed(() => (summary.value?.trend || []).slice(-12))
const maxTrend = computed(() => Math.max(1, ...trendSlice.value.map(t => t.amountCny)))
const trendHeight = (v: number) => Math.max(8, Math.round((v / maxTrend.value) * 96))

async function load() {
  loading.value = true
  error.value = ''
  try {
    summary.value = await fetchMembershipSummary({ granularity: granularity.value })
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function setGran(next: 'year' | 'month') {
  if (granularity.value === next) return
  granularity.value = next
  load()
}

async function downloadExport(format: 'json' | 'csv', scope: 'memberships' | 'records') {
  if (exporting.value) return
  exporting.value = true
  try {
    const res = await exportMemberships(format, scope)
    const text = typeof res.content === 'string' ? res.content : JSON.stringify(res.content, null, 2)
    const blob = new Blob([format === 'csv' ? `\uFEFF${text}` : text], {
      type: res.contentType || (format === 'csv' ? 'text/csv;charset=utf-8' : 'application/json;charset=utf-8'),
    })
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = res.filename || `memberships-${scope}.${format}`
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
  } catch (e) {
    ElMessage.error((e as Error).message || '导出失败')
  } finally {
    exporting.value = false
  }
}

defineExpose({ reload: load })
onMounted(load)
</script>

<style scoped>
.stats-panel { display: flex; flex-direction: column; gap: 20px; }
.dark-card span { color: rgba(255,255,255,.68); }
.dark-card strong { color: #fff; }
.dark-card small.muted-on-dark { color: var(--dl-lime); }
.metric-card small.warn-text { color: #b77409; }
.metric-card small.muted-text { color: var(--dl-muted); }
.stats-bento { display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(300px, 1fr); gap: 20px; }
.stats-side { display: flex; flex-direction: column; gap: 20px; }
.bento-card { padding: 22px 24px; }
.card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; gap: 12px; }
.card-head h2 { margin: 0; font-size: 16px; }
.cat-bars { display: flex; flex-direction: column; gap: 14px; }
.cat-bar-meta { display: flex; justify-content: space-between; align-items: center; font-size: 13px; margin-bottom: 6px; }
.cat-bar-meta > span { display: inline-flex; align-items: center; gap: 8px; }
.cat-bar-meta small { color: var(--dl-muted); font-weight: 500; }
.cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: none; }
.bento-card .progress-track { background: var(--dl-bg-alt); height: 10px; }
.fx-hint { margin: 16px 0 0; font-size: 12px; color: #a6670b; }
.type-list { display: flex; flex-direction: column; gap: 12px; }
.type-row { display: flex; justify-content: space-between; font-size: 13px; color: var(--dl-text-secondary); }
.type-row strong { color: var(--dl-text); }
.gran-switch { display: inline-flex; background: var(--dl-bg-alt); border-radius: 999px; padding: 3px; }
.gran-switch button { border: 0; background: transparent; padding: 4px 10px; border-radius: 999px; font-size: 11px; font-weight: 600; cursor: pointer; color: var(--dl-text-secondary); }
.gran-switch button.active { background: var(--dl-black); color: var(--dl-lime); }
.trend-bars { display: flex; align-items: flex-end; justify-content: space-around; height: 142px; gap: 8px; }
.trend-col { display: flex; flex-direction: column; align-items: center; gap: 4px; flex: 1; min-width: 0; }
.trend-val { font-size: 10px; color: var(--dl-text-secondary); white-space: nowrap; }
.trend-pill { width: 100%; max-width: 44px; border-radius: 8px; background: var(--dl-bg-alt); }
.trend-pill.current { background: var(--dl-lime); }
.trend-label { font-size: 10px; color: var(--dl-muted); white-space: nowrap; }
.empty-inline { padding: 32px 0; text-align: center; color: var(--dl-muted); font-size: 12px; }
.export-bar { padding: 16px 24px; display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap; font-size: 12px; }
.export-actions { display: flex; gap: 10px; flex-wrap: wrap; }
.export-link { display: inline-flex; align-items: center; justify-content: center; text-decoration: none; color: var(--dl-text); cursor: pointer; }
.export-link:disabled { opacity: 0.6; cursor: not-allowed; }
</style>
