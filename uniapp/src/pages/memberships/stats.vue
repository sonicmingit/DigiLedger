<template>
  <view class="page m-stats-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/memberships/index" />
      <text class="top-title">会员统计与年度分析</text>
      <view style="width: 44px" />
    </view>

    <!-- 曜石黑时间筛选条 -->
    <view class="time-filter-bar">
      <view
        v-for="opt in rangeOptions"
        :key="opt.key"
        class="range-chip touch"
        :class="{ active: activeRange === opt.key }"
        @click="chooseRange(opt.key)"
      >
        <text>{{ opt.label }}</text>
      </view>
    </view>

    <view v-if="loading && !summary" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>

    <template v-else-if="summary">
      <view class="stats-bento" :class="{ refreshing: loading }">
        <!-- 左列（外屏顶部）：统计范围总览 + 分类总支出 + 数据提示 -->
        <view class="bento-col">
          <view class="hero-card">
            <text class="hero-lbl">{{ currentRangeLabel }}总支出</text>
            <text class="hero-val">¥{{ money(summary.totalSpendCny) }}</text>
            <text class="hero-sub">
              预估月均 ¥{{ money(summary.estimatedMonthlyRecurringCny) }} · 年化 ¥{{ money(summary.estimatedYearlyRecurringCny) }}
              <template v-if="summary.undatedSpendCny > 0"> · 未定日 ¥{{ summary.undatedSpendCny.toFixed(0) }}</template>
            </text>
          </view>

          <view class="card-block">
            <view class="block-head">
              <text class="block-title">分类总支出</text>
              <text class="block-sub">共 {{ summary.totalMembershipCount }} 项</text>
            </view>
            <view v-if="!summary.byCategory?.length" class="empty-txt">暂无分类支出</view>
            <view
              v-for="c in summary.byCategory"
              :key="c.categoryCode"
              class="cat-row touch-row"
              @click="c.categoryId && goCategory(c.categoryId)"
            >
              <view class="cat-top">
                <view class="cat-name-wrap">
                  <view class="cat-dot" :style="{ background: c.color || '#b7ff3c' }" />
                  <text class="cat-name">{{ c.categoryName }} ({{ c.membershipCount }})</text>
                </view>
                <text class="cat-amt">¥{{ money(c.totalSpendCny) }}</text>
              </view>
              <view class="track">
                <view
                  class="fill"
                  :style="{
                    width: `${c.totalSpendCny > 0 ? Math.max(4, (c.totalSpendCny / maxCat) * 100) : 0}%`,
                    background: c.color || '#b7ff3c',
                  }"
                />
              </view>
            </view>
          </view>

          <view
            v-if="summary.missingAmountRecordCount > 0 || summary.pendingFxRecordCount > 0 || summary.noRecordMembershipCount > 0"
            class="note-card"
          >
            <text class="note-txt">
              数据提示：缺原价 {{ summary.missingAmountRecordCount }} · 待折算外币 {{ summary.pendingFxRecordCount }} · 无流水 {{ summary.noRecordMembershipCount }}
            </text>
          </view>
        </view>

        <!-- 右列（外屏下半部）：年度分析（置于计费类型拆分上方） + 按计费类型拆分 + 支出趋势 -->
        <view class="bento-col">
          <view v-if="annual" class="card-block annual-card">
            <view class="block-head">
              <view>
                <text class="block-title">{{ annual.year }} 年度分析</text>
                <text class="block-sub">今年付费结构与重点软件投入</text>
              </view>
              <picker
                v-if="annualYears.length > 1"
                :range="annualYearLabels"
                :value="annualYearIdx"
                @change="onAnnualYearChange"
              >
                <view class="year-pill touch">
                  <text>{{ annual.year }} 年 ▾</text>
                </view>
              </picker>
              <view v-else class="year-pill">
                <text>{{ annual.year }} 年</text>
              </view>
            </view>

            <view class="annual-kpi-grid">
              <view class="annual-kpi dark">
                <text class="ak-lbl">年度总投入</text>
                <text class="ak-val lime">¥{{ money(annual.totalSpendCny) }}</text>
                <text class="ak-sub" :class="yoyClass">{{ yoyText }}</text>
              </view>
              <view class="annual-kpi">
                <text class="ak-lbl">续费占比</text>
                <text class="ak-val">{{ Number(annual.renewalSharePercent || 0).toFixed(1) }}%</text>
                <text class="ak-sub">续费 ¥{{ shortMoney(annual.renewalSpendCny) }} · 首购 ¥{{ shortMoney(annual.initialSpendCny) }}</text>
              </view>
              <view class="annual-kpi">
                <text class="ak-lbl">月均投入</text>
                <text class="ak-val">¥{{ money(annual.avgMonthlySpendCny) }}</text>
                <text class="ak-sub">{{ annual.recordCount }} 笔 · {{ annual.membershipCount }} 款（新增 {{ annual.newMembershipCount }}）</text>
              </view>
            </view>

            <view v-if="annual.topMemberships?.length" class="top-soft-section">
              <text class="sub-sec-title">年度投入 TOP 3 软件</text>
              <view
                v-for="(item, idx) in annual.topMemberships"
                :key="item.id"
                class="top-soft-row touch"
                @click="goDetail(item.id)"
              >
                <view class="rank-badge" :class="{ first: idx === 0 }">
                  <text>{{ idx + 1 }}</text>
                </view>
                <MembershipIconBadge :icon="item.icon" :icon-url="item.iconUrl" :name="item.name" size="sm" />
                <view class="top-soft-mid">
                  <text class="top-soft-name">{{ item.name }}</text>
                  <text class="top-soft-meta">{{ TYPE_TEXT[item.billingType] }} · {{ item.recordCount }} 笔</text>
                </view>
                <view class="top-soft-right">
                  <text class="top-soft-amt">¥{{ money(item.spendCny) }}</text>
                  <text class="top-soft-share">{{ sharePercent(item.spendCny, annual.totalSpendCny) }}</text>
                </view>
              </view>
            </view>
            <view v-else class="empty-txt">{{ annual.year }} 年暂无软件付费记录</view>
          </view>

          <view class="card-block">
            <text class="block-title">按计费类型拆分</text>
            <view v-if="!summary.byBillingType?.length" class="empty-txt">暂无类型分布</view>
            <view v-for="b in summary.byBillingType" :key="b.billingType" class="type-row">
              <view class="type-left">
                <text class="type-name">{{ TYPE_TEXT[b.billingType] }}</text>
                <text class="type-cnt">{{ b.count }} 项</text>
              </view>
              <text class="type-amt">¥{{ money(b.totalSpendCny) }}</text>
            </view>
          </view>

          <view v-if="trendPoints.length" class="card-block">
            <view class="block-head">
              <text class="block-title">支出趋势（{{ granularity === "month" ? "按月" : "按年" }}）</text>
              <view class="gran-pills">
                <view class="gran-pill touch" :class="{ active: granularity === 'year' }" @click="setGranularity('year')"><text>按年</text></view>
                <view class="gran-pill touch" :class="{ active: granularity === 'month' }" @click="setGranularity('month')"><text>按月</text></view>
              </view>
            </view>
            <view class="trend-bars">
              <view v-for="(pt, idx) in trendPoints" :key="pt.bucket" class="t-col">
                <text class="t-val">{{ shortMoney(pt.amountCny) }}</text>
                <view class="t-track">
                  <view
                    class="t-fill"
                    :class="{ latest: idx === trendPoints.length - 1 }"
                    :style="{ height: `${Math.max(10, Math.round((pt.amountCny / maxTrend) * 86))}px` }"
                  />
                </view>
                <text class="t-lbl">{{ pt.bucket.length > 4 ? pt.bucket.slice(5) : pt.bucket }}</text>
              </view>
            </view>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import { TYPE_TEXT, membershipApi, type MembershipSummary } from "@/services/memberships";
