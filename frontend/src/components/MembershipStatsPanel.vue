<template>
  <AsyncState :loading="loading && !summary" :error="error" :empty="!summary" @retry="load">
    <div v-if="summary" class="stats-panel" :class="{ 'is-refreshing': loading }">
      <!-- 顶部曜石黑时间筛选条 -->
      <section class="stats-filter-bar" aria-label="统计时间筛选">
        <div class="sf-left">
          <button
            v-for="opt in periodOptions"
            :key="opt.value"
            type="button"
            class="sf-chip"
            :class="{ active: period === opt.value }"
            @click="choosePeriod(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <div class="sf-right">
          <el-date-picker
            v-model="customRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            range-separator="至"
            unlink-panels
            clearable
            size="small"
            class="sf-date-picker"
            @change="onCustomRangeChange"
          />
          <button v-if="period !== 'all'" type="button" class="sf-reset" @click="choosePeriod('all')">重置</button>
        </div>
      </section>

      <section class="metric-grid">
        <article class="card metric-card dark-card">
          <span>总支出（{{ periodLabel }}）</span>
          <strong>{{ money(summary.totalSpendCny) }}</strong>
          <small class="muted-on-dark">
            {{
              period === 'all'
                ? (summary.undatedSpendCny > 0 ? `含未定日期 ${money(summary.undatedSpendCny)}` : '全部已标注日期')
                : activeRangeSubtitle
            }}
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
            <span class="subtle">{{ activeRangeSubtitle }}</span>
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
          <div v-else class="empty-inline">该时段暂无分类支出数据</div>
          <p v-if="summary.pendingFxRecordCount > 0" class="fx-hint">
            注：有 {{ summary.pendingFxRecordCount }} 条外币流水尚未填写汇率/折算金额，暂未计入 CNY 合计。
          </p>
        </article>

        <div class="stats-side">
          <!-- 新增：年度分析（位于按计费类型拆分正上方） -->
          <article v-if="annual" class="card annual-card">
            <div class="annual-head">
              <h2>{{ annual.year }} 年度分析</h2>
              <div v-if="annualYearTabs.length > 1" class="year-pills">
                <button
                  v-for="y in annualYearTabs"
                  :key="y"
                  type="button"
                  :class="{ active: annual.year === y }"
                  @click="selectAnnualYear(y)"
                >
                  {{ y }}
                </button>
              </div>
            </div>

            <div class="annual-hero">
              <strong class="mono">{{ money(annual.totalSpendCny) }}</strong>
              <span v-if="annual.yoyChangeRate != null" class="yoy-pill" :class="annual.yoyChangeRate <= 0 ? 'down' : 'up'">
                较 {{ annual.year - 1 }} 年 {{ annual.yoyChangeRate > 0 ? '+' : '' }}{{ Number(annual.yoyChangeRate).toFixed(1) }}%
              </span>
              <span v-else class="yoy-pill neutral">
                {{ annual.year - 1 }} 年无基数
              </span>
            </div>

            <div class="annual-metrics">
              <div class="am-cell">
                <span>付费笔数 / 软件</span>
                <b class="mono">{{ annual.recordCount }} 笔 / {{ annual.membershipCount }} 款</b>
                <small>本年新购 {{ annual.newMembershipCount }} 款</small>
              </div>
              <div class="am-cell">
                <span>续费 vs 新购</span>
                <b class="mono">{{ Math.round(annual.renewalSharePercent) }}% / {{ Math.max(0, 100 - Math.round(annual.renewalSharePercent)) }}%</b>
                <small>续费 {{ shortMoney(annual.renewalSpendCny) }}</small>
              </div>
              <div class="am-cell">
                <span>月均实际投入</span>
                <b class="mono">{{ money(annual.avgMonthlySpendCny) }}</b>
                <small>{{ annual.year === currentYear ? '按本年已过月数' : '按全年 12 个月' }}</small>
              </div>
            </div>

            <div v-if="annual.topMemberships.length" class="top-soft-block">
              <div class="top-soft-head">{{ annual.year }} 年投入 TOP {{ annual.topMemberships.length }} 软件</div>
              <div class="top-soft-list">
                <RouterLink
                  v-for="(item, idx) in annual.topMemberships"
                  :key="item.id"
                  :to="`/memberships/${item.id}`"
                  class="top-soft-row"
                >
                  <div class="top-soft-left">
                    <span class="rank-badge">{{ idx + 1 }}</span>
                    <DictIconBadge :icon="item.icon" :name="item.name" kind="membership" size="xs" />
                    <div class="top-soft-copy">
                      <strong>{{ item.name }}</strong>
                      <small>{{ BILLING_TYPE_LABEL[item.billingType] }} · {{ item.recordCount }} 笔</small>
                    </div>
                  </div>
                  <strong class="mono top-soft-amt">{{ money(item.spendCny) }}</strong>
                </RouterLink>
              </div>
            </div>
            <div v-else class="empty-inline" style="padding: 14px 0">该年度暂无带日期的付费流水</div>
          </article>

          <article class="card bento-card">
            <div class="card-head"><h2>按计费类型拆分</h2></div>
            <div class="type-list">
              <div v-for="row in summary.byBillingType" :key="row.billingType" class="type-row">
                <span>{{ BILLING_TYPE_LABEL[row.billingType] }} · {{ row.count }} 项</span>
                <strong class="mono">{{ money(row.totalSpendCny) }}</strong>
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
import DictIconBadge from './DictIconBadge.vue'
import { exportMemberships, fetchMembershipSummary } from '@/api/memberships'
import { BILLING_TYPE_LABEL, type MembershipSummary } from '@/types/membership'
import { formatLocalDate, todayLocalIso } from '@/utils/date'

