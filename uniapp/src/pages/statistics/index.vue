<template>
  <!-- 10.1 支出分析子视图 -->
  <view v-if="subView === 'analysis' && data" class="page-flush stats-page">
    <view class="hero">
      <view class="top-bar">
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="返回总览" @click="subView = 'overview'">
          <view class="back-chevron" />
        </view>
        <text class="top-title">支出分析</text>
        <view class="top-spacer" />
      </view>

      <text class="hero-label">当前总值</text>
      <text class="hero-total">{{ money(data.totalAssetValue) }}</text>
      <text class="hero-sub">
        较上月 {{ signed(data.monthValueChangeRate) }} · 日均成本 {{ money(data.avgDailyCost) }}
      </text>

      <view v-if="data.valueTrend?.length" class="bar-chart compact-chart">
        <view
          v-for="(row, idx) in trendBars"
          :key="row.month"
          class="bar-col"
          @click="selectedMonth = idx"
        >
          <view
            class="bar-pill"
            :class="{ current: idx === activeBarIndex }"
            :style="{ height: barHeight(row.value, 96) }"
          />
          <text class="bar-label">{{ Number(row.month.slice(5)) }}</text>
        </view>
      </view>
    </view>

    <view class="sheet-surface stats-sheet">
      <text class="sheet-heading">状态分布</text>
      <view v-for="row in statuses" :key="row.status" class="kv-row">
        <text class="kv-label">{{ row.status }}</text>
        <text class="kv-value">{{ row.count }} 件</text>
      </view>

      <text class="sheet-heading second-heading">全部分类投入</text>
      <view v-for="row in categories" :key="row.categoryName" class="kv-row">
        <text class="kv-label">{{ row.categoryName }}</text>
        <text class="kv-value">{{ money(row.value) }}</text>
      </view>
    </view>

    <BottomNav active="statistics" />
  </view>

  <!-- 01.4 账本总览主视图 -->
  <view v-else class="page-flush stats-page">
    <view class="hero">
      <view class="top-bar">
        <text class="hero-title">账本总览</text>
        <view class="top-actions">
          <view
            class="icon-circle touch"
            role="button"
            tabindex="0"
            aria-label="支出分析"
            @click="subView = 'analysis'"
          >
            <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
            <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
          </view>
        </view>
      </view>

      <view v-if="loading" class="loading">计算数据中…</view>
      <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
      <template v-else-if="data">
        <text class="hero-label">累计投入</text>
        <text class="hero-total">{{ money(data.totalAssetValue) }}</text>
        <text class="hero-sub">
          {{ data.assetCount }} 件物品 / 在用 {{ data.activeCount }} 件 / 日均 {{ money(data.avgDailyCost) }}
        </text>

        <view class="trend-head">
          <text class="trend-caption">月度价值趋势</text>
          <text v-if="activeTrend" class="trend-highlight">
            {{ Number(activeTrend.month.slice(5)) }} 月 {{ money(activeTrend.value) }}
          </text>
        </view>

        <view v-if="trendBars.length" class="bar-chart">
          <view
            v-for="(row, idx) in trendBars"
            :key="row.month"
            class="bar-col"
            role="button"
            tabindex="0"
            @click="selectedMonth = idx"
          >
            <view
              class="bar-pill"
              :class="{ current: idx === activeBarIndex }"
              :style="{ height: barHeight(row.value, 128) }"
            />
            <text class="bar-label">{{ Number(row.month.slice(5)) }}</text>
          </view>
        </view>
      </template>
    </view>

    <view v-if="data" class="sheet-surface stats-sheet">
      <view class="sheet-head">
        <text class="sheet-heading">分类投入</text>
        <text class="analysis-link touch" role="button" tabindex="0" @click="subView = 'analysis'">
          支出分析 →
        </text>
      </view>

      <view class="membership-entry touch" role="button" tabindex="0" @click="openMemberships">
        <view class="entry-left">
          <text class="entry-title">数字会员</text>
          <text class="entry-sub">
            {{ memberNotice > 0 ? `${memberNotice} 项待关注 · 独立统计` : "买断 / 周期 / 单购" }}
          </text>
        </view>
        <view class="entry-pill">
          <text>{{ memberNotice > 0 ? `${memberNotice} 待看` : "进入 ›" }}</text>
        </view>
      </view>

      <view v-if="categories.length" class="cat-list">
        <view
          v-for="(row, index) in categories.slice(0, 6)"
          :key="row.categoryName"
          class="cat-row"
        >
          <text class="cat-name">{{ row.categoryName }}</text>
          <view class="cat-track">
            <view
              class="cat-fill"
              :class="catTone(index)"
              :style="{ width: catWidth(row.value) }"
            />
          </view>
          <text class="cat-amount">{{ money(row.value) }}</text>
        </view>
      </view>
      <view v-else class="empty">暂无分类数据</view>
    </view>

    <BottomNav active="statistics" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import BottomNav from "@/components/BottomNav.vue";
import { api, type Dashboard } from "@/services/api";
import { membershipApi } from "@/services/memberships";

const data = ref<Dashboard>(),
  subView = ref<"overview" | "analysis">("overview"),
  selectedMonth = ref(-1),
  memberNotice = ref(0),
  loading = ref(false),
  error = ref("");

