<template>
  <view class="page stats-page">
    <AppHeader title="数据统计" subtitle="看见价值，也看见真实使用成本" />
    <view v-if="loading" class="loading">计算数据中…</view>
    <view
      v-else-if="error"
      class="error touch"
      role="button"
      tabindex="0"
      @click="load"
      @keyup.enter="load"
      @keyup.space="load"
    >
      {{ error }}
    </view>
    <template v-else-if="data">
      <view class="total">
        <text class="total-label">当前物品总值</text>
        <text class="total-value">{{ money(data.totalAssetValue) }}</text>
        <text class="rate">较上月 {{ signed(data.monthValueChangeRate) }}</text>
      </view>

      <view class="metrics">
        <view class="card">
          <text>{{ data.assetCount }}</text>
          <text>物品数量</text>
        </view>
        <view class="card">
          <text>{{ data.activeCount }}</text>
          <text>使用中</text>
        </view>
        <view class="card">
          <text>{{ data.idleCount }}</text>
          <text>已闲置</text>
        </view>
      </view>

      <view class="card distribution">
        <view class="card-head">
          <text class="card-title">分类价值分布</text>
          <text
            v-if="categories.length > 4"
            class="expand-link"
            role="button"
            tabindex="0"
            @click="showAllCategories = !showAllCategories"
            >{{ showAllCategories ? "收起" : `全部 ${categories.length} 项` }}</text
          >
        </view>
        <view
          v-for="(row, index) in visibleCategories"
          :key="row.categoryName"
          class="bar-row"
        >
          <text>{{ row.categoryName }}</text>
          <view class="track">
            <view
              class="bar"
              :class="{ lime: index === 0 }"
              :style="{ width: barWidth(row.value) }"
            />
          </view>
        </view>
        <text v-if="!categories.length" class="trend-empty">暂无分类数据</text>
      </view>

      <view class="cost">
        <view class="cost-copy">
          <text class="cost-label">平均每日使用成本</text>
          <text class="cost-value">{{ money(data.avgDailyCost) }}</text>
        </view>
        <text class="down">{{ costDeltaLabel }}</text>
      </view>

      <view class="card status-card">
        <text class="card-title">状态分布</text>
        <view class="status-proportion">
          <view
            v-for="(row, index) in statuses"
            :key="`bar-${row.status}`"
            class="status-segment"
            :class="`status-${index}`"
            :style="{ flexGrow: row.count || 0.12 }"
          />
        </view>
        <view class="status-row">
          <view
            v-for="(row, index) in statuses"
            :key="row.status"
            :class="`status-${index}`"
          >
            <text>{{ row.count }}</text>
            <text>{{ row.status }}</text>
          </view>
        </view>
      </view>

      <view class="card trend-card">
        <text class="card-title">价值趋势</text>
        <view v-if="data.valueTrend?.length" class="trend-bars">
          <view
            v-for="row in data.valueTrend"
            :key="'bar-' + row.month"
            class="trend-bar-wrap"
          >
            <view class="trend-bar" :style="{ height: trendHeight(row.value) }" />
            <text>{{ row.month.slice(5) }}</text>
          </view>
        </view>
        <view v-if="data.valueTrend?.length" class="trend-list">
          <view v-for="row in data.valueTrend" :key="row.month">
            <text>{{ row.month }}</text>
            <text>{{ money(row.value) }}</text>
          </view>
        </view>
        <text v-else class="trend-empty">暂无趋势数据</text>
      </view>
    </template>

    <BottomNav active="statistics" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh } from "@dcloudio/uni-app";
import AppHeader from "@/components/AppHeader.vue";
import BottomNav from "@/components/BottomNav.vue";
import { api, type Dashboard } from "@/services/api";

const data = ref<Dashboard>(),
  loading = ref(false),
  error = ref(""),
  showAllCategories = ref(false);

const statusOrder = ["使用中", "已闲置", "待出售", "已出售", "已丢弃"];
const categories = computed(() => data.value?.categoryDistribution || []),
  visibleCategories = computed(() =>
    showAllCategories.value ? categories.value : categories.value.slice(0, 4),
  ),
  statuses = computed(() =>
    statusOrder.map((status) => ({
      status,
      count:
        data.value?.statusDistribution?.find((row) => row.status === status)
          ?.count || 0,
    })),
  ),
  max = computed(() =>
    Math.max(...categories.value.map((x) => Number(x.value)), 1),
  );

const money = (n?: number) =>
    `¥ ${Number(n || 0).toLocaleString("zh-CN", {
      minimumFractionDigits: Number(n) % 1 ? 2 : 0,
      maximumFractionDigits: 2,
    })}`,
  signed = (n?: number) =>
    `${Number(n || 0) >= 0 ? "+" : ""}${Number(n || 0).toFixed(1)}%`,
  barWidth = (n: number) => `${Math.max(8, (n / max.value) * 100)}%`;

const costDeltaLabel = computed(() => {
  const rate = Number(data.value?.monthCostChangeRate || 0);
  if (rate < 0) return `↓ ${Math.abs(rate).toFixed(1)}%`;
  if (rate > 0) return `↑ ${rate.toFixed(1)}%`;
  return "0.0%";
});