type PeriodKey = 'all' | 'thisYear' | 'lastYear' | 'last12m' | 'thisMonth' | 'custom'

const now = new Date()
const currentYear = now.getFullYear()
const periodOptions: Array<{ value: Exclude<PeriodKey, 'custom'>; label: string }> = [
  { value: 'all', label: '全部时间' },
  { value: 'thisYear', label: `今年 (${currentYear})` },
  { value: 'lastYear', label: `去年 (${currentYear - 1})` },
  { value: 'last12m', label: '近 12 个月' },
  { value: 'thisMonth', label: '本月' },
]

const loading = ref(true)
const exporting = ref(false)
const error = ref('')
const summary = ref<MembershipSummary>()
const granularity = ref<'year' | 'month'>('year')
const period = ref<PeriodKey>('all')
const customRange = ref<[string, string] | null>(null)
const analysisYear = ref<number>(currentYear)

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

const annual = computed(() => summary.value?.annualAnalysis || null)
const annualYearTabs = computed(() => (annual.value?.availableYears || [currentYear]).slice(0, 4))

const periodLabel = computed(() => {
  if (period.value === 'all') return '全时段'
  if (period.value === 'thisYear') return `${currentYear} 年`
  if (period.value === 'lastYear') return `${currentYear - 1} 年`
  if (period.value === 'last12m') return '近 12 个月'
  if (period.value === 'thisMonth') return '本月'
  return customRange.value ? `${customRange.value[0]} ~ ${customRange.value[1]}` : '自定义'
})

function resolveDateRange(): { dateFrom?: string; dateTo?: string } {
  const today = new Date()
  const todayIso = todayLocalIso()
  if (period.value === 'thisYear') {
    return { dateFrom: `${currentYear}-01-01`, dateTo: todayIso }
  }
  if (period.value === 'lastYear') {
    return { dateFrom: `${currentYear - 1}-01-01`, dateTo: `${currentYear - 1}-12-31` }
  }
  if (period.value === 'last12m') {
    const start = new Date(today.getFullYear() - 1, today.getMonth(), today.getDate() + 1)
    return { dateFrom: formatLocalDate(start), dateTo: todayIso }
  }
  if (period.value === 'thisMonth') {
    return { dateFrom: formatLocalDate(new Date(today.getFullYear(), today.getMonth(), 1)), dateTo: todayIso }
  }
  if (period.value === 'custom' && customRange.value) {
    return { dateFrom: customRange.value[0], dateTo: customRange.value[1] }
  }
  return {}
}