import { todayLocalIso } from "@/utils/date";

type RangeKey = "all" | "this_year" | "last_year" | "last_12m" | "this_month";

const rangeOptions: Array<{ key: RangeKey; label: string }> = [
  { key: "all", label: "全部" },
  { key: "this_year", label: "今年" },
  { key: "last_year", label: "去年" },
  { key: "last_12m", label: "近12月" },
  { key: "this_month", label: "本月" },
];

const activeRange = ref<RangeKey>("all");
const granularity = ref<"year" | "month">("year");
const analysisYear = ref<number | undefined>(undefined);
const loading = ref(false);
const error = ref("");
const summary = ref<MembershipSummary>();

const currentRangeLabel = computed(() => {
  const m: Record<RangeKey, string> = {
    all: "全时段",
    this_year: "今年",
    last_year: "去年",
    last_12m: "近 12 个月",
    this_month: "本月",
  };
  return m[activeRange.value];
});

const annual = computed(() => summary.value?.annualAnalysis || null);
const annualYears = computed(() => annual.value?.availableYears || []);
const annualYearLabels = computed(() => annualYears.value.map((y) => `${y} 年`));
const annualYearIdx = computed(() => {
  if (!annual.value) return 0;
  const idx = annualYears.value.indexOf(annual.value.year);
  return idx >= 0 ? idx : 0;
});