const statusOrder = ["使用中", "已闲置", "待出售", "已出售", "已丢弃"];
const categories = computed(() => data.value?.categoryDistribution || []),
  trendBars = computed(() => (data.value?.valueTrend || []).slice(-12)),
  activeBarIndex = computed(() =>
    selectedMonth.value >= 0 && selectedMonth.value < trendBars.value.length
      ? selectedMonth.value
      : trendBars.value.length - 1,
  ),
  activeTrend = computed(() => trendBars.value[activeBarIndex.value]),
  statuses = computed(() =>
    statusOrder.map((status) => ({
      status,
      count:
        data.value?.statusDistribution?.find((row) => row.status === status)?.count || 0,
    })),
  ),
  catMax = computed(() =>
    Math.max(...categories.value.map((x) => Number(x.value)), 1),
  ),
  trendMax = computed(() =>
    Math.max(...trendBars.value.map((x) => Number(x.value)), 1),
  );

const money = (n?: number) =>
    `¥${Number(n || 0).toLocaleString("zh-CN", {
      minimumFractionDigits: Number(n) % 1 ? 2 : 0,
      maximumFractionDigits: 2,
    })}`,
  signed = (n?: number) =>
    `${Number(n || 0) >= 0 ? "+" : ""}${Number(n || 0).toFixed(1)}%`,
  catWidth = (n: number) => `${Math.max(10, (Number(n) / catMax.value) * 100)}%`,
  barHeight = (n: number, maxPx: number) =>
    `${Math.max(24, Math.round((Number(n) / trendMax.value) * maxPx))}px`,
  catTone = (index: number) =>
    index === 0 ? "tone-lime" : index === 1 ? "tone-gray" : "tone-soft";

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const [d, exp] = await Promise.all([
      api.dashboard(),
      membershipApi.expiring(1).catch(() => undefined),
    ]);
    data.value = d;
    memberNotice.value = exp?.noticeCount || 0;
    selectedMonth.value = -1;
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

async function refreshMemberNotice() {
  const exp = await membershipApi.expiring(1).catch(() => undefined);
  if (exp) memberNotice.value = exp.noticeCount || 0;
}

const openSettings = () => uni.navigateTo({ url: "/pages/settings/index" });
const openMemberships = () => uni.navigateTo({ url: "/pages/memberships/index" });

onLoad(load);
onShow(() => {
  if (data.value) void refreshMemberNotice();
});
onPullDownRefresh(load);
</script>
<style scoped>
.stats-page {
  background: var(--dl-accent-soft);
}
.membership-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 13px 16px;
  margin-bottom: 14px;
  border-radius: 18px;
  background: #fff;
  border: 1px solid #ecefe8;
}
.entry-title {
  display: block;
  font-size: 14.5px;
  font-weight: 700;
  color: var(--dl-ink);
}
.entry-sub {
  display: block;
  margin-top: 2px;
  font-size: 11.5px;
  color: var(--dl-muted);
}
.entry-pill {
  padding: 5px 12px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  font-size: 11.5px;
  font-weight: 700;
  color: var(--dl-ink);
  flex: 0 0 auto;
}
.hero {
  background: var(--dl-accent-soft);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 14px) 20px 30px;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hero-title {
  color: var(--dl-ink);
  font-size: 26px;
  font-weight: 700;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.back-chevron {
  width: 9px;
  height: 9px;
  margin-left: 3px;
  border-bottom: 1.8px solid var(--dl-ink);
  border-left: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.hero-label {
  display: block;
  margin-top: 22px;
  color: var(--dl-ink);
  font-size: 13px;
  opacity: 0.78;
}
.hero-total {
  display: block;
  margin-top: 6px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 42px;
  font-weight: 700;
  line-height: 1.05;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
}
.hero-sub {
  display: block;
  margin-top: 10px;
  color: var(--dl-ink);
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}
.trend-head {
  margin-top: 20px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.trend-caption {
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.trend-highlight {
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 13px;
  font-weight: 700;
}
.bar-chart {
  height: 152px;
  margin-top: 12px;
  display: flex;
  align-items: flex-end;
  gap: 8px;
}
.bar-chart.compact-chart {
  height: 118px;
  margin-top: 18px;
}
.bar-col {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}
.bar-pill {
  width: 100%;
  max-width: 24px;
  border-radius: 999px;
  background: var(--dl-deep-accent);
  transition: height var(--dur-short) var(--ease-out);
}
.bar-pill.current {
  background: var(--dl-ink);
}
.bar-label {
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 11px;
  font-weight: 600;
}
.stats-sheet {
  margin-top: -12px;
}
.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}
.sheet-heading {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.second-heading {
  display: block;
  margin: 26px 0 6px;
}
.analysis-link {
  min-height: 36px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.cat-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.cat-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.cat-name {
  width: 78px;
  flex: 0 0 78px;
  color: var(--dl-ink);
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cat-track {
  flex: 1;
  height: 14px;
  border-radius: 999px;
  background: var(--dl-bg);
  overflow: hidden;
}
.cat-fill {
  height: 100%;
  border-radius: 999px;
}
.cat-fill.tone-lime {
  background: var(--dl-lime);
}
.cat-fill.tone-gray {
  background: #e1e4dc;
}
.cat-fill.tone-soft {
  background: var(--dl-accent-soft);
}
.cat-amount {
  width: 74px;
  flex: 0 0 74px;
  text-align: right;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 15px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
</style>
