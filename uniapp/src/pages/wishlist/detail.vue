<template>
  <view class="page-flush wish-detail-page">
    <view v-if="loading" class="loading">加载心愿…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <template v-else-if="item">
      <view class="hero">
        <view class="top-bar">
          <PageBackButton fallback="/pages/wishlist/index" />
          <text class="top-title">心愿详情</text>
          <text class="top-edit touch" role="button" tabindex="0" @click="edit">编辑</text>
        </view>

        <view class="hero-content">
          <view class="hero-copy">
            <text class="hero-name">{{ item.name }}</text>
            <view class="priority-pill">
              <text>{{ priorityLabel(item.priority) }}</text>
            </view>
            <text class="hero-meta">
              {{ [item.source || item.categoryName, formatUpdated(item.lastPriceAt || item.createdAt)].filter(Boolean).join(" · ") }}
            </text>
          </view>
          <view class="hero-visual">
            <MediaImage v-if="item.imageUrl" :src="resolveMediaUrl(item.imageUrl)" mode="aspectFill" />
            <view v-else class="hero-monogram">
              <text>{{ item.name.slice(0, 2) }}</text>
            </view>
          </view>
        </view>
      </view>

      <view class="sheet-surface detail-sheet">
        <view class="price-head">
          <view>
            <text class="price-label">当前关注价</text>
            <text class="price-big">{{ money(item.currentPrice || item.expectedPrice) }}</text>
          </view>
          <view class="target-side">
            <text class="target-val">目标 {{ money(item.expectedPrice) }}</text>
            <text class="target-diff" :class="{ reached: isReached }">{{ diffLabel }}</text>
          </view>
        </view>

        <view class="chart-head">
          <text class="section-title">价格走势</text>
          <text
            v-if="history.length"
            class="all-link touch"
            role="button"
            tabindex="0"
            @click="showHistory = !showHistory"
          >
            {{ showHistory ? "收起记录" : `全部记录 (${history.length}) →` }}
          </text>
        </view>

        <view v-if="history.length" class="trend-wrap">
          <view class="trend-top-label">
            <text>{{ money(maxPrice) }}</text>
            <text class="trend-latest">{{ money(latestPrice) }}</text>
          </view>
          <svg class="trend-svg" viewBox="0 0 330 90" aria-hidden="true">
            <line x1="0" y1="10" x2="330" y2="10" stroke="#d5dad0" stroke-width="1.3" stroke-dasharray="4 5" />
            <line x1="0" y1="78" x2="330" y2="78" stroke="#29c477" stroke-width="1.3" stroke-dasharray="4 5" />
            <polyline
              :points="chartPoints"
              fill="none"
              stroke="#3d5f0b"
              stroke-width="2.6"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
            <circle :cx="chartEnd.x" :cy="chartEnd.y" r="5" fill="#3d5f0b" />
          </svg>
          <view class="trend-axis">
            <text>{{ firstDate }}</text>
            <text class="target-mark">目标 {{ money(item.expectedPrice) }}</text>
            <text>{{ lastDate }}</text>
          </view>
        </view>
        <view v-else class="empty-history">暂无价格历史，点击底部「更新价格」记录</view>

        <view v-if="showHistory && history.length" class="history-list">
          <view v-for="point in history" :key="`${point.capturedAt}-${point.price}`" class="kv-row">
            <text class="kv-label">{{ formatDate(point.capturedAt) }}</text>
            <text class="kv-value">{{ money(point.price) }}</text>
          </view>
        </view>

        <view class="meta-rows">
          <view v-if="item.status === '已购买'" class="kv-row">
            <text class="kv-label">实际购买价</text>
            <text class="kv-value">{{ money(item.purchasedPrice) }}</text>
          </view>
          <view v-if="item.link" class="kv-row touch" @click="copyLink">
            <text class="kv-label">商品链接</text>
            <text class="kv-value">点击复制 ↗</text>
          </view>
          <view v-if="item.notes" class="kv-row">
            <text class="kv-label">备注</text>
            <text class="kv-value">{{ item.notes }}</text>
          </view>
          <view class="kv-row touch" role="button" tabindex="0" @click="remove">
            <text class="kv-label danger-text">删除心愿</text>
            <view class="chevron-right" />
          </view>
        </view>
      </view>

      <view class="bottom-bar">
        <button
          v-if="item.convertedAssetId"
          class="primary right-btn"
          @click="openConvertedAsset"
        >
          查看已购物品
        </button>
        <template v-else-if="item.status !== '已购买'">
          <button class="primary ghost left-btn" @click="openPrice">更新价格</button>
          <button class="primary right-btn" @click="openPurchase">已购买，转为物品</button>
        </template>
      </view>

      <WishlistActionSheets
        ref="actionSheets"
        :wishlist="item"
        @saved="load"
        @purchased="openPurchasedAsset"
      />
    </template>

    <DlConfirmModal
      :visible="deleteOpen"
      title="删除心愿"
      message="确认删除这条心愿？删除后无法恢复。"
      tone="danger"
      confirm-text="确认删除"
      :loading="deleting"
      @cancel="deleteOpen = false"
      @confirm="confirmRemove"
    />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import WishlistActionSheets from "@/components/WishlistActionSheets.vue";
