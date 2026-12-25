<template>
  <view v-if="viewMode === 'gallery'" class="page gallery-page">
    <view class="gallery-top">
      <text class="page-title">物品中心</text>
      <view class="top-actions">
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="搜索物品" @click="openSearch(false)">
          <image src="/static/icons/search-dark.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
          <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>
    </view>

    <view class="gallery-bar">
      <text class="gallery-count">{{ statusFilterLabel }} {{ visibleAssets.length }} 件</text>
      <view class="top-actions">
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="筛选与排序" @click="openSearch(true)">
          <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="切换清单视图" @click="setViewMode('list')">
          <image src="/static/icons/list.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>
    </view>

    <view v-if="loading" class="loading">正在整理物品…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <view v-else-if="!visibleAssets.length" class="empty">还没有物品，点底部加号开始记录</view>
    <view v-else class="gallery-grid">
      <view
        v-for="(asset, index) in visibleAssets"
        :key="asset.id"
        class="gallery-item touch"
        role="button"
        tabindex="0"
        @click="detail(asset.id)"
      >
        <view class="gallery-tile" :class="tileTone(index)">
          <MediaImage
            v-if="asset.coverImageUrl"
            :src="resolveMediaUrl(asset.coverImageUrl)"
            mode="aspectFill"
          />
          <text v-else class="gallery-initials">{{ asset.name.slice(0, 2) }}</text>
        </view>
        <text class="gallery-name">{{ asset.name }}</text>
        <text class="gallery-sub">
          {{ asset.status === "已出售" ? "已出售" : money(asset.totalInvest ?? asset.totalCost ?? asset.currentValue) }}
        </text>
      </view>
    </view>

    <BottomNav active="assets" />
  </view>

  <view v-else class="page-flush home-page">
    <view class="hero">
      <view class="hero-top">
        <text class="hero-title">物品中心</text>
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
          <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>

      <view class="hero-body">
        <view class="hero-stats" role="button" tabindex="0" @click="openOverview">
          <text class="hero-count">
            在用 {{ summary?.activeCount ?? activeCountFallback }} 件 / 共 {{ summary?.assetCount || assets.length }} 件
          </text>
          <view class="hero-amount">
            <text class="hero-currency">¥</text>
            <text class="hero-num">{{ amountNumber(summary?.totalAssetValue) }}</text>
          </view>
          <text class="hero-invest">累计投入 ↗</text>
          <view class="daily-pill">
            <text>日均 ¥{{ avgDailyLabel }}</text>
          </view>
        </view>

        <view
          class="hero-dial-wrap"
          role="button"
          tabindex="0"
          :aria-label="featuredAsset ? `查看${featuredAsset.name}` : '查看物品'"
          @click="featuredAsset && detail(featuredAsset.id)"
        >
          <HoldingDial :size="214" tone="lime">
            <view class="dial-product">
              <MediaImage
                v-if="featuredAsset?.coverImageUrl"
                :src="resolveMediaUrl(featuredAsset.coverImageUrl)"
                mode="aspectFill"
              />
              <view v-else class="dial-monogram">
                <text>{{ featuredAsset ? featuredAsset.name.slice(0, 2) : "DL" }}</text>
              </view>
            </view>
          </HoldingDial>
        </view>
      </view>
    </view>

    <view class="sheet-surface list-sheet">
      <view class="sheet-bar">
        <view class="status-picker touch" role="button" tabindex="0" @click="pickStatusFilter">
          <text>{{ statusFilterLabel }}</text>
          <view class="down-caret" aria-hidden="true" />
        </view>
        <view class="bar-icons">
          <view class="bar-icon touch" role="button" tabindex="0" aria-label="搜索物品" @click="openSearch(false)">
            <image src="/static/icons/search-dark.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view class="bar-icon touch" role="button" tabindex="0" aria-label="筛选与排序" @click="openSearch(true)">
            <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view class="bar-icon touch" role="button" tabindex="0" aria-label="切换画廊视图" @click="setViewMode('gallery')">
            <image src="/static/icons/grid.svg" mode="aspectFit" aria-hidden="true" />
          </view>
        </view>
      </view>

      <view v-if="loading" class="loading">正在整理物品…</view>
      <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
      <view v-else-if="!visibleAssets.length" class="empty">
        {{ statusFilter === "all" ? "尚无物品，点击底部中央加号开始记录" : "该状态下暂无物品" }}
      </view>
      <view v-else class="asset-list-grid">
        <AssetCard
          v-for="(asset, index) in visibleAssets"
          :key="asset.id"
          :asset="asset"
          :index="index"
          @select="detail"
        />
      </view>
    </view>

    <BottomNav active="assets" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import BottomNav from "@/components/BottomNav.vue";
