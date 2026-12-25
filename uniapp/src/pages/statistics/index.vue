<template>
  <view class="page-flush stats-page">
    <view class="hero">
      <view class="top-bar">
        <text class="hero-title">账本总览</text>
        <view class="top-actions">
          <view class="quick-add-pill touch" role="button" @click="openQuickAdd">
            <text>+ 新增</text>
          </view>
          <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
            <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
          </view>
        </view>
      </view>

      <view v-if="loading && !data" class="loading">计算数据中…</view>
      <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>

      <template v-else-if="data">
        <!-- 第 1 层 A：物品中心 KPI -->
        <view class="group-head">
          <text class="group-title">物品中心</text>
          <view class="group-link touch" role="button" @click="openAssets">
            <text>查看全部 ›</text>
          </view>
        </view>
        <view class="kpi-grid">
          <view class="kpi-card touch" @click="openAssets">
            <text class="kpi-lbl">累计投入</text>
            <text class="kpi-val">{{ money(data.totalAssetValue) }}</text>
            <text class="kpi-sub ok">本月 {{ signed(data.monthValueChangeRate) }}</text>
          </view>
          <view class="kpi-card touch" @click="openAssets">
            <text class="kpi-lbl">物品数量</text>
            <text class="kpi-val">{{ data.assetCount }} 件</text>
            <text class="kpi-sub ok">使用中 {{ data.activeCount }} 件</text>
          </view>
          <view class="kpi-card touch" @click="openAssets">
            <text class="kpi-lbl">日均成本</text>
            <text class="kpi-val">{{ money(data.avgDailyCost) }}</text>
            <text class="kpi-sub">较上月 {{ signed(data.monthCostChangeRate) }}</text>
          </view>
          <view class="kpi-card touch" @click="openAssets">
            <text class="kpi-lbl">闲置物品</text>
            <text class="kpi-val">{{ data.idleCount }} 件</text>
            <text class="kpi-sub warn">待出售 {{ data.pendingSaleCount }} 件</text>
          </view>
        </view>

        <!-- 第 1 层 B：数字会员 KPI（与物品中心对称，无冗余小字） -->
        <view class="group-head second-group">
          <text class="group-title">数字会员</text>
          <view class="group-link touch" role="button" @click="openMemberships(false)">
            <text>查看全部 ›</text>
          </view>
        </view>
        <view class="kpi-grid">
          <view class="kpi-card touch" @click="openMemberships(false)">
            <text class="kpi-lbl">会员总支出</text>
            <text class="kpi-val">{{ money(memberSummary?.totalSpendCny) }}</text>
            <text class="kpi-sub">
              {{ memberSummary?.undatedSpendCny ? `含未定日 ${money(memberSummary.undatedSpendCny)}` : `${memberSummary?.totalMembershipCount ?? 0} 项订阅` }}
            </text>
          </view>
          <view class="kpi-card touch" @click="openMemberships(false)">
            <text class="kpi-lbl">会员数量</text>
            <text class="kpi-val">{{ memberSummary?.totalMembershipCount ?? 0 }} 项</text>
            <text class="kpi-sub ok">使用中 {{ memberSummary?.activeCount ?? 0 }} 项</text>
          </view>
          <view class="kpi-card touch" @click="openMemberStats">
            <text class="kpi-lbl">预估月均订阅</text>
            <text class="kpi-val">{{ money(memberSummary?.estimatedMonthlyRecurringCny) }}</text>
            <text class="kpi-sub ok">年化 {{ money(memberSummary?.estimatedYearlyRecurringCny) }}</text>
          </view>
          <view class="kpi-card touch" @click="openMemberships(true)">
            <text class="kpi-lbl">待关注提醒</text>
            <text class="kpi-val">{{ memberNotice }} 项</text>
            <text class="kpi-sub" :class="memberNotice > 0 ? 'warn' : 'ok'">
              {{ topNoticeSub }}
            </text>
          </view>
        </view>
      </template>
    </view>

    <view v-if="data" class="sheet-surface stats-sheet">
      <!-- 第 2 层：资产价值与核心装备（替代累计投入快照） + 状态分布 -->
      <view class="fold-bento">
        <view class="panel-card">
          <view class="panel-head">
            <view>
              <text class="panel-title">资产价值与核心装备</text>
              <text class="panel-sub">在用资金、已售回血与核心设备</text>
            </view>
            <view class="seg-dark">
              <view class="seg-btn touch" :class="{ active: insightTab === 'active' }" @click="insightTab = 'active'"><text>高价值</text></view>
              <view class="seg-btn touch" :class="{ active: insightTab === 'idle' }" @click="insightTab = 'idle'"><text>待盘活</text></view>
              <view class="seg-btn touch" :class="{ active: insightTab === 'daily' }" @click="insightTab = 'daily'"><text>高日均</text></view>
            </view>
          </view>

          <view class="value-strip">
            <view class="vs-cell dark">
              <text class="vs-lbl">在用投入</text>
              <text class="vs-val lime">{{ shortMoney(insightSummary.activeInvest) }}</text>
              <text class="vs-sub">{{ activeSharePercent }}% · {{ data.activeCount }} 件</text>
            </view>
            <view class="vs-cell">
              <text class="vs-lbl">已售回血</text>
              <text class="vs-val">{{ shortMoney(insightSummary.soldRecovery) }}</text>
              <text class="vs-sub">{{ insightSummary.soldCount }} 件{{ recoveryRateText ? ` · ${recoveryRateText}` : "" }}</text>
            </view>
            <view class="vs-cell">
              <text class="vs-lbl">闲置待出</text>
              <text class="vs-val">{{ shortMoney(insightSummary.idleInvest) }}</text>
              <text class="vs-sub">{{ insightSummary.idleAndPendingCount }} 件可盘活</text>
            </view>
          </view>

          <view v-if="activeTopAssets.length" class="top-list">
            <view
              v-for="(asset, idx) in activeTopAssets.slice(0, 5)"
              :key="asset.id"
              class="top-row touch"
              @click="openAssetDetail(asset.id)"
            >
              <view class="rank-pill" :class="{ top1: idx === 0 }"><text>{{ idx + 1 }}</text></view>
              <view class="top-mid">
                <text class="top-name">{{ asset.name }}</text>
                <text class="top-meta">{{ asset.status }} · 已用 {{ asset.useDays || 0 }} 天</text>
              </view>
              <view class="top-right">
                <text class="top-amt">{{ insightTab === "daily" ? `${money(asset.avgCostPerDay)}/天` : money(asset.totalInvest) }}</text>
                <text class="top-sub">{{ insightTab === "daily" ? `总 ${shortMoney(asset.totalInvest)}` : `日均 ${money(asset.avgCostPerDay)}` }}</text>
              </view>
            </view>
          </view>
          <view v-else class="empty-mini">
            {{ insightTab === "idle" ? "当前没有闲置或待出售物品" : "暂无核心装备数据" }}
          </view>
        </view>

        <view class="panel-card">
          <view class="panel-head">
            <text class="panel-title">状态分布</text>
            <text class="panel-sub">共 {{ data.assetCount }} 件</text>
          </view>
          <view class="status-list">
            <view v-for="row in statuses" :key="row.status" class="status-item">
              <view class="status-top">
                <text class="status-name">{{ row.status }}</text>
                <text class="status-cnt">{{ row.count }} 件（{{ statusPercent(row.count) }}%）</text>
              </view>
              <view class="status-track">
                <view
                  class="status-fill"
                  :class="statusTone(row.status)"
                  :style="{ width: `${row.count ? Math.max(5, (row.count / statusMax) * 100) : 0}%` }"
                />
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 第 3 层：支出统计（支持按年 / 按月 / 按周切换） + 分类投入 -->
      <view class="fold-bento">
        <view class="panel-card">
          <view class="panel-head">
            <view>
              <text class="panel-title">支出统计</text>
              <text class="panel-sub">{{ spendingTitleSub }}</text>
            </view>
            <view class="seg-dark">
              <view class="seg-btn touch" :class="{ active: granularity === 'year' }" @click="switchGranularity('year')"><text>按年</text></view>
              <view class="seg-btn touch" :class="{ active: granularity === 'month' }" @click="switchGranularity('month')"><text>按月</text></view>
              <view class="seg-btn touch" :class="{ active: granularity === 'week' }" @click="switchGranularity('week')"><text>按周</text></view>
            </view>
          </view>

          <view v-if="activeSpendPoint" class="spend-focus">
            <text class="focus-lbl">{{ activeSpendPoint.month }}</text>
            <text class="focus-val">{{ money(activeSpendPoint.amount) }}</text>
          </view>

          <view v-if="spendBars.length" class="bar-chart">
            <view
              v-for="(row, idx) in spendBars"
              :key="row.month"
              class="bar-col"
              role="button"
              tabindex="0"
              @click="selectedBar = idx"
            >
              <view
                class="bar-pill"
                :class="{ current: idx === activeBarIndex }"
                :style="{ height: spendBarHeight(row.amount) }"
              />
              <text class="bar-label">{{ formatBucket(row.month) }}</text>
            </view>
          </view>
          <view v-else class="empty-mini">当前粒度暂无支出记录</view>
        </view>

        <view class="panel-card">
          <view class="panel-head">
            <text class="panel-title">分类投入</text>
            <text class="panel-sub">TOP {{ Math.min(6, categories.length) }}</text>
          </view>
          <view v-if="categories.length" class="cat-list">
            <view v-for="(row, index) in categories.slice(0, 6)" :key="row.categoryName" class="cat-row">
              <text class="cat-name">{{ row.categoryName }}</text>
              <view class="cat-track">
                <view class="cat-fill" :class="catTone(index)" :style="{ width: catWidth(row.value) }" />
              </view>
              <text class="cat-amount">{{ shortMoney(row.value) }}</text>
            </view>
          </view>
          <view v-else class="empty-mini">暂无分类数据</view>
        </view>
      </view>

      <!-- 第 4 层：最近更新（位于购买流水上方） -->
      <view class="panel-card">
        <view class="panel-head">
          <text class="panel-title">最近更新</text>
          <view class="group-link touch" role="button" @click="openAssets">
            <text>全部物品 ›</text>
          </view>
        </view>
        <view v-if="data.recentAssets?.length" class="recent-grid">
          <view
            v-for="asset in data.recentAssets.slice(0, 6)"
            :key="asset.id"
            class="recent-row touch"
            @click="openAssetDetail(asset.id)"
          >
            <view class="recent-mid">
              <text class="recent-name">{{ asset.name }}</text>
              <text class="recent-meta">
                {{ asset.primaryPurchaseDate || asset.purchaseDate || "未记录日期" }} · 已用 {{ asset.useDays || 0 }} 天 · {{ asset.status }}
              </text>
            </view>
            <text class="recent-amt">{{ money(asset.totalInvest ?? asset.totalCost) }}</text>
          </view>
        </view>
        <view v-else class="empty-mini">暂无最近更新的物品</view>
      </view>

      <!-- 第 5 层：购买流水（位于最近更新下方） -->
      <view class="panel-card">
        <view class="panel-head">
          <text class="panel-title">购买流水</text>
          <text class="panel-sub">共 {{ spending?.records?.total ?? 0 }} 笔</text>
        </view>
        <view v-if="spendingRecords.length" class="purchase-list">
          <view
            v-for="rec in spendingRecords"
            :key="rec.id"
            class="purchase-row touch"
            @click="openAssetDetail(rec.assetId)"
          >
            <view class="recent-mid">
              <text class="recent-name">{{ rec.assetName }}{{ rec.name ? ` · ${rec.name}` : "" }}</text>
              <text class="recent-meta">
                {{ rec.purchaseDate }} · {{ purchaseTypeLabel(rec.type) }}{{ rec.platformName ? ` · ${rec.platformName}` : "" }}
              </text>
            </view>
            <text class="recent-amt">{{ money(rec.amount) }}</text>
          </view>
        </view>
        <view v-else class="empty-mini">暂无购买流水</view>
      </view>
    </view>

    <BottomNav active="statistics" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import BottomNav from "@/components/BottomNav.vue";