import MediaImage from "@/components/MediaImage.vue";
import DlConfirmModal from "@/components/DlConfirmModal.vue";
import { api, type PricePoint, type Wishlist } from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const id = ref(0),
  item = ref<Wishlist>(),
  history = ref<PricePoint[]>([]),
  showHistory = ref(false),
  actionSheets = ref<InstanceType<typeof WishlistActionSheets>>(),
  loading = ref(true),
  error = ref("");

const money = (value?: number) =>
    `¥${Number(value || 0).toLocaleString("zh-CN", { maximumFractionDigits: 2 })}`,
  formatDate = (value?: string) => value?.slice(0, 10) || "—",
  formatUpdated = (value?: string) => (value ? `${value.slice(5, 10).replace("-", "月")}日更新` : ""),
  priorityLabel = (priority?: number) =>
    priority === 3 ? "高优先级" : priority === 1 ? "低优先级" : "中优先级";

const isReached = computed(() => {
  const cur = Number(item.value?.currentPrice || 0);
  const target = Number(item.value?.expectedPrice || 0);
  return cur > 0 && target > 0 && cur <= target;
});
const diffLabel = computed(() => {
  const cur = Number(item.value?.currentPrice || 0);
  const target = Number(item.value?.expectedPrice || 0);
  if (!target) return "未设目标价";
  if (cur > 0 && cur <= target) return "已达目标价";
  if (cur > target) return `还差 ${money(cur - target)}`;
  return "待记录价格";
});

const chronological = computed(() => [...history.value].reverse());
const maxPrice = computed(() =>
  Math.max(...chronological.value.map((p) => Number(p.price)), Number(item.value?.expectedPrice || 1)),
);
const latestPrice = computed(
  () => chronological.value[chronological.value.length - 1]?.price ?? item.value?.currentPrice ?? 0,
);
const firstDate = computed(() =>
  (chronological.value[0]?.capturedAt || "").slice(5, 10).replace("-", "."),
);
const lastDate = computed(() =>
  (chronological.value[chronological.value.length - 1]?.capturedAt || "")
    .slice(5, 10)
    .replace("-", "."),
);
const chartCoords = computed(() => {
  const rows = chronological.value;
  if (!rows.length) return [];
  const target = Number(item.value?.expectedPrice || 0);
  const min = Math.min(...rows.map((p) => Number(p.price)), target || Infinity);
  const max = maxPrice.value;
  const span = Math.max(max - min, 1);
  return rows.map((p, idx) => ({
    x: rows.length === 1 ? 165 : 8 + (idx / (rows.length - 1)) * 314,
    y: 12 + ((max - Number(p.price)) / span) * 62,
  }));
});
const chartPoints = computed(() =>
  chartCoords.value.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(" "),
);
const chartEnd = computed(
  () => chartCoords.value[chartCoords.value.length - 1] || { x: 320, y: 60 },
);