import AssetCard from "@/components/AssetCard.vue";
import HoldingDial from "@/components/HoldingDial.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  api,
  type Asset,
  type CategoryNode,
  type Dashboard,
} from "@/services/api";
import { resolveMediaUrl } from "@/services/media";
import { categoryPathLabel } from "@/utils/dictionaries";

const VIEW_PREF_KEY = "__dl_default_view__";
const savedView = String(uni.getStorageSync(VIEW_PREF_KEY) || "list");
const viewMode = ref<"list" | "gallery">(savedView === "gallery" ? "gallery" : "list");

const assets = ref<Asset[]>([]),
  summary = ref<Dashboard>(),
  categories = ref<CategoryNode[]>([]),
  statusFilter = ref("all"),
  loading = ref(false),
  error = ref("");

const statusChoices = [
  { key: "all", label: "全部物品" },
  { key: "使用中", label: "使用中" },
  { key: "已闲置", label: "已闲置" },
  { key: "待出售", label: "待出售" },
  { key: "已出售", label: "已出售" },
  { key: "已丢弃", label: "已丢弃" },
];

const statusFilterLabel = computed(
  () => statusChoices.find((c) => c.key === statusFilter.value)?.label || "全部物品",
);

const activeCountFallback = computed(
  () => assets.value.filter((a) => a.status === "使用中").length,
);

const visibleAssets = computed(() => {
  if (statusFilter.value === "all") return assets.value;
  return assets.value.filter((a) => a.status === statusFilter.value);
});

const featuredAsset = computed(
  () =>
    assets.value.find((a) => a.status === "使用中" && a.coverImageUrl) ||
    assets.value.find((a) => a.status === "使用中") ||
    assets.value[0],
);