const trendMax = computed(() =>
  Math.max(...(data.value?.valueTrend || []).map((x) => Number(x.value)), 1),
);
const trendHeight = (n: number) =>
  `${Math.max(16, (Number(n) / trendMax.value) * 112)}px`;

async function load() {
  loading.value = true;
  error.value = "";
  try {
    data.value = await api.dashboard();
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

onLoad(load);
onPullDownRefresh(load);
</script>
<style scoped>
.stats-page {
  background: var(--dl-bg);
}
.total {
  min-height: 144px;
  position: relative;
  border: 0;
  border-radius: 28px;
  background: var(--dl-lime);
  color: var(--dl-text);
  padding: 22px 24px;
}
.total-label {
  display: block;
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}
.total-value {
  display: block;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 36px;
  font-weight: 700;
  margin-top: 10px;
  line-height: 1.12;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.rate {
  position: absolute;
  right: 24px;
  bottom: 20px;
  color: var(--dl-text);
  font-size: 13px;
  font-weight: 600;
}
.metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin: 16px 0;
}
.metrics .card {
  min-width: 0;
  padding: 18px 16px;
  border: 0;
  border-radius: 24px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
}
.metrics text {
  display: block;
}
.metrics text:first-child {
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 26px;
  font-weight: 700;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}
.metrics text:last-child {
  margin-top: 8px;
  color: var(--dl-muted);
  font-size: 12px;
}
.distribution {
  padding: 20px 22px;
  border: 0;
  border-radius: 28px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.expand-link {
  color: var(--dl-muted);
  font-size: 12px;
  font-weight: 500;
}
.card-title {
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 16px;
  font-weight: 700;
}
.bar-row {
  display: flex;
  align-items: center;
  margin-top: 16px;
  font-size: 12px;
}
.bar-row > text {
  width: 56px;
  flex: 0 0 56px;
  color: var(--dl-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.track {
  flex: 1;
  height: 10px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  overflow: hidden;
}
.bar {
  height: 100%;
  border-radius: 999px;
  background: var(--dl-black);
}
.bar.lime {
  background: var(--dl-lime);
}
.cost {
  min-height: 118px;
  margin-top: 16px;
  padding: 22px 24px;
  border-radius: 28px;
  background: var(--dl-black);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.cost-copy {
  min-width: 0;
  flex: 1;
}
.cost-label {
  display: block;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.62);
}
.cost-value {
  display: block;
  font-family: var(--font-display);
  font-size: 30px;
  font-weight: 700;
  margin-top: 10px;
  font-variant-numeric: tabular-nums;
}
.down {
  flex: 0 0 auto;
  color: var(--dl-lime);
  font-size: 14px;
  font-weight: 700;
  white-space: nowrap;
}
.status-card,
.trend-card {
  margin-top: 16px;
  padding: 20px 22px;
  border: 0;
  border-radius: 28px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
}
.status-proportion {
  width: 100%;
  height: 8px;
  margin-top: 14px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  display: flex;
  gap: 2px;
}
.status-segment {
  min-width: 2px;
  flex-basis: 0;
  border-radius: 999px;
}
.status-row {
  margin-top: 14px;
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 6px;
}
.status-row > view {
  min-width: 0;
  padding: 10px 6px;
  border-top: 3px solid transparent;
  border-radius: 12px;
  background: var(--dl-bg);
}
.status-row text {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status-row text:first-child {
  font-family: var(--font-display);
  font-size: 16px;
  font-weight: 700;
}
.status-row text:last-child {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 10px;
}
.status-0 {
  border-color: var(--dl-lime) !important;
  background: var(--dl-accent-soft);
}
.status-1 {
  border-color: var(--dl-warning) !important;
  background: var(--dl-bg-alt);
}
.status-2 {
  border-color: var(--dl-text-secondary) !important;
  background: var(--dl-bg-alt);
}
.status-3 {
  border-color: var(--dl-success) !important;
  background: var(--dl-accent-soft);
}
.status-4 {
  border-color: var(--dl-muted) !important;
  background: var(--dl-bg-alt);
}
.trend-bars {
  height: 138px;
  margin-top: 16px;
  padding: 0 4px;
  display: flex;
  align-items: flex-end;
  gap: 6px;
  border-bottom: 1px solid var(--dl-border);
}
.trend-bar-wrap {
  min-width: 0;
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  align-items: center;
  gap: 4px;
  color: var(--dl-muted);
  font-size: 10px;
}
.trend-bar {
  width: 100%;
  max-width: 22px;
  min-height: 16px;
  border-radius: 7px 7px 2px 2px;
  background: var(--dl-lime);
}
.trend-list {
  margin-top: 12px;
}
.trend-list view {
  min-height: 40px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid var(--dl-bg);
  font-size: 12px;
}
.trend-list view:last-child {
  border-bottom: 0;
}
.trend-list text:first-child {
  color: var(--dl-text-secondary);
}
.trend-list text:last-child {
  font-weight: 700;
}
.trend-empty {
  display: block;
  padding: 28px 0 8px;
  color: var(--dl-muted);
  text-align: center;
  font-size: 12px;
}
</style>
