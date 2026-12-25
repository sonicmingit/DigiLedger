<template>
  <div class="page dashboard-page">
    <PageHeader title="总览" subtitle="这里是你的资产与消费全景概览。">
      <PrimaryButton label="新增物品" :icon="plusIcon" @click="workspace.openNewAsset" />
    </PageHeader>

    <AsyncState :loading="loading" :error="error" :empty="!summary" @retry="load">
      <template v-if="summary">
        <!-- 第 1 层 A：物品中心 KPI -->
        <section class="overview-group">
          <div class="overview-group-head">
            <h2>物品中心</h2>
            <RouterLink to="/assets" class="head-link">查看全部 →</RouterLink>
          </div>
          <div class="metric-grid">
            <article class="card metric-card clickable" @click="go('/assets')">
              <span>累计投入</span>
              <strong>{{ money(summary.totalAssetValue) }}</strong>
              <small>本月 {{ signed(summary.monthValueChangeRate) }}%</small>
            </article>
            <article class="card metric-card clickable" @click="go('/assets')">
              <span>物品数量</span>
              <strong>{{ summary.assetCount }} 件</strong>
              <small>使用中 {{ summary.activeCount }} 件</small>
            </article>
            <article class="card metric-card clickable" @click="go('/assets')">
              <span>日均成本</span>
              <strong>{{ money(summary.avgDailyCost) }}</strong>
              <small>较上月 {{ signed(summary.monthCostChangeRate) }}%</small>
            </article>
            <article class="card metric-card clickable" @click="go('/assets?status=已闲置')">
              <span>闲置物品</span>
              <strong>{{ summary.idleCount }} 件</strong>
              <small>待出售 {{ summary.pendingSaleCount }} 件</small>
            </article>
          </div>
        </section>

        <!-- 第 1 层 B：数字会员 KPI（与物品中心严格对称） -->
        <MembershipDashboardWidget />

        <!-- 第 2 层：资产价值与核心装备（替代累计投入快照） + 状态分布 -->
        <section class="dashboard-insight">
          <article class="card insight-card">
            <div class="card-heading">
              <div>
                <h2>资产价值与核心装备</h2>
                <span>在用资金、已售回血与核心设备一览</span>
              </div>
              <div class="seg-dark" role="tablist" aria-label="核心装备视角">
                <button type="button" :class="{ active: insightTab === 'active' }" @click="insightTab = 'active'">在用高价值</button>
                <button type="button" :class="{ active: insightTab === 'idle' }" @click="insightTab = 'idle'">闲置待盘活</button>
                <button type="button" :class="{ active: insightTab === 'daily' }" @click="insightTab = 'daily'">高日均成本</button>
              </div>
            </div>

            <div class="value-strip">
              <div class="vs-cell accent">
                <span>在用资产投入</span>
                <strong class="mono">{{ money(insightSummary.activeInvest) }}</strong>
                <small>占总投入 {{ activeSharePercent }}% · {{ summary.activeCount }} 件</small>
              </div>
              <div class="vs-cell">
                <span>已出售回血</span>
                <strong class="mono">{{ money(insightSummary.soldRecovery) }}</strong>
                <small>{{ insightSummary.soldCount }} 件已流转<template v-if="recoveryRateText"> · 回血率 {{ recoveryRateText }}</template></small>
              </div>
              <div class="vs-cell">
                <span>闲置 / 待出售价值</span>
                <strong class="mono">{{ money(insightSummary.idleInvest) }}</strong>
                <small>{{ insightSummary.idleAndPendingCount }} 件可盘活</small>
              </div>
            </div>

            <div v-if="activeTopAssets.length" class="top-asset-list">
              <RouterLink
                v-for="(asset, idx) in activeTopAssets"
                :key="asset.id"
                :to="`/assets/${asset.id}`"
                class="top-asset-row"
              >
                <span class="rank-num" :class="{ top1: idx === 0 }">{{ idx + 1 }}</span>
                <div class="mini-visual sm">
                  <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" alt="" />
                  <strong v-else>{{ initials(asset.name) }}</strong>
                </div>
                <div class="top-asset-copy">
                  <strong>{{ asset.name }}</strong>
                  <span>{{ asset.status }} · 已用 {{ safeNumber(asset.useDays) }} 天<template v-if="asset.categoryPath"> · {{ asset.categoryPath }}</template></span>
                </div>
                <div class="top-asset-val mono">
                  <b>{{ insightTab === 'daily' ? `${money(asset.avgCostPerDay)}/天` : money(asset.totalInvest) }}</b>
                  <small>{{ insightTab === 'daily' ? `总投入 ${money(asset.totalInvest)}` : `日均 ${money(asset.avgCostPerDay)}` }}</small>
                </div>
              </RouterLink>
            </div>
            <div v-else class="chart-empty small-empty">
              {{ insightTab === 'idle' ? '当前没有闲置或待出售物品' : '暂无符合条件的物品' }}
            </div>
          </article>

          <article class="card status-card">
            <div class="card-heading">
              <h2>状态分布</h2>
              <span>共 {{ summary.assetCount }} 件</span>
            </div>
            <div class="status-list">
              <div
                v-for="item in statusDistribution"
                :key="item.status"
                class="status-row clickable-row"
                @click="go(`/assets?status=${encodeURIComponent(item.status)}`)"
              >
                <div>
                  <span>{{ item.status }}</span>
                  <strong class="mono">
                    {{ item.count }}
                    <small>{{ statusPercent(item.count) }}%</small>
                  </strong>
                </div>
                <div class="progress-track">
                  <div
                    class="progress-fill"
                    :class="{ neutral: item.status === '已闲置' || item.status === '已丢弃', warning: item.status.includes('出售') }"
                    :style="{ width: `${item.count ? Math.max(5, item.count / statusMax * 100) : 0}%` }"
                  />
                </div>
              </div>
            </div>
          </article>
        </section>

        <!-- 第 3~5 层：支出分析（支持年/月/周） -> 最近更新（插槽位于购买流水上方） -> 购买流水 -->
        <SpendingAnalysis>
          <template #before-records>
            <section class="card recent-card">
              <div class="card-heading">
                <h2>最近更新</h2>
                <RouterLink to="/assets" class="head-link">查看全部 →</RouterLink>
              </div>
              <div v-if="summary.recentAssets.length" class="recent-grid">
                <RouterLink
                  v-for="asset in summary.recentAssets.slice(0, 10)"
                  :key="asset.id"
                  :to="`/assets/${asset.id}`"
                  class="recent-item"
                >
                  <div class="mini-visual">
                    <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" alt="" />
                    <strong v-else>{{ initials(asset.name) }}</strong>
                  </div>
                  <div>
                    <strong>{{ asset.name }}</strong>
                    <span>购买 {{ purchaseDate(asset) }} · 已用 {{ safeNumber(asset.useDays) }} 天 · 日均 {{ money(asset.avgCostPerDay) }} · {{ asset.status }}</span>
                  </div>
                  <b class="mono">{{ money(asset.totalInvest) }}</b>
                </RouterLink>
              </div>
              <div v-else class="chart-empty small-empty">暂无最近更新的物品</div>
            </section>
          </template>
        </SpendingAnalysis>
      </template>
    </AsyncState>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchDashboardSummary } from '@/api/dashboard'
