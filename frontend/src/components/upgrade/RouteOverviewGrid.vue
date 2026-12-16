<template>
  <div class="route-overview-wrap">
    <!-- 顶部 4 格聚合 KPI（方案 A 风格） -->
    <section class="overview-kpi-grid" aria-label="全部升级路线统计">
      <article class="kpi-card dark">
        <div class="kpi-head">
          <span>全部路线净投入</span>
          <span class="kpi-live-badge">LIVE</span>
        </div>
        <strong class="kpi-value mono">{{ formatMoney(totals.netInvestment) }}</strong>
        <small>总支出 {{ formatMoney(totals.totalSpend) }} · 回血 {{ formatMoney(totals.totalIncome) }}</small>
      </article>
      <article class="kpi-card">
        <div class="kpi-head"><span>升级路线总数</span></div>
        <strong class="kpi-value mono">{{ routes.length }} 条</strong>
        <small>进行中 {{ statusCounts.ACTIVE }} · 已完成 {{ statusCounts.COMPLETED }}</small>
      </article>
      <article class="kpi-card">
        <div class="kpi-head"><span>综合出售回血率</span></div>
        <strong class="kpi-value mono success">{{ overallRecoveryRate }}%</strong>
        <small>主商品累计回血 {{ formatMoney(totals.totalIncome) }}</small>
      </article>
      <article class="kpi-card">
        <div class="kpi-head"><span>已追踪真实物品</span></div>
        <strong class="kpi-value mono">{{ totals.assetCount }} 件</strong>
        <small>不含未购入的心愿规划目标</small>
      </article>
    </section>

    <!-- 搜索与状态筛选栏 -->
    <section class="overview-toolbar">
      <label class="overview-search">
        <img :src="searchIcon" alt="" />
        <input v-model.trim="keyword" placeholder="搜索路线名称或说明…" />
      </label>
      <div class="overview-seg" role="tablist" aria-label="路线状态筛选">
        <button
          v-for="tab in statusTabs"
          :key="tab.value"
          type="button"
          role="tab"
          :aria-selected="statusFilter === tab.value"
          :class="{ active: statusFilter === tab.value }"
          @click="statusFilter = tab.value"
        >
          {{ tab.label }} ({{ tab.count }})
        </button>
      </div>
    </section>

    <!-- 过滤后无结果 -->
    <div v-if="filteredRoutes.length === 0" class="dark-empty-panel">
      <div class="dark-empty-mark" aria-hidden="true">⌕</div>
      <strong>没有匹配的升级路线</strong>
      <p>试试调整关键词或切换状态筛选。</p>
      <button type="button" class="dark-ghost-btn" @click="resetFilters">清空筛选</button>
    </div>

    <!-- 方案 A 路线卡片网格 -->
    <section v-else class="routes-card-grid" aria-label="路线列表">
      <article
        v-for="route in filteredRoutes"
        :key="route.id"
        class="card route-item-card"
        tabindex="0"
        @click="$emit('open', route.id)"
        @keyup.enter="$emit('open', route.id)"
      >
        <div class="route-card-head">
          <span class="status-pill" :class="statusClass(route.status)">
            <i></i>{{ routeStatusLabel(route.status) }}
          </span>
          <span class="meta-pill mono">{{ routeActual(route).assetCount || 0 }} 件物品</span>
        </div>

        <h2 class="route-card-title">{{ route.name }}</h2>
        <p class="route-card-desc">{{ route.remark || '以真实物品为核心，记录每一次换代周期与出售回血。' }}</p>

        <!-- 微距点阵微型拓扑链路 -->
        <div class="mini-topo-strip" aria-hidden="true">
          <template v-if="routeCovers(route).length">
            <template v-for="(img, idx) in routeCovers(route)" :key="`${route.id}-${idx}`">
              <svg v-if="idx > 0" class="mini-topo-arrow" viewBox="0 0 22 14" fill="none">
                <path d="M1 7h17m-4-4 4 4-4 4" stroke="#171915" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
              <div class="mini-topo-node">
                <div class="mini-topo-thumb" :class="{ latest: idx === routeCovers(route).length - 1 }">
                  <img :src="img" alt="" />
                </div>
                <span class="mono">G{{ idx + 1 }}</span>
              </div>
            </template>
          </template>
          <div v-else class="mini-topo-empty">
            <span class="mono">TOPOLOGY</span>
            <small>进入查看演进链路</small>
          </div>
        </div>

        <!-- 二手回血率进度条 -->
        <div class="recovery-block">
          <div class="recovery-row">
            <span>二手回血率</span>
            <b class="mono">{{ recoveryRate(route) }}%（{{ formatMoney(routeActual(route).totalIncome) }}）</b>
          </div>
          <div class="recovery-track">
            <div class="recovery-fill" :style="{ width: `${recoveryRate(route)}%` }" />
          </div>
        </div>

        <!-- 3 栏财务指标 -->
        <div class="route-card-metrics">
          <div>
            <span>累计支出</span>
            <strong class="mono">{{ formatMoney(routeActual(route).totalSpend) }}</strong>
          </div>
          <div>
            <span>实际净投入</span>
            <strong class="mono">{{ formatMoney(routeActual(route).netInvestment) }}</strong>
          </div>
          <div>
            <span>日均成本</span>
            <strong class="mono">{{ formatMoney(routeActual(route).dailyCost) }}</strong>
          </div>
        </div>

        <footer class="route-card-footer">
          <span>{{ routePeriodText(route) }}</span>
          <b>进入路线图 →</b>
        </footer>
      </article>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import type { UpgradeRouteItem, UpgradeRouteStatus } from '@/types'