import {
  api,
  type Asset,
  type Dashboard,
  type DashboardSpending,
  type SpendingGranularity,
} from "@/services/api";
import {
  membershipApi,
  type MembershipExpiringResponse,
  type MembershipSummary,
} from "@/services/memberships";

const data = ref<Dashboard>();
const spending = ref<DashboardSpending>();
const memberSummary = ref<MembershipSummary>();
const memberExpiring = ref<MembershipExpiringResponse>();
const granularity = ref<SpendingGranularity>("month");
const insightTab = ref<"active" | "idle" | "daily">("active");
const selectedBar = ref(-1);
const loading = ref(false);
const error = ref("");

const statusOrder = ["使用中", "已出售", "已闲置", "待出售", "已丢弃"];
const categories = computed(() => data.value?.categoryDistribution || []);
const memberNotice = computed(() => memberExpiring.value?.noticeCount ?? memberSummary.value?.noticeCount ?? 0);

const topNoticeSub = computed(() => {
  const first = memberExpiring.value?.items?.[0];
  if (!first) return memberNotice.value > 0 ? "点击筛选待办" : "暂无临期";
  const day = first.daysRemaining < 0 ? `逾期${Math.abs(first.daysRemaining)}天` : `剩${first.daysRemaining}天`;
  return `${first.name} · ${day}`;
});