const yoyText = computed(() => {
  const a = annual.value;
  if (!a) return "";
  if (a.yoyChangeRate == null) {
    return a.prevYearSpendCny > 0 ? `上年 ¥${shortMoney(a.prevYearSpendCny)}` : "暂无上年对比";
  }
  const rate = Number(a.yoyChangeRate);
  return `同比 ${rate >= 0 ? "+" : ""}${rate.toFixed(1)}%`;
});

const yoyClass = computed(() => {
  const r = annual.value?.yoyChangeRate;
  if (r == null) return "muted-light";
  return Number(r) > 0 ? "warn-light" : "ok-light";
});

const maxCat = computed(() => Math.max(1, ...(summary.value?.byCategory.map((c) => c.totalSpendCny) || [1])));
const trendPoints = computed(() => (summary.value?.trend || []).slice(-8));
const maxTrend = computed(() => Math.max(1, ...trendPoints.value.map((p) => p.amountCny)));

const money = (v?: number | null) =>
  Number(v || 0).toLocaleString("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });

const shortMoney = (v?: number | null) => {
  const n = Number(v || 0);
  if (n >= 10000) return `${(n / 10000).toFixed(1)}万`;
  return n.toFixed(0);
};

const sharePercent = (part: number, total: number) => {
  if (!total || total <= 0) return "0%";
  return `${((part / total) * 100).toFixed(1)}%`;
};

function computeDateRange(): { dateFrom?: string; dateTo?: string } {
  const today = todayLocalIso();
  const now = new Date();
  const y = now.getFullYear();
  const m = now.getMonth() + 1;
  if (activeRange.value === "this_year") {
    return { dateFrom: `${y}-01-01`, dateTo: today };
  }
  if (activeRange.value === "last_year") {
    return { dateFrom: `${y - 1}-01-01`, dateTo: `${y - 1}-12-31` };
  }
  if (activeRange.value === "this_month") {
    return { dateFrom: `${y}-${String(m).padStart(2, "0")}-01`, dateTo: today };
  }
  if (activeRange.value === "last_12m") {
    const start = new Date(y, now.getMonth() - 11, 1);
    const sy = start.getFullYear();
    const sm = String(start.getMonth() + 1).padStart(2, "0");
    return { dateFrom: `${sy}-${sm}-01`, dateTo: today };
  }
  return {};
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const range = computeDateRange();
    summary.value = await membershipApi.summary({
      ...range,
      granularity: granularity.value,
      analysisYear: analysisYear.value,
    });
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
  }
}

function chooseRange(key: RangeKey) {
  if (activeRange.value === key) return;
  activeRange.value = key;
  granularity.value = key === "all" ? "year" : "month";
  load();
}

function setGranularity(g: "year" | "month") {
  if (granularity.value === g) return;
  granularity.value = g;
  load();
}

function onAnnualYearChange(e: any) {
  const idx = Number(e?.detail?.value || 0);
  const picked = annualYears.value[idx];
  if (picked) {
    analysisYear.value = picked;
    load();
  }
}

const goDetail = (id: number) => uni.navigateTo({ url: `/pages/memberships/detail?id=${id}` });
const goCategory = (categoryId: number) => uni.reLaunch({ url: `/pages/memberships/index?categoryId=${categoryId}` });

onShow(() => { load(); });
</script>