import searchIcon from '@/assets/icons/search.svg'
import {
  calcRecoveryRate,
  formatMoney,
  routeActual,
  routePeriodText,
  routeStatusLabel
} from '@/utils/upgradeRoute'

const props = defineProps<{ routes: UpgradeRouteItem[] }>()
defineEmits<{ open: [id: number] }>()

const keyword = ref('')
const statusFilter = ref<'ALL' | UpgradeRouteStatus>('ALL')

const statusCounts = computed(() => {
  const counts = { ACTIVE: 0, COMPLETED: 0, ARCHIVED: 0 }
  for (const r of props.routes) {
    const s = r.status || 'ACTIVE'
    if (s in counts) counts[s as UpgradeRouteStatus]++
  }
  return counts
})

const statusTabs = computed(() => [
  { value: 'ALL' as const, label: '全部', count: props.routes.length },
  { value: 'ACTIVE' as const, label: '进行中', count: statusCounts.value.ACTIVE },
  { value: 'COMPLETED' as const, label: '已完成', count: statusCounts.value.COMPLETED },
  { value: 'ARCHIVED' as const, label: '已归档', count: statusCounts.value.ARCHIVED }
])

const totals = computed(() => {
  return props.routes.reduce(
    (acc, r) => {
      const a = routeActual(r)
      acc.totalSpend += Number(a.totalSpend || 0)
      acc.totalIncome += Number(a.totalIncome || 0)
      acc.netInvestment += Number(a.netInvestment || 0)
      acc.assetCount += Number(a.assetCount || 0)
      return acc
    },
    { totalSpend: 0, totalIncome: 0, netInvestment: 0, assetCount: 0 }
  )
})

const overallRecoveryRate = computed(() => calcRecoveryRate(totals.value.totalSpend, totals.value.totalIncome))

const filteredRoutes = computed(() => {
  const q = keyword.value.toLowerCase()
  return props.routes.filter(r => {
    const statusOk = statusFilter.value === 'ALL' || (r.status || 'ACTIVE') === statusFilter.value
    const textOk = !q || `${r.name} ${r.remark || ''}`.toLowerCase().includes(q)
    return statusOk && textOk
  })
})

function routeCovers(route: UpgradeRouteItem): string[] {
  return (route.coverImageUrls || []).filter(Boolean).slice(0, 4)
}

function recoveryRate(route: UpgradeRouteItem): number {
  const a = routeActual(route)
  return calcRecoveryRate(a.totalSpend, a.totalIncome)
}

function statusClass(status?: UpgradeRouteStatus): string {
  if (status === 'COMPLETED') return 'completed'
  if (status === 'ARCHIVED') return 'archived'
  return 'active'
}

function resetFilters() {
  keyword.value = ''
  statusFilter.value = 'ALL'
}
</script>

<style scoped>
.route-overview-wrap { display: flex; flex-direction: column; gap: 18px; }
.mono { font-family: var(--dl-font-mono); }