const insightSummary = computed(() => {
  const ins = data.value?.assetInsight;
  return {
    activeInvest: Number(ins?.activeInvestTotal || 0),
    soldInvest: Number(ins?.soldInvestTotal || 0),
    soldRecovery: Number(ins?.soldRecoveryTotal || 0),
    soldCount: Number(ins?.soldCount || 0),
    idleInvest: Number(ins?.idleInvestTotal || 0),
    idleAndPendingCount: Number(ins?.idleAndPendingCount || 0),
  };
});

const activeSharePercent = computed(() => {
  const total = Number(data.value?.totalAssetValue || 0);
  if (!total) return "0.0";
  return ((insightSummary.value.activeInvest / total) * 100).toFixed(1);
});

const recoveryRateText = computed(() => {
  if (!insightSummary.value.soldInvest) return "";
  return `回血 ${((insightSummary.value.soldRecovery / insightSummary.value.soldInvest) * 100).toFixed(0)}%`;
});

const activeTopAssets = computed<Asset[]>(() => {
  const ins = data.value?.assetInsight;
  if (!ins) return [];
  if (insightTab.value === "idle") return ins.topIdleAssets || [];
  if (insightTab.value === "daily") return ins.topDailyCostAssets || [];
  return ins.topActiveAssets || [];
});