const back = () => uni.navigateBack(),
  edit = () => uni.navigateTo({ url: `/pages/wishlist/editor?id=${id.value}` }),
  openPrice = () => actionSheets.value?.openPrice(),
  openPurchase = () => actionSheets.value?.openPurchase();

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const [detailData, priceRows] = await Promise.all([
      api.wishlistDetail(id.value),
      api.wishlistPriceHistory(id.value).catch(() => []),
    ]);
    item.value = detailData;
    history.value = [...priceRows].sort(
      (a, b) =>
        new Date(b.capturedAt || 0).getTime() - new Date(a.capturedAt || 0).getTime(),
    );
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}
function copyLink() {
  if (!item.value?.link) return;
  uni.setClipboardData({ data: item.value.link });
}
function openConvertedAsset() {
  if (!item.value?.convertedAssetId) return;
  uni.navigateTo({ url: `/pages/assets/detail?id=${item.value.convertedAssetId}` });
}
function openPurchasedAsset(assetId: number) {
  uni.redirectTo({ url: `/pages/assets/detail?id=${assetId}` });
}
const deleteOpen = ref(false),
  deleting = ref(false);

function remove() {
  deleteOpen.value = true;
}

async function confirmRemove() {
  deleting.value = true;
  try {
    await api.deleteWishlist(id.value);
    deleteOpen.value = false;
    back();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "删除失败", icon: "none" });
  } finally {
    deleting.value = false;
  }
}

onLoad((query) => {
  id.value = Number(query?.id || 0);
  load();
});
onShow(() => {
  if (item.value) load();
});
</script>

<style scoped>
.wish-detail-page {
  background: var(--dl-accent-soft);
}
.hero {
  background: var(--dl-accent-soft);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 12px) 20px 32px;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-edit {
  min-width: 44px;
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 600;
}
.hero-content {
  margin-top: 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}
.hero-copy {
  flex: 1;
  min-width: 0;
}
.hero-name {
  display: block;
  color: var(--dl-ink);
  font-size: 24px;
  font-weight: 700;
  line-height: 1.25;
}
.priority-pill {
  margin-top: 12px;
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 0 12px;
  border-radius: 10px;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-size: 12px;
  font-weight: 600;
}
.hero-meta {
  display: block;
  margin-top: 18px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.hero-visual {
  width: 134px;
  height: 134px;
  flex: 0 0 134px;
  border-radius: 28px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.hero-monogram {
  width: 120px;
  height: 120px;
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.56);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 30px;
  font-weight: 700;
  color: var(--dl-ink);
}
.detail-sheet {
  margin-top: -12px;
  padding-bottom: calc(108px + env(safe-area-inset-bottom));
}
.price-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}
.price-label {
  display: block;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.price-big {
  display: block;
  margin-top: 6px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 36px;
  font-weight: 700;
  line-height: 1.05;
  font-variant-numeric: tabular-nums;
}
.target-side {
  text-align: right;
}
.target-val,
.target-diff {
  display: block;
}
.target-val {
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 700;
}
.target-diff {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.target-diff.reached {
  color: var(--dl-success);
  font-weight: 600;
}
.chart-head {
  margin: 28px 0 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.section-title {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.all-link {
  min-height: 32px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.trend-wrap {
  padding: 6px 0 10px;
}
.trend-top-label {
  display: flex;
  justify-content: space-between;
  color: var(--dl-text-secondary);
  font-family: var(--font-num);
  font-size: 12px;
  font-weight: 600;
  margin-bottom: 4px;
}
.trend-latest {
  color: var(--dl-ink);
  font-weight: 700;
}
.trend-svg {
  width: 100%;
  height: 90px;
  display: block;
}
.trend-axis {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 6px;
  color: var(--dl-muted);
  font-family: var(--font-num);
  font-size: 12px;
}
.target-mark {
  color: var(--dl-success);
  font-weight: 600;
}
.empty-history {
  padding: 20px 0;
  color: var(--dl-muted);
  font-size: 13px;
}
.history-list {
  margin-top: 8px;
}
.meta-rows {
  margin-top: 16px;
}
.danger-text {
  color: var(--dl-danger);
}
.bottom-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  padding: 14px 20px calc(18px + env(safe-area-inset-bottom));
  background: var(--dl-white);
  display: flex;
  gap: 12px;
  transform: translateX(-50%);
}
.left-btn {
  width: 114px;
  flex: 0 0 114px;
}
.right-btn {
  flex: 1;
}
</style>