<style scoped>
.m-stats-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 40px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.top-title { font-size: 17px; font-weight: 700; color: #171915; }
.time-filter-bar {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 6px;
  padding: 6px;
  border-radius: 16px;
  background: #0f100e;
  margin-bottom: 14px;
}
.range-chip {
  min-height: 34px;
  border-radius: 999px;
  color: rgba(255, 255, 255, 0.78);
  font-size: 12px;
  font-weight: 600;
}
.range-chip.active {
  background: #b7ff3c;
  color: #0f100e;
  font-weight: 700;
}
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.stats-bento {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
  transition: opacity 0.16s ease;
}
.stats-bento.refreshing { opacity: 0.65; }
.bento-col { min-width: 0; }
.hero-card { padding: 20px; border-radius: 22px; background: #0f100e; margin-bottom: 12px; }
.hero-lbl { display: block; font-size: 12px; color: rgba(255,255,255,0.68); }
.hero-val { display: block; margin-top: 6px; font-size: 30px; font-weight: 800; color: #fff; font-variant-numeric: tabular-nums; }
.hero-sub { display: block; margin-top: 6px; font-size: 12px; color: #b7ff3c; }
.card-block { padding: 16px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; margin-bottom: 12px; }
.block-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 12px; }
.block-title { display: block; font-size: 14.5px; font-weight: 700; color: #171915; }
.block-sub { display: block; font-size: 11.5px; color: #7a8075; margin-top: 2px; }
.year-pill { padding: 5px 12px; border-radius: 999px; background: #0f100e; color: #b7ff3c; font-size: 12px; font-weight: 700; min-height: 30px; }
.annual-kpi-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin-bottom: 14px; }
.annual-kpi { padding: 10px; border-radius: 12px; background: #f5f6f3; }
.annual-kpi.dark { background: #0f100e; }
.ak-lbl { display: block; font-size: 11px; color: #7a8075; }
.annual-kpi.dark .ak-lbl { color: rgba(255, 255, 255, 0.65); }
.ak-val { display: block; margin-top: 4px; font-size: 15px; font-weight: 800; color: #171915; font-variant-numeric: tabular-nums; }
.ak-val.lime { color: #b7ff3c; }
.ak-sub { display: block; margin-top: 3px; font-size: 10.5px; color: #7a8075; line-height: 1.35; }
.ak-sub.muted-light { color: rgba(255, 255, 255, 0.68); }
.ak-sub.warn-light { color: #fbbf24; }
.ak-sub.ok-light { color: #6ee7b7; }
.sub-sec-title { display: block; font-size: 12px; font-weight: 700; color: #4e534b; margin-bottom: 8px; }
.top-soft-row { display: flex; align-items: center; gap: 10px; padding: 8px 10px; border-radius: 12px; background: #f8f9f6; margin-bottom: 8px; }
.rank-badge { width: 22px; height: 22px; border-radius: 7px; background: #eef0eb; color: #4e534b; font-size: 11px; font-weight: 800; display: flex; align-items: center; justify-content: center; flex: 0 0 22px; }
.rank-badge.first { background: #0f100e; color: #b7ff3c; }
.top-soft-mid { flex: 1; min-width: 0; }
.top-soft-name { display: block; font-size: 13px; font-weight: 700; color: #171915; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top-soft-meta { display: block; margin-top: 2px; font-size: 11px; color: #7a8075; }
.top-soft-right { text-align: right; flex: 0 0 auto; }
.top-soft-amt { display: block; font-size: 13px; font-weight: 700; color: #171915; font-variant-numeric: tabular-nums; }
.top-soft-share { display: block; font-size: 10.5px; color: #7a8075; }
.type-row { display: flex; align-items: center; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid #f0f2ec; }
.type-row:last-child { border-bottom: 0; }
.type-left { display: flex; align-items: center; gap: 8px; }
.type-name { font-size: 13px; font-weight: 600; color: #171915; }
.type-cnt { font-size: 11.5px; color: #7a8075; }
.type-amt { font-size: 13.5px; font-weight: 700; color: #171915; font-variant-numeric: tabular-nums; }
.cat-row { margin-bottom: 12px; }
.touch-row { cursor: pointer; }
.cat-top { display: flex; justify-content: space-between; align-items: center; font-size: 12.5px; margin-bottom: 5px; }
.cat-name-wrap { display: flex; align-items: center; gap: 6px; min-width: 0; }
.cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: 0 0 8px; }
.cat-name { color: #4e534b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cat-amt { font-weight: 700; color: #171915; flex: 0 0 auto; }
.track { height: 8px; border-radius: 999px; background: #eef0eb; overflow: hidden; }
.fill { height: 100%; border-radius: 999px; }
.gran-pills { display: flex; gap: 4px; padding: 3px; border-radius: 999px; background: #eef0eb; }
.gran-pill { min-height: 26px; padding: 0 10px; border-radius: 999px; font-size: 11px; font-weight: 700; color: #4e534b; }
.gran-pill.active { background: #0f100e; color: #b7ff3c; }
.trend-bars { display: flex; align-items: flex-end; gap: 8px; height: 126px; padding-top: 8px; }
.t-col { flex: 1; min-width: 0; display: flex; flex-direction: column; align-items: center; gap: 4px; }
.t-val { font-size: 10px; color: #7a8075; white-space: nowrap; }
.t-track { height: 86px; width: 100%; display: flex; align-items: flex-end; justify-content: center; }
.t-fill { width: 70%; max-width: 24px; border-radius: 6px 6px 2px 2px; background: #b7ff3c; }
.t-fill.latest { background: #0f100e; }
.t-lbl { font-size: 10.5px; color: #4e534b; font-weight: 600; }
.note-card { padding: 12px 14px; border-radius: 14px; background: #fff3d9; }
.note-txt { font-size: 11.5px; color: #a6670b; }
.empty-txt { padding: 14px 0; text-align: center; font-size: 12px; color: #7a8075; }

/* 小米 18 Fold 展开内屏双栏 Bento（24px 中轴折痕避让） */
@media (min-width: 580px) {
  .m-stats-page {
    padding-left: 24px;
    padding-right: 24px;
  }
  .stats-bento {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.12fr);
    gap: 24px;
    align-items: start;
  }
}
@media (max-width: 390px) {
  .annual-kpi-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