const statuses = computed(() =>
  statusOrder.map((status) => ({
    status,
    count: data.value?.statusDistribution?.find((row) => row.status === status)?.count || 0,
  })),
);
const statusMax = computed(() => Math.max(1, ...statuses.value.map((s) => s.count)));

const spendBars = computed(() => (spending.value?.monthlyTrend || []).slice(-10));
const activeBarIndex = computed(() =>
  selectedBar.value >= 0 && selectedBar.value < spendBars.value.length
    ? selectedBar.value
    : spendBars.value.length - 1,
);
const activeSpendPoint = computed(() => spendBars.value[activeBarIndex.value]);
const spendMax = computed(() => Math.max(1, ...spendBars.value.map((x) => Number(x.amount || 0))));
const spendingTitleSub = computed(() =>
  granularity.value === "year" ? "按自然年聚合" : granularity.value === "week" ? "按 ISO 周聚合" : "按自然月聚合",
);
const spendingRecords = computed(() => (spending.value?.records?.items || []).slice(0, 8));
const catMax = computed(() => Math.max(1, ...categories.value.map((x) => Number(x.value || 0))));

const money = (n?: number | null) =>
  `¥${Number(n || 0).toLocaleString("zh-CN", {
    minimumFractionDigits: Number(n || 0) % 1 ? 2 : 0,
    maximumFractionDigits: 2,
  })}`;