const avgDailyLabel = computed(() =>
  Number(summary.value?.avgDailyCost || 0).toLocaleString("zh-CN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }),
);

const amountNumber = (n?: number) =>
  Number(n || 0).toLocaleString("zh-CN", { maximumFractionDigits: 0 });
const money = (n?: number) => `¥${Number(n || 0).toLocaleString("zh-CN")}`;
const tileTone = (index: number) => {
  const m = index % 4;
  if (m === 1 || m === 3) return "tone-lime";
  if (m === 2) return "tone-gray";
  return "tone-white";
};

function setViewMode(mode: "list" | "gallery") {
  viewMode.value = mode;
}

function pickStatusFilter() {
  uni.showActionSheet({
    itemList: statusChoices.map((c) => c.label),
    success: (res) => {
      const picked = statusChoices[res.tapIndex];
      if (picked) statusFilter.value = picked.key;
    },
  });
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    if (!categories.value.length)
      categories.value = await api.categories().catch(() => []);
    const [a, s] = await Promise.all([api.assets(), api.dashboard()]);
    assets.value = a.map((asset) => ({
      ...asset,
      categoryName:
        categoryPathLabel(categories.value, asset.categoryId) ||
        asset.categoryName,
    }));
    summary.value = s;
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

const detail = (id: number) =>
    uni.navigateTo({ url: `/pages/assets/detail?id=${id}` }),
  openSearch = (openFilter: boolean) =>
    uni.navigateTo({ url: openFilter ? "/pages/assets/search?filter=1" : "/pages/assets/search" }),
  openSettings = () => uni.navigateTo({ url: "/pages/settings/index" }),
  openOverview = () => uni.reLaunch({ url: "/pages/statistics/index" });

onLoad(load);
onShow(() => {
  const pref = String(uni.getStorageSync(VIEW_PREF_KEY) || "");
  if (pref === "gallery" || pref === "list") viewMode.value = pref;
  if (assets.value.length) load();
});
onPullDownRefresh(load);
</script>
<style scoped>
.home-page {
  background: var(--dl-lime);
}
.hero {
  background: var(--dl-lime);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 14px) 20px 36px;
  position: relative;
  overflow: hidden;
}
.hero-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hero-title {
  color: var(--dl-ink);
  font-size: 26px;
  font-weight: 700;
  line-height: 1.25;
}
.hero-body {
  margin-top: 20px;
  min-height: 186px;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  position: relative;
}
.hero-stats {
  position: relative;
  z-index: 2;
  max-width: 58%;
}
.hero-count {
  display: block;
  color: var(--dl-ink);
  font-size: 13px;
  font-weight: 500;
  opacity: 0.82;
}
.hero-amount {
  margin-top: 8px;
  display: flex;
  align-items: baseline;
  gap: 3px;
  color: var(--dl-ink);
}
.hero-currency {
  font-family: var(--font-num);
  font-size: 22px;
  font-weight: 700;
}
.hero-num {
  font-family: var(--font-num);
  font-size: 40px;
  font-weight: 700;
  line-height: 1.05;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
}
.hero-invest {
  display: block;
  margin-top: 6px;
  color: var(--dl-ink);
  font-size: 13px;
  font-weight: 500;
  opacity: 0.82;
}
.daily-pill {
  margin-top: 24px;
  display: inline-flex;
  align-items: center;
  height: 28px;
  padding: 0 12px;
  border-radius: 999px;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.hero-dial-wrap {
  position: absolute;
  right: -28px;
  top: -16px;
  z-index: 1;
}
.dial-product {
  width: 146px;
  height: 146px;
  border-radius: 50%;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.dial-monogram {
  width: 120px;
  height: 120px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--dl-ink);
  font-family: var(--font-display);
  font-size: 32px;
  font-weight: 700;
}
.list-sheet {
  margin-top: -16px;
  position: relative;
  z-index: 3;
}
.sheet-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.status-picker {
  min-height: 40px;
  gap: 8px;
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.down-caret {
  width: 8px;
  height: 8px;
  margin-top: -3px;
  border-right: 1.8px solid var(--dl-ink);
  border-bottom: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
.bar-icons {
  display: flex;
  align-items: center;
  gap: 6px;
}
.bar-icon {
  width: 40px;
  min-width: 40px;
  min-height: 40px;
  height: 40px;
  border-radius: 50%;
}
.bar-icon image {
  width: 21px;
  height: 21px;
}

/* 02.1 画廊视图 */
.gallery-page {
  background: var(--dl-bg);
}
.gallery-top,
.gallery-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.gallery-bar {
  margin: 18px 0 16px;
}
.gallery-count {
  font-size: 18px;
  font-weight: 700;
  color: var(--dl-ink);
}
.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.gallery-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px 14px;
}
.gallery-item {
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}
.gallery-tile {
  width: 100%;
  aspect-ratio: 1;
  border-radius: 24px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.gallery-tile.tone-white {
  background: var(--dl-white);
}
.gallery-tile.tone-lime {
  background: var(--dl-accent-soft);
}
.gallery-tile.tone-gray {
  background: var(--dl-bg-alt);
}
.gallery-initials {
  font-family: var(--font-display);
  font-size: 28px;
  font-weight: 700;
  color: var(--dl-ink);
}
.gallery-name {
  margin-top: 10px;
  width: 100%;
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.gallery-sub {
  margin-top: 3px;
  color: var(--dl-text-secondary);
  font-family: var(--font-num);
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

/* 小米 18 Fold 展开内屏画廊与清单双栏适配 */
.asset-list-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
}
@media (min-width: 580px) {
  .asset-list-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px 24px;
  }
  .gallery-grid {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 20px 24px;
  }
}
@media (min-width: 840px) {
  .gallery-grid {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 22px 24px;
  }
}
</style>