.overview-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.kpi-card {
  padding: 18px 20px;
  border-radius: 22px;
  background: var(--dl-card);
  border: 1px solid #e3e6de;
  box-shadow: var(--dl-shadow);
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.kpi-card.dark {
  background: var(--dl-black);
  border-color: #262b22;
  color: #fff;
}
.kpi-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 600;
  color: var(--dl-muted);
}
.kpi-card.dark .kpi-head { color: #9ea598; }
.kpi-live-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 10px;
  font-weight: 800;
}
.kpi-value {
  font-size: 26px;
  line-height: 1.2;
  font-weight: 800;
  letter-spacing: -.02em;
  color: var(--dl-text);
}
.kpi-card.dark .kpi-value { color: var(--dl-lime); }
.kpi-value.success { color: #167a47; }
.kpi-card small { font-size: 11px; color: var(--dl-text-secondary); }
.kpi-card.dark small { color: #9ea598; }

.overview-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.overview-search {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 42px;
  width: 320px;
  max-width: 100%;
  padding: 0 16px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e3e6de;
}
.overview-search img { width: 16px; height: 16px; opacity: .7; flex: none; }
.overview-search input { width: 100%; border: 0; outline: 0; background: transparent; font-size: 12.5px; color: var(--dl-text); }
.overview-search input::placeholder { color: var(--dl-muted); }

.overview-seg {
  display: inline-flex;
  padding: 4px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  gap: 4px;
  flex-wrap: wrap;
}
.overview-seg button {
  height: 34px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.overview-seg button.active { background: var(--dl-black); color: #fff; }

.routes-card-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}
.route-item-card {
  padding: 20px;
  border: 1px solid #e3e6de;
  display: flex;
  flex-direction: column;
  gap: 13px;
  cursor: pointer;
  transition: transform .16s ease, box-shadow .16s ease, border-color .16s ease;
}
.route-item-card:hover,
.route-item-card:focus-visible {
  outline: 0;
  transform: translateY(-2px);
  border-color: var(--dl-black);
  box-shadow: 0 14px 30px rgba(15, 16, 14, .09);
}

.route-card-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}
.status-pill i { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.status-pill.active { background: var(--dl-lime); color: var(--dl-black); }
.status-pill.completed { background: #e6f8ef; color: #167a47; }
.status-pill.archived { background: var(--dl-bg-alt); color: var(--dl-text-secondary); }
.meta-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}

.route-card-title {
  margin: 0;
  font-size: 18px;
  line-height: 1.3;
  font-weight: 800;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.route-card-desc {
  margin: -6px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--dl-text-secondary);
  min-height: 36px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 微距点阵微型拓扑链路 */
.mini-topo-strip {
  min-height: 82px;
  padding: 12px 10px;
  border-radius: 16px;
  background-color: #f7f9f5;
  background-image: radial-gradient(#d5dbd0 1px, transparent 1px);
  background-size: 12px 12px;
  border: 1px solid #e6eae1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}
.mini-topo-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}
.mini-topo-thumb {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #dfe3da;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.mini-topo-thumb.latest {
  border: 2px solid var(--dl-black);
  box-shadow: 0 0 0 3px var(--dl-lime);
}
.mini-topo-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.mini-topo-node span {
  font-size: 10px;
  font-weight: 700;
  color: var(--dl-text-secondary);
}
.mini-topo-arrow {
  width: 18px;
  height: 12px;
  flex: none;
  margin-bottom: 14px;
}
.mini-topo-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  color: var(--dl-muted);
}
.mini-topo-empty span { font-size: 11px; font-weight: 700; letter-spacing: .06em; }
.mini-topo-empty small { font-size: 11px; }

.recovery-block { display: flex; flex-direction: column; gap: 6px; }
.recovery-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--dl-text-secondary);
}
.recovery-row b { color: var(--dl-text); font-weight: 700; }
.recovery-track {
  height: 6px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  overflow: hidden;
}
.recovery-fill {
  height: 100%;
  border-radius: 999px;
  background: var(--dl-lime);
  transition: width .3s ease;
}

.route-card-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid #eef0eb;
}
.route-card-metrics span { display: block; font-size: 10.5px; color: var(--dl-muted); }
.route-card-metrics strong {
  display: block;
  margin-top: 3px;
  font-size: 13.5px;
  font-weight: 800;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.route-card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  border-top: 1px solid #eef0eb;
  font-size: 11px;
  color: var(--dl-muted);
}
.route-card-footer b { color: var(--dl-text); font-weight: 700; }

.dark-empty-panel {
  padding: 46px 24px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  text-align: center;
}
.dark-empty-mark {
  width: 56px;
  height: 56px;
  border-radius: 16px;
  border: 1.5px dashed rgba(183, 255, 60, .6);
  background: rgba(183, 255, 60, .08);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 22px;
}
.dark-empty-panel strong { font-size: 16px; }
.dark-empty-panel p { margin: 0; font-size: 12px; color: #9ea598; }
.dark-ghost-btn {
  margin-top: 4px;
  height: 36px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1c2019;
  color: #e4e7e0;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.dark-ghost-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

@media (max-width: 1240px) {
  .overview-kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .routes-card-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 820px) {
  .overview-kpi-grid { grid-template-columns: 1fr; }
  .routes-card-grid { grid-template-columns: 1fr; }
  .overview-search { width: 100%; }
}
</style>