const shortMoney = (n?: number | null) => {
  const v = Number(n || 0);
  if (v >= 10000) return `¥${(v / 10000).toFixed(1)}万`;
  return `¥${v.toLocaleString("zh-CN", { maximumFractionDigits: 0 })}`;
};

const signed = (n?: number | null) =>
  `${Number(n || 0) >= 0 ? "+" : ""}${Number(n || 0).toFixed(1)}%`;

const statusPercent = (cnt: number) => {
  const total = Number(data.value?.assetCount || 0);
  if (!total) return "0.0";
  return ((cnt / total) * 100).toFixed(1);
};

const statusTone = (status: string) => {
  if (status === "使用中") return "lime";
  if (status.includes("出售")) return "warn";
  return "neutral";
};

const catWidth = (n: number) => `${Math.max(10, (Number(n) / catMax.value) * 100)}%`;
const catTone = (index: number) => (index === 0 ? "tone-lime" : index === 1 ? "tone-gray" : "tone-soft");
const spendBarHeight = (n: number) => `${Math.max(16, Math.round((Number(n || 0) / spendMax.value) * 104))}px`;
const formatBucket = (b: string) => {
  if (granularity.value === "year") return b;
  if (granularity.value === "week") return b.replace(/^\d{4}-/, "");
  return `${Number(b.slice(5))}月`;
};
const purchaseTypeLabel = (t: "PRIMARY" | "ACCESSORY" | "SERVICE") =>
  t === "PRIMARY" ? "主商品" : t === "ACCESSORY" ? "配件" : "服务";

