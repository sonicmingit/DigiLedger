<template>
  <view class="page home">
    <AppHeader title="我的物品" subtitle="让每件物品都清楚、有去处">
      <view
        class="route-entry touch"
        role="button"
        tabindex="0"
        aria-label="查看升级路线"
        @click="openRoutes"
        @keyup.enter="openRoutes"
        @keyup.space="openRoutes"
      >
        <image src="/static/icons/upgrade.svg" mode="aspectFit" aria-hidden="true" />
        <text>路线</text>
      </view>
    </AppHeader>

    <view class="summary">
      <view class="summary-main">
        <text class="summary-label">物品总值</text>
        <text class="value">{{ money(summary?.totalAssetValue) }}</text>
        <text class="count">
          共 {{ summary?.assetCount || assets.length }} 件 · 使用中
          {{ summary?.activeCount || 0 }} 件
        </text>
      </view>
      <view class="rate">{{ signed(summary?.monthValueChangeRate) }}</view>
    </view>

    <view class="filter-bar">
      <scroll-view scroll-x class="chip-scroll" :show-scrollbar="false">
        <view class="chip-row">
          <view
            class="pill"
            :class="{ active: activeFilter === 'all' }"
            role="button"
            tabindex="0"
            @click="activeFilter = 'all'"
          >
            全部
          </view>
          <view
            v-for="cat in quickCategories"
            :key="cat.id"
            class="pill"
            :class="{ active: activeFilter === `cat:${cat.id}` }"
            role="button"
            tabindex="0"
            @click="activeFilter = `cat:${cat.id}`"
          >
            {{ cat.name }}
          </view>
          <view
            class="pill"
            :class="{ active: activeFilter === 'idle' }"
            role="button"
            tabindex="0"
            @click="activeFilter = 'idle'"
          >
            闲置
          </view>
        </view>
      </scroll-view>
      <view
        class="see-all touch"
        role="button"
        tabindex="0"
        @click="openSearch"
        @keyup.enter="openSearch"
        @keyup.space="openSearch"
      >
        <text>查看全部 →</text>
      </view>
    </view>

    <view v-if="loading" class="loading">正在整理物品…</view>
    <view
      v-else-if="error"
      class="error touch"
      role="button"
      tabindex="0"
      @click="load"
      @keyup.enter="load"
      @keyup.space="load"
    >
      {{ error }}，点击重试
    </view>
    <view v-else-if="!visibleAssets.length" class="card empty">
      {{ activeFilter === "all" ? "还没有物品，先添加第一件吧" : "该筛选下暂无物品" }}
    </view>
    <AssetCard
      v-for="(asset, index) in visibleAssets"
      :key="asset.id"
      :asset="asset"
      :index="index"
      @select="detail"
    />

    <view
      class="add touch"
      role="button"
      tabindex="0"
      aria-label="录入物品"
      @click="editor"
      @keyup.enter="editor"
      @keyup.space="editor"
    >
      <image src="/static/icons/plus.svg" aria-hidden="true" />
    </view>

    <BottomNav active="assets" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import AppHeader from "@/components/AppHeader.vue";
import BottomNav from "@/components/BottomNav.vue";
import AssetCard from "@/components/AssetCard.vue";
import {
  api,
  type Asset,
  type CategoryNode,
  type Dashboard,
} from "@/services/api";
import { categoryPathLabel } from "@/utils/dictionaries";

const assets = ref<Asset[]>([]),
  summary = ref<Dashboard>(),
  categories = ref<CategoryNode[]>([]),
  activeFilter = ref("all"),
  loading = ref(false),
  error = ref("");

const quickCategories = computed(() => categories.value.slice(0, 2));

function collectCategoryIds(node: CategoryNode): Set<number> {
  const ids = new Set<number>([node.id]);
  for (const child of node.children || []) {
    for (const id of collectCategoryIds(child)) ids.add(id);
  }
  return ids;
}

const visibleAssets = computed(() => {
  if (activeFilter.value === "idle") {
    return assets.value.filter((asset) => asset.status === "已闲置");
  }
  if (activeFilter.value.startsWith("cat:")) {
    const targetId = Number(activeFilter.value.slice(4));
    const root = categories.value.find((cat) => cat.id === targetId);
    const ids = root ? collectCategoryIds(root) : new Set([targetId]);
    return assets.value.filter(
      (asset) => asset.categoryId != null && ids.has(asset.categoryId),
    );
  }
  return assets.value;
});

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

const money = (n?: number) => `¥ ${Number(n || 0).toLocaleString("zh-CN")}`,
  signed = (n?: number) =>
    `${Number(n || 0) >= 0 ? "+" : ""}${Number(n || 0).toFixed(1)}%`;
const detail = (id: number) =>
    uni.navigateTo({ url: `/pages/assets/detail?id=${id}` }),
  editor = () => uni.navigateTo({ url: "/pages/assets/editor" }),
  openSearch = () => uni.navigateTo({ url: "/pages/assets/search" }),
  openRoutes = () => uni.navigateTo({ url: "/pages/routes/index" });

onLoad(load);
onShow(() => {
  if (assets.value.length) load();
});
onPullDownRefresh(load);
</script>
<style scoped>
.home {
  background: var(--dl-bg);
}
.route-entry {
  flex: 0 0 auto;
  min-height: 36px;
  height: 36px;
  padding: 0 14px;
  margin-top: 2px;
  border-radius: 999px;
  background: var(--dl-card);
  color: var(--dl-text);
  box-shadow: var(--shadow-soft);
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.route-entry image {
  width: 14px;
  height: 14px;
  filter: brightness(0);
}
.summary {
  min-height: 144px;
  padding: 22px 24px;
  border: 0;
  border-radius: 28px;
  background: var(--dl-lime);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.summary-main {
  min-width: 0;
  flex: 1;
}
.summary-label,
.value,
.count {
  display: block;
}
.summary-label {
  color: var(--dl-text);
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}
.value {
  margin-top: 8px;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 36px;
  font-weight: 700;
  line-height: 1.12;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.count {
  margin-top: 10px;
  color: var(--dl-text);
  font-size: 13px;
  font-weight: 500;
  opacity: 0.85;
}
.rate {
  flex: 0 0 auto;
  min-width: 74px;
  height: 74px;
  padding: 0 12px;
  border-radius: 22px;
  background: var(--dl-black);
  color: #ffffff;
  font-family: var(--font-label);
  font-size: 15px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  font-variant-numeric: tabular-nums;
}
.filter-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 18px 0 16px;
}
.chip-scroll {
  min-width: 0;
  flex: 1;
  white-space: nowrap;
}
.chip-row {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding-right: 4px;
}
.chip-row .pill {
  min-height: 36px;
  padding: 0 16px;
  font-size: 13px;
}
.see-all {
  flex: 0 0 auto;
  min-height: 36px;
  padding: 0 2px 0 6px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
}
.add {
  position: fixed;
  z-index: var(--z-raised);
  right: max(20px, calc((100% - var(--app-max)) / 2 + 20px));
  bottom: calc(98px + env(safe-area-inset-bottom));
  width: 56px;
  min-width: 56px;
  height: 56px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: var(--dl-black);
  color: #ffffff;
  box-shadow: 0 10px 24px rgba(15, 16, 14, 0.24);
}
.add image {
  width: 22px;
  height: 22px;
  filter: brightness(0) invert(1);
}
</style>