import type { AssetSummary, DashboardSummary } from '@/types'
import { useWorkspaceStore } from '@/stores/workspace'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import AsyncState from '@/components/AsyncState.vue'
import SpendingAnalysis from '@/components/SpendingAnalysis.vue'
import MembershipDashboardWidget from '@/components/MembershipDashboardWidget.vue'
import plusIcon from '@/assets/icons/plus.svg'

const router = useRouter()
const workspace = useWorkspaceStore()
const summary = ref<DashboardSummary>()
const loading = ref(true)
const error = ref('')
const insightTab = ref<'active' | 'idle' | 'daily'>('active')

const safeNumber = (value: unknown) => {
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : 0
}
const money = (value: unknown = 0) =>
  `¥ ${safeNumber(value).toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })}`
const signed = (value: unknown = 0) => {
  const parsed = safeNumber(value)
  return `${parsed > 0 ? '+' : ''}${parsed.toLocaleString('zh-CN', { maximumFractionDigits: 1 })}`
}
const initials = (name: string) => name.slice(0, 2)
const purchaseDate = (asset: AssetSummary) => asset.primaryPurchaseDate || asset.purchaseDate || '未记录'
const go = (path: string) => router.push(path)

const statusOrder = ['使用中', '已出售', '已闲置', '待出售', '已丢弃']
const statusDistribution = computed(() => {
  const counts = new Map(summary.value?.statusDistribution.map(item => [item.status, safeNumber(item.count)]) || [])
  return statusOrder.map(status => ({ status, count: counts.get(status) || 0 }))
})
const statusMax = computed(() => Math.max(1, ...statusDistribution.value.map(v => v.count)))
const statusPercent = (count: number) => {
  const total = safeNumber(summary.value?.assetCount)
  if (!total) return '0.0'
  return ((count / total) * 100).toFixed(1)
}

