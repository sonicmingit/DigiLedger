<template>
  <view class="page-flush wishlist-page">
    <view class="hero">
      <view class="hero-top">
        <view class="hero-title-group">
          <PageBackButton fallback="/pages/settings/index" />
          <text class="hero-title">心愿单</text>
        </view>
        <view class="top-actions">
          <view
            class="icon-circle touch"
            :class="{ active: showFilter }"
            role="button"
            tabindex="0"
            aria-label="筛选心愿"
            @click="showFilter = !showFilter"
          >
            <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
            <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
          </view>
        </view>
      </view>

      <view
        v-if="featuredWish"
        class="featured-wish"
        role="button"
        tabindex="0"
        @click="openDetail(featuredWish.id)"
      >
        <view class="featured-left">
          <text class="featured-tag">优先入手</text>
          <text class="featured-name">{{ featuredWish.name }}</text>
          <text class="featured-price">{{ money(featuredWish.currentPrice || featuredWish.expectedPrice) }}</text>
          <text class="featured-gap">{{ targetGapLabel(featuredWish) }}</text>

          <svg class="sparkline" viewBox="0 0 144 38" aria-hidden="true">
            <line x1="2" y1="6" x2="142" y2="6" stroke="#8aa366" stroke-width="1.2" stroke-dasharray="3 4" />
            <line x1="2" y1="32" x2="142" y2="32" stroke="#8aa366" stroke-width="1.2" stroke-dasharray="3 4" />
            <polyline
              :points="sparkPoints"
              fill="none"
              stroke="#3d5f0b"
              stroke-width="2.4"
              stroke-linecap="round"
              stroke-linejoin="round"
            />
            <circle :cx="sparkEnd.x" :cy="sparkEnd.y" r="4" fill="#3d5f0b" />
          </svg>
        </view>

        <view class="featured-visual">
          <MediaImage
            v-if="featuredWish.imageUrl"
            :src="resolveMediaUrl(featuredWish.imageUrl)"
            mode="aspectFill"
          />
          <view v-else class="featured-monogram">
            <text>{{ featuredWish.name.slice(0, 2) }}</text>
          </view>
        </view>
      </view>

      <view v-else class="featured-empty">
        <text class="featured-name">记录想买的好物</text>
        <text class="featured-gap">追踪目标价，等合适时机入手</text>
      </view>
    </view>

    <view class="sheet-surface wish-sheet">
      <view class="sheet-head">
        <text class="sheet-title">
          {{ status === "purchased" ? `已购买 · ${purchasedCount}` : `计划中 · ${pendingCount}` }}
        </text>
        <text
          class="sheet-switch touch"
          role="button"
          tabindex="0"
          @click="togglePurchased"
        >
          {{ status === "purchased" ? `计划中 ${pendingCount} →` : `已购买 ${purchasedCount} →` }}
        </text>
      </view>

      <view v-if="showFilter" class="filter-drawer">
        <view class="search-box">
          <image src="/static/icons/search-dark.svg" mode="aspectFit" aria-hidden="true" />
          <input v-model="keyword" placeholder="搜索名称、品牌或来源" />
        </view>
        <view class="priority-pills">
          <view
            v-for="p in priorities"
            :key="p.value"
            class="pill"
            :class="{ active: priority === p.value }"
            role="button"
            tabindex="0"
            @click="priority = p.value"
          >
            {{ p.label }}
          </view>
        </view>
      </view>

      <view v-if="loading" class="loading">载入心愿中…</view>
      <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
      <view v-else-if="!filtered.length" class="empty">暂时没有心愿，点底部加号添加</view>
      <view
        v-for="(item, index) in filtered"
        :key="item.id"
        class="wish-row touch"
        role="button"
        tabindex="0"
        @click="openDetail(item.id)"
      >
        <view class="wish-thumb" :class="thumbTone(index)">
          <MediaImage
            v-if="item.imageUrl"
            :src="resolveMediaUrl(item.imageUrl)"
            mode="aspectFill"
          />
          <text v-else class="thumb-text">{{ item.name.slice(0, 2) }}</text>
        </view>
        <view class="wish-info">
          <text class="wish-name">{{ item.name }}</text>
          <text class="wish-meta">
            目标 {{ money(item.expectedPrice) }} · {{ statusOrPriority(item) }}
          </text>
        </view>
        <text class="wish-price">{{ money(item.currentPrice || item.expectedPrice) }}</text>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MediaImage from "@/components/MediaImage.vue";
import { api, type PricePoint, type Wishlist } from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const items = ref<Wishlist[]>([]),
  featuredHistory = ref<PricePoint[]>([]),
  loading = ref(false),
  error = ref(""),
  showFilter = ref(false),
  priority = ref(0),
  keyword = ref(""),
  status = ref<"pending" | "purchased">("pending");

const priorities = [
  { label: "全部", value: 0 },
  { label: "高优先", value: 3 },
  { label: "中优先", value: 2 },
  { label: "低优先", value: 1 },
];

const pendingItems = computed(() =>
    items.value.filter((item) => item.status !== "已购买"),
  ),
  pendingCount = computed(() => pendingItems.value.length),
  purchasedCount = computed(
    () => items.value.filter((item) => item.status === "已购买").length,
  ),
  featuredWish = computed(() => {
    const sorted = [...pendingItems.value].sort(
      (a, b) => Number(b.priority || 0) - Number(a.priority || 0),
    );
    return sorted[0];
  });

const filtered = computed(() => {
  const query = keyword.value.trim().toLocaleLowerCase();
  return items.value.filter((item) => {
    const matchesPriority = !priority.value || item.priority === priority.value;
    const purchased = item.status === "已购买";
    const matchesStatus = status.value === "purchased" ? purchased : !purchased;
    const searchable = [
      item.name,
      item.brandName,
      item.model,
      item.source,
      item.categoryName,
    ]
      .filter(Boolean)
      .join(" ")
      .toLocaleLowerCase();
    return matchesPriority && matchesStatus && (!query || searchable.includes(query));
  });
});