async function loadSpending() {
  try {
    spending.value = await api.dashboardSpending({
      granularity: granularity.value,
      page: 1,
      pageSize: 8,
    });
    selectedBar.value = -1;
  } catch {
    // 保留已有展示
  }
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const [d, sp, ms, exp] = await Promise.all([
      api.dashboard(),
      api.dashboardSpending({ granularity: granularity.value, page: 1, pageSize: 8 }).catch(() => undefined),
      membershipApi.summary("year").catch(() => undefined),
      membershipApi.expiring(2).catch(() => undefined),
    ]);
    data.value = d;
    if (sp) spending.value = sp;
    if (ms) memberSummary.value = ms;
    if (exp) memberExpiring.value = exp;
    selectedBar.value = -1;
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

function switchGranularity(g: SpendingGranularity) {
  if (granularity.value === g) return;
  granularity.value = g;
  loadSpending();
}

const openSettings = () => uni.navigateTo({ url: "/pages/settings/index" });
const openQuickAdd = () => uni.navigateTo({ url: "/pages/quick-add/index" });
const openAssets = () => uni.reLaunch({ url: "/pages/assets/home" });
const openAssetDetail = (id: number) => uni.navigateTo({ url: `/pages/assets/detail?id=${id}` });
const openMemberStats = () => uni.navigateTo({ url: "/pages/memberships/stats" });
const openMemberships = (onlyNotice: boolean) =>
  uni.reLaunch({ url: onlyNotice ? "/pages/memberships/index?noticeOnly=1" : "/pages/memberships/index" });

onLoad(load);
onShow(() => {
  if (data.value) {
    void Promise.all([
      membershipApi.expiring(2).then((r) => { memberExpiring.value = r; }).catch(() => undefined),
      membershipApi.summary("year").then((r) => { memberSummary.value = r; }).catch(() => undefined),
    ]);
  }
});
onPullDownRefresh(load);
</script>

<style scoped>
.stats-page { background: var(--dl-bg); }
.hero {
  background: var(--dl-bg);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 14px) 16px 18px;
}
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.hero-title { color: var(--dl-ink); font-size: 26px; font-weight: 700; }
.top-actions { display: flex; align-items: center; gap: 10px; }
.quick-add-pill {
  min-height: 38px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: #0f100e;
  font-size: 13px;
  font-weight: 700;
}
.group-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.second-group { margin-top: 16px; }
.group-title { font-size: 15px; font-weight: 700; color: #171915; }
.group-link {
  min-height: 30px;
  padding: 0 11px;
  border-radius: 999px;
  background: #e8ebe4;
  color: #171915;
  font-size: 11.5px;
  font-weight: 700;
}
.kpi-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.kpi-card {
  padding: 13px 14px;
  border-radius: 18px;
  background: #ffffff;
  border: 1px solid #ecefe8;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: flex-start;
  min-height: 90px;
}
.kpi-lbl { font-size: 11.5px; color: #7a8075; font-weight: 500; }
.kpi-val {
  margin-top: 6px;
  font-size: 19px;
  font-weight: 800;
  color: #171915;
  font-family: var(--font-num);
  font-variant-numeric: tabular-nums;
  line-height: 1.15;
}
.kpi-sub {
  margin-top: 4px;
  font-size: 11px;
  color: #7a8075;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.kpi-sub.ok { color: #177a49; }
.kpi-sub.warn { color: #b66f08; }

.stats-sheet {
  border-radius: 28px 28px 0 0;
  background: #f5f6f3;
  padding: 6px 16px calc(116px + env(safe-area-inset-bottom));
}
.fold-bento {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
  margin-bottom: 12px;
}
.panel-card {
  padding: 16px;
  border-radius: 20px;
  background: #ffffff;
  border: 1px solid #ecefe8;
  margin-bottom: 12px;
  min-width: 0;
}
.fold-bento .panel-card { margin-bottom: 0; }
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}
.panel-title { display: block; font-size: 15.5px; font-weight: 700; color: #171915; }
.panel-sub { display: block; margin-top: 2px; font-size: 11.5px; color: #7a8075; }

.seg-dark { display: inline-flex; align-items: center; gap: 2px; padding: 3px; border-radius: 999px; background: #eef0eb; }
.seg-btn { min-height: 28px; padding: 0 10px; border-radius: 999px; font-size: 11px; font-weight: 700; color: #4e534b; }
.seg-btn.active { background: #0f100e; color: #b7ff3c; }

.value-strip { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin-bottom: 12px; }
.vs-cell { padding: 10px; border-radius: 12px; background: #f6f8f4; }
.vs-cell.dark { background: #0f100e; }
.vs-lbl { display: block; font-size: 10.5px; color: #7a8075; }
.vs-cell.dark .vs-lbl { color: rgba(255, 255, 255, 0.68); }
.vs-val { display: block; margin-top: 3px; font-size: 14px; font-weight: 800; color: #171915; font-variant-numeric: tabular-nums; }
.vs-val.lime { color: #b7ff3c; }
.vs-sub { display: block; margin-top: 2px; font-size: 10px; color: #7a8075; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.vs-cell.dark .vs-sub { color: rgba(255, 255, 255, 0.68); }

.top-list { display: flex; flex-direction: column; gap: 8px; }
.top-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border-radius: 12px;
  background: #f8f9f6;
}
.rank-pill {
  width: 22px;
  height: 22px;
  border-radius: 7px;
  background: #eef0eb;
  color: #4e534b;
  font-size: 11px;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 22px;
}
.rank-pill.top1 { background: #0f100e; color: #b7ff3c; }
.top-mid { flex: 1; min-width: 0; }
.top-name { display: block; font-size: 13px; font-weight: 700; color: #171915; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top-meta { display: block; margin-top: 2px; font-size: 11px; color: #7a8075; }
.top-right { text-align: right; flex: 0 0 auto; }
.top-amt { display: block; font-size: 13px; font-weight: 700; color: #171915; font-variant-numeric: tabular-nums; }
.top-sub { display: block; font-size: 10.5px; color: #7a8075; }

.status-list { display: flex; flex-direction: column; gap: 12px; }
.status-top { display: flex; justify-content: space-between; font-size: 12px; margin-bottom: 5px; }
.status-name { color: #4e534b; font-weight: 600; }
.status-cnt { color: #171915; font-weight: 700; font-variant-numeric: tabular-nums; }
.status-track { height: 9px; border-radius: 999px; background: #eef0eb; overflow: hidden; }
.status-fill { height: 100%; border-radius: 999px; }
.status-fill.lime { background: #b7ff3c; }
.status-fill.warn { background: #f5a623; }
.status-fill.neutral { background: #c5cbc0; }

.spend-focus { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 8px; }
.focus-lbl { font-size: 12px; color: #7a8075; }
.focus-val { font-size: 15px; font-weight: 800; color: #171915; font-variant-numeric: tabular-nums; }
.bar-chart { height: 128px; display: flex; align-items: flex-end; gap: 6px; }
.bar-col { flex: 1; min-width: 0; height: 100%; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; gap: 6px; }
.bar-pill { width: 100%; max-width: 24px; border-radius: 8px 8px 3px 3px; background: #b7ff3c; transition: height 0.18s ease; }
.bar-pill.current { background: #0f100e; }
.bar-label { color: #4e534b; font-size: 10.5px; font-weight: 600; white-space: nowrap; }

.cat-list { display: flex; flex-direction: column; gap: 14px; }
.cat-row { display: flex; align-items: center; gap: 10px; }
.cat-name { width: 72px; flex: 0 0 72px; color: #171915; font-size: 13px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cat-track { flex: 1; height: 10px; border-radius: 999px; background: #eef0eb; overflow: hidden; }
.cat-fill { height: 100%; border-radius: 999px; }
.cat-fill.tone-lime { background: #b7ff3c; }
.cat-fill.tone-gray { background: #c5cbc0; }
.cat-fill.tone-soft { background: #d8f693; }
.cat-amount { width: 64px; flex: 0 0 64px; text-align: right; color: #171915; font-size: 13px; font-weight: 700; font-variant-numeric: tabular-nums; }

.recent-grid { display: grid; grid-template-columns: minmax(0, 1fr); gap: 8px; }
.recent-row,
.purchase-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 13px;
  background: #f8f9f6;
}
.purchase-list { display: flex; flex-direction: column; gap: 8px; }
.recent-mid { flex: 1; min-width: 0; }
.recent-name { display: block; font-size: 13.5px; font-weight: 700; color: #171915; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.recent-meta { display: block; margin-top: 2px; font-size: 11px; color: #7a8075; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.recent-amt { font-size: 13.5px; font-weight: 800; color: #171915; font-variant-numeric: tabular-nums; flex: 0 0 auto; }
.empty-mini { padding: 20px 0; text-align: center; font-size: 12px; color: #7a8075; }

/* 小米 18 Fold 展开内屏适配（4列KPI + 双栏Bento + 24px折痕中轴避让） */
@media (min-width: 580px) {
  .hero {
    padding-left: 24px;
    padding-right: 24px;
  }
  .stats-sheet {
    padding-left: 24px;
    padding-right: 24px;
  }
  .kpi-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 12px;
  }
  .fold-bento {
    grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr);
    gap: 24px;
    align-items: stretch;
  }
  .recent-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px 24px;
  }
}
</style>