const insightSummary = computed(() => {
  const ins = summary.value?.assetInsight
  return {
    activeInvest: safeNumber(ins?.activeInvestTotal),
    soldInvest: safeNumber(ins?.soldInvestTotal),
    soldRecovery: safeNumber(ins?.soldRecoveryTotal),
    soldCount: safeNumber(ins?.soldCount),
    idleInvest: safeNumber(ins?.idleInvestTotal),
    idleAndPendingCount: safeNumber(ins?.idleAndPendingCount),
  }
})

const activeSharePercent = computed(() => {
  const total = safeNumber(summary.value?.totalAssetValue)
  if (!total) return '0.0'
  return ((insightSummary.value.activeInvest / total) * 100).toFixed(1)
})

const recoveryRateText = computed(() => {
  const invest = insightSummary.value.soldInvest
  if (!invest) return ''
  return `${((insightSummary.value.soldRecovery / invest) * 100).toFixed(0)}%`
})

const activeTopAssets = computed<AssetSummary[]>(() => {
  const ins = summary.value?.assetInsight
  if (!ins) return []
  if (insightTab.value === 'idle') return ins.topIdleAssets || []
  if (insightTab.value === 'daily') return ins.topDailyCostAssets || []
  return ins.topActiveAssets || []
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    summary.value = await fetchDashboardSummary()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); font-variant-numeric: tabular-nums; }
.overview-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.overview-group-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--dl-text);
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
.head-link:hover { background: #dfe2db; }
.metric-card.clickable {
  cursor: pointer;
  transition: transform .15s ease, box-shadow .15s ease;
}
.metric-card.clickable:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 28px rgba(0, 0, 0, .07);
}

/* 第 2 层：资产洞察 + 状态分布 */
.dashboard-insight {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(280px, 1fr);
  gap: 20px;
  margin-top: 26px;
  align-items: stretch;
}
.insight-card,
.status-card {
  padding: 20px 22px;
}
.card-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.card-heading h2 {
  margin: 0;
  font-size: 17px;
}
.card-heading span {
  display: block;
  margin-top: 2px;
  color: var(--dl-muted);
  font-size: 12px;
}
.seg-dark {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 3px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
}
.seg-dark button {
  border: 0;
  background: transparent;
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
  color: var(--dl-text-secondary);
  cursor: pointer;
  transition: all .15s;
}
.seg-dark button.active {
  background: var(--dl-black);
  color: var(--dl-lime);
}