const sparkCoords = computed(() => {
  const values =
    featuredHistory.value.length >= 2
      ? featuredHistory.value.slice(-6).map((p) => Number(p.price))
      : [100, 82, 86, 68, 62];
  const max = Math.max(...values, 1);
  const min = Math.min(...values);
  const span = Math.max(max - min, 1);
  return values.map((v, idx) => ({
    x: 6 + (idx / Math.max(values.length - 1, 1)) * 130,
    y: 8 + ((max - v) / span) * 20,
  }));
});
const sparkPoints = computed(() =>
  sparkCoords.value.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(" "),
);
const sparkEnd = computed(
  () => sparkCoords.value[sparkCoords.value.length - 1] || { x: 136, y: 26 },
);

const money = (n?: number) => `¥${Number(n || 0).toLocaleString("zh-CN")}`;
const thumbTone = (index: number) => {
  const m = index % 3;
  if (m === 0) return "tone-lime";
  if (m === 1) return "tone-gray";
  return "tone-white";
};
function targetGapLabel(item: Wishlist) {
  const cur = Number(item.currentPrice || 0);
  const target = Number(item.expectedPrice || 0);
  if (!target) return "持续关注价格变化";
  if (cur > 0 && cur <= target) return "已达到目标价";
  if (cur > target) return `距目标价还差 ${money(cur - target)}`;
  return `目标价 ${money(target)}`;
}
function statusOrPriority(item: Wishlist) {
  if (item.status === "已购买") return "已购买";
  const cur = Number(item.currentPrice || 0);
  const target = Number(item.expectedPrice || 0);
  if (cur > 0 && target > 0 && cur <= target) return "已达标";
  return item.priority === 3 ? "高优先级" : item.priority === 2 ? "中优先级" : "低优先级";
}
function togglePurchased() {
  status.value = status.value === "purchased" ? "pending" : "purchased";
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    items.value = await api.wishlist();
    if (featuredWish.value) {
      featuredHistory.value = await api
        .wishlistPriceHistory(featuredWish.value.id)
        .catch(() => []);
    }
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

const openDetail = (id: number) =>
    uni.navigateTo({ url: `/pages/wishlist/detail?id=${id}` }),
  openSettings = () => uni.navigateTo({ url: "/pages/settings/index" });

onLoad(load);
onShow(() => {
  if (items.value.length) load();
});
onPullDownRefresh(load);
</script>
<style scoped>
.wishlist-page {
  background: var(--dl-accent-soft);
  padding-bottom: calc(28px + env(safe-area-inset-bottom));
}
.hero {
  background: var(--dl-accent-soft);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 14px) 20px 32px;
}
.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hero-title-group {
  display: flex;
  align-items: center;
  gap: 12px;
}
.hero-title {
  color: var(--dl-ink);
  font-size: 26px;
  font-weight: 700;
}
.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.icon-circle.active {
  background: var(--dl-lime);
}
.featured-wish {
  margin-top: 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.featured-left {
  flex: 1;
  min-width: 0;
}
.featured-tag,
.featured-name,
.featured-price,
.featured-gap {
  display: block;
}
.featured-tag {
  color: var(--dl-ink);
  font-size: 13px;
  opacity: 0.78;
}
.featured-name {
  margin-top: 6px;
  color: var(--dl-ink);
  font-size: 21px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.featured-price {
  margin-top: 8px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 36px;
  font-weight: 700;
  line-height: 1.08;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.featured-gap {
  margin-top: 6px;
  color: var(--dl-ink);
  font-size: 13px;
  opacity: 0.85;
}
.sparkline {
  width: 144px;
  height: 38px;
  margin-top: 12px;
  display: block;
}
.featured-visual {
  width: 140px;
  height: 140px;
  flex: 0 0 140px;
  border-radius: 28px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.featured-monogram {
  width: 124px;
  height: 124px;
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.56);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--dl-ink);
  font-size: 32px;
  font-weight: 700;
}
.featured-empty {
  padding: 28px 0 14px;
}
.wish-sheet {
  margin-top: -12px;
}
.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}
.sheet-title {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.sheet-switch {
  min-height: 36px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.filter-drawer {
  margin-bottom: 16px;
}
.search-box {
  height: 46px;
  padding: 0 14px;
  border-radius: 14px;
  background: var(--dl-bg);
  display: flex;
  align-items: center;
  gap: 8px;
}
.search-box image {
  width: 17px;
  height: 17px;
}
.search-box input {
  flex: 1;
  height: 46px;
  font-size: 14px;
}
.priority-pills {
  margin-top: 10px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.priority-pills .pill {
  min-height: 34px;
  padding: 0 14px;
  background: var(--dl-bg);
  font-size: 13px;
}
.priority-pills .pill.active {
  background: var(--dl-ink);
  color: #ffffff;
}
.wish-row {
  min-height: 82px;
  padding: 8px 0;
  justify-content: flex-start;
  gap: 14px;
}
.wish-thumb {
  width: 64px;
  height: 64px;
  flex: 0 0 64px;
  border-radius: 18px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.wish-thumb.tone-lime {
  background: var(--dl-accent-soft);
}
.wish-thumb.tone-gray {
  background: var(--dl-bg-alt);
}
.wish-thumb.tone-white {
  background: var(--dl-bg);
}
.thumb-text {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
}
.wish-info {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.wish-name {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-meta {
  color: var(--dl-muted);
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-price {
  flex: 0 0 auto;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
</style>