const activeRangeSubtitle = computed(() => {
  const { dateFrom, dateTo } = resolveDateRange()
  if (dateFrom && dateTo) return `${dateFrom} ~ ${dateTo}`
  return `截至 ${summary.value?.asOfDate || todayLocalIso()}`
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const range = resolveDateRange()
    summary.value = await fetchMembershipSummary({
      ...range,
      granularity: granularity.value,
      analysisYear: analysisYear.value,
    })
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function choosePeriod(next: Exclude<PeriodKey, 'custom'>) {
  period.value = next
  customRange.value = null
  if (next === 'thisYear') {
    analysisYear.value = currentYear
    granularity.value = 'month'
  } else if (next === 'lastYear') {
    analysisYear.value = currentYear - 1
    granularity.value = 'month'
  } else if (next === 'thisMonth' || next === 'last12m') {
    granularity.value = 'month'
  } else {
    granularity.value = 'year'
  }
  load()
}

function onCustomRangeChange(val: [string, string] | null) {
  if (val && val.length === 2) {
    period.value = 'custom'
    granularity.value = 'month'
    const endYear = Number(val[1].slice(0, 4))
    if (Number.isFinite(endYear) && endYear >= 2000) analysisYear.value = endYear
  } else {
    period.value = 'all'
  }
  load()
}

function selectAnnualYear(year: number) {
  if (analysisYear.value === year) return
  analysisYear.value = year
  load()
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
    const blob = new Blob([text], {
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
.mono { font-family: var(--dl-font-mono); font-variant-numeric: tabular-nums; }
.stats-panel { display: flex; flex-direction: column; gap: 18px; transition: opacity .15s; }
.stats-panel.is-refreshing { opacity: .65; }

/* 顶部曜石黑时间筛选条 */
.stats-filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 14px;
  border-radius: 18px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  box-shadow: 0 10px 26px rgba(15, 16, 14, .08);
}
.sf-left { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.sf-chip {
  height: 34px;
  padding: 0 13px;
  border-radius: 999px;
  border: 1px solid #2e3429;
  background: #1a1e17;
  color: #c6cdc2;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: all .15s;
}
.sf-chip:hover { color: #fff; border-color: #46503e; }
.sf-chip.active { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.sf-right { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.sf-date-picker { width: 240px !important; }
.sf-right :deep(.el-date-editor.el-input__wrapper) {
  background: #1a1e17;
  border-radius: 999px;
  box-shadow: 0 0 0 1px #2e3429 inset;
  height: 34px;
}
.sf-right :deep(.el-range-input) { background: transparent; color: #fff; font-size: 12px; }
.sf-right :deep(.el-range-separator),
.sf-right :deep(.el-range__icon) { color: #9ea598; }
.sf-reset {
  height: 34px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #343b2e;
  background: transparent;
  color: #c6cdc2;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.sf-reset:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.dark-card span { color: rgba(255,255,255,.68); }
.dark-card strong { color: #fff; }
.dark-card small.muted-on-dark { color: var(--dl-lime); }
.metric-card small.warn-text { color: #b77409; }
.metric-card small.muted-text { color: var(--dl-muted); }
.stats-bento { display: grid; grid-template-columns: minmax(0, 1.35fr) minmax(320px, 1fr); gap: 20px; align-items: start; }
.stats-side { display: flex; flex-direction: column; gap: 18px; }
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

/* 年度分析卡片 */
.annual-card {
  padding: 20px 22px;
  background: linear-gradient(150deg, #ffffff 0%, #f8fded 100%);
  border: 1px solid #d5e99d;
}
.annual-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 12px; flex-wrap: wrap; }
.annual-head h2 { margin: 0; font-size: 16px; font-weight: 800; }
.year-pills { display: inline-flex; background: #edf0e8; border-radius: 999px; padding: 3px; gap: 2px; }
.year-pills button {
  border: 0;
  background: transparent;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  color: var(--dl-text-secondary);
  cursor: pointer;
}
.year-pills button.active { background: var(--dl-black); color: var(--dl-lime); }
.annual-hero {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding-bottom: 12px;
  border-bottom: 1px dashed #dce5cb;
}
.annual-hero strong { font-size: 26px; font-weight: 900; color: var(--dl-black); letter-spacing: -.02em; }
.yoy-pill { padding: 3px 10px; border-radius: 999px; font-size: 11.5px; font-weight: 700; }
.yoy-pill.down { background: #dcfaec; color: #166534; }
.yoy-pill.up { background: #feeaea; color: #b91c1c; }
.yoy-pill.neutral { background: var(--dl-bg-alt); color: var(--dl-muted); }

.annual-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  margin: 12px 0 14px;
}
.am-cell {
  background: rgba(255, 255, 255, .86);
  border: 1px solid #e5ecd8;
  border-radius: 12px;
  padding: 9px 10px;
}
.am-cell span { display: block; font-size: 11px; color: var(--dl-muted); }
.am-cell b { display: block; margin-top: 3px; font-size: 13px; font-weight: 800; color: var(--dl-text); }
.am-cell small { display: block; margin-top: 2px; font-size: 10.5px; color: var(--dl-muted); }

.top-soft-head { font-size: 11.5px; font-weight: 700; color: var(--dl-text-secondary); margin-bottom: 8px; }
.top-soft-list { display: flex; flex-direction: column; gap: 8px; }
.top-soft-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 7px 10px;
  border-radius: 12px;
  background: rgba(255, 255, 255, .85);
  border: 1px solid #e8eedc;
  text-decoration: none;
  color: inherit;
  transition: border-color .15s, background .15s;
}
.top-soft-row:hover { border-color: var(--dl-black); background: #fff; }
.top-soft-left { display: flex; align-items: center; gap: 8px; min-width: 0; }
.rank-badge {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10.5px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.top-soft-copy { min-width: 0; }
.top-soft-copy strong { display: block; font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top-soft-copy small { display: block; font-size: 10.5px; color: var(--dl-muted); }
.top-soft-amt { font-size: 13px; white-space: nowrap; }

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
@media (max-width: 1100px) {
  .stats-bento { grid-template-columns: 1fr; }
}
@media (max-width: 640px) {
  .annual-metrics { grid-template-columns: 1fr; }
}
</style>