.value-strip {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 16px;
  margin-bottom: 14px;
}
.vs-cell {
  padding: 11px 14px;
  border-radius: 14px;
  background: #f7f9f5;
  border: 1px solid #e9ede4;
}
.vs-cell.accent {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: #fff;
}
.vs-cell span { display: block; font-size: 11px; color: var(--dl-muted); }
.vs-cell.accent span { color: rgba(255, 255, 255, .68); }
.vs-cell strong { display: block; margin-top: 4px; font-size: 17px; font-weight: 800; color: var(--dl-text); }
.vs-cell.accent strong { color: var(--dl-lime); }
.vs-cell small { display: block; margin-top: 3px; font-size: 11px; color: var(--dl-muted); }
.vs-cell.accent small { color: rgba(255, 255, 255, .68); }

.top-asset-list { display: flex; flex-direction: column; gap: 8px; }
.top-asset-row {
  display: grid;
  grid-template-columns: 22px 36px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 12px;
  background: #fafbf8;
  border: 1px solid #eef0eb;
  color: inherit;
  text-decoration: none;
  transition: border-color .15s, background .15s;
}
.top-asset-row:hover { border-color: var(--dl-black); background: #fff; }
.rank-num {
  width: 22px;
  height: 22px;
  border-radius: 7px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.rank-num.top1 { background: var(--dl-black); color: var(--dl-lime); }
.top-asset-copy { min-width: 0; }
.top-asset-copy strong {
  display: block;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.top-asset-copy span {
  display: block;
  font-size: 11px;
  color: var(--dl-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.top-asset-val { text-align: right; }
.top-asset-val b { display: block; font-size: 13px; color: var(--dl-text); }
.top-asset-val small { display: block; font-size: 10.5px; color: var(--dl-muted); }

.status-list { margin-top: 18px; display: flex; flex-direction: column; gap: 16px; }
.status-row.clickable-row { cursor: pointer; }
.status-row > div:first-child {
  display: flex;
  justify-content: space-between;
  margin-bottom: 7px;
  color: var(--dl-text-secondary);
  font-size: 12.5px;
}
.status-row strong { color: var(--dl-text); }
.status-row strong small { color: var(--dl-muted); font-weight: 500; margin-left: 5px; font-size: 11px; }
.status-card .progress-track { background: #e7eae4; }
.status-row .neutral { background: #cbd0c7; }
.status-row .warning { background: var(--dl-warning); }

/* 第 4 层：最近更新（位于购买流水上方） */
.recent-card {
  margin-top: 16px;
  padding: 20px 22px;
  border: 1px solid #eef1e9;
  box-shadow: 0 10px 25px #26351f08;
}
.recent-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 28px;
  margin-top: 16px;
}
.recent-item {
  display: grid;
  grid-template-columns: 48px minmax(0, 1fr) auto;
  gap: 12px;
  align-items: center;
  padding: 8px 10px;
  border-radius: 14px;
  background: #fafbf8;
  border: 1px solid #eef0eb;
  color: inherit;
  text-decoration: none;
  transition: border-color .15s, background .15s;
}
.recent-item:hover { border-color: var(--dl-black); background: #fff; }
.mini-visual {
  width: 48px;
  height: 48px;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 14px;
  background: var(--dl-accent-soft);
}
.mini-visual.sm { width: 36px; height: 36px; border-radius: 10px; font-size: 11.5px; }
.mini-visual img { width: 100%; height: 100%; object-fit: cover; }
.recent-item > div:nth-child(2) { min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.recent-item strong { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.recent-item span { overflow: hidden; color: var(--dl-muted); font-size: 11px; line-height: 16px; text-overflow: ellipsis; white-space: nowrap; }
.recent-item b { font-size: 13px; white-space: nowrap; }
.chart-empty { height: 160px; display: grid; place-items: center; color: var(--dl-muted); font-size: 12px; }
.chart-empty.small-empty { height: 120px; }

@media (max-width: 1100px) {
  .dashboard-insight { grid-template-columns: 1fr; }
}
@media (max-width: 760px) {
  .value-strip { grid-template-columns: 1fr; }
  .recent-grid { grid-template-columns: 1fr; }
}
</style>
