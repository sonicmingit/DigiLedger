<template>
  <view class="page search-page">
    <view class="search-page__header">
      <PageBackButton fallback="/pages/assets/home" />
      <AppHeader title="搜索物品" subtitle="按名称、品牌、标签快速定位" />
    </view>
    <view class="search card">
      <image
        class="search-icon"
        src="/static/icons/search.svg"
        aria-hidden="true"
      />
      <input
        v-model="keyword"
        confirm-type="search"
        placeholder="搜索名称、品牌或备注"
        @confirm="load"
        @input="scheduleLoad"
      />
      <text
        v-if="keyword"
        class="clear touch"
        role="button"
        tabindex="0"
        @click="clearKeyword"
        @keyup.enter="clearKeyword"
        @keyup.space="clearKeyword"
        >清除</text
      >
    </view>
    <view class="status-head">
      <text class="section-label">状态</text>
      <view
        class="filter-toggle touch"
        :class="{ active: filterExpanded || activeFilterCount > 0 }"
        role="button"
        tabindex="0"
        :aria-expanded="filterExpanded"
        @click="filterExpanded = !filterExpanded"
        @keyup.enter="filterExpanded = !filterExpanded"
        @keyup.space="filterExpanded = !filterExpanded"
      >
        <text>{{ activeFilterCount ? `筛选 (${activeFilterCount})` : "更多筛选" }}</text>
        <text class="filter-toggle-cue">{{ filterExpanded ? "收起" : "展开" }}</text>
      </view>
    </view>
    <view class="pills">
      <view
        v-for="item in states"
        :key="item"
        class="pill"
        :class="{ active: state === item }"
        role="button"
        tabindex="0"
        :aria-pressed="state === item"
        @click="
          state = item;
          load();
        "
        @keyup.enter="
          state = item;
          load();
        "
        @keyup.space="
          state = item;
          load();
        "
        >{{ item }}</view
      >
    </view>
    <view v-if="filterExpanded" class="filter-panel card">
      <view class="filter-field">
        <text>分类</text>
        <TreeSelect
          v-model="categoryId"
          :nodes="categories"
          placeholder="全部分类"
          clear-label="全部分类"
          search-placeholder="搜索分类"
          @change="load()"
        />
      </view>
      <view class="filter-grid">
        <view class="filter-field">
          <text>品牌</text>
          <picker :range="brandOptions" range-key="name" @change="pickBrand">
            <view class="picker">{{ selectedBrand?.name || "全部品牌" }}</view>
          </picker>
        </view>
        <view class="filter-field">
          <text>来源平台</text>
          <picker :range="platformOptions" range-key="name" @change="pickPlatform">
            <view class="picker">{{ selectedPlatform?.name || "全部平台" }}</view>
          </picker>
        </view>
      </view>
      <view class="filter-field">
        <text>标签</text>
        <TreeSelect
          v-model="tagIds"
          :nodes="tags"
          multiple
          placeholder="不限标签"
          clear-label="不限标签"
          search-placeholder="搜索标签"
          @change="load()"
        />
      </view>
      <view class="reset-row">
        <view
          class="reset touch"
          role="button"
          tabindex="0"
          :aria-disabled="!activeFilterCount"
          @click="activeFilterCount && resetFilters()"
          @keyup.enter="activeFilterCount && resetFilters()"
          @keyup.space="activeFilterCount && resetFilters()"
          >清除筛选</view
        >
      </view>
    </view>
    <view class="results">
      <text class="found" aria-live="polite">找到 {{ assets.length }} 件</text>
      <view class="result-actions">
        <picker :range="sortOptions" range-key="label" @change="pickSort">
          <text class="sort">排序：{{ currentSort.label }}</text>
        </picker>
        <view
          class="view-toggle touch"
          role="button"
          tabindex="0"
          :aria-label="
            viewMode === 'list' ? '切换为图片模式' : '切换为列表模式'
          "
          :aria-pressed="viewMode === 'grid'"
          @click="toggleView"
          @keyup.enter="toggleView"
          @keyup.space="toggleView"
        >
          <view
            class="mode-icon"
            :class="viewMode === 'list' ? 'grid-cue' : 'list-cue'"
            aria-hidden="true"
          >
            <view /><view /><view /><view />
          </view>
        </view>
      </view>
    </view>
    <view v-if="loading" class="loading">搜索中…</view>
    <view
      v-else-if="error"
      class="error touch"
      role="button"
      tabindex="0"
      @click="load"
      @keyup.enter="load"
      @keyup.space="load"
      >{{ error }}</view
    >
    <view v-else-if="!assets.length" class="empty card">没有匹配的物品</view>
    <view v-if="viewMode === 'grid'" class="asset-grid">
      <view
        v-for="asset in assets"
        :key="asset.id"
        class="asset-tile touch"
        role="button"
        tabindex="0"
        :aria-label="`${asset.name}，${money(asset.totalInvest ?? asset.totalCost ?? asset.currentValue)}`"
        @click="detail(asset.id)"
        @keyup.enter="detail(asset.id)"
        @keyup.space="detail(asset.id)"
      >
        <MediaImage
          v-if="asset.coverImageUrl"
          :src="resolveMediaUrl(asset.coverImageUrl)"
          mode="aspectFill"
          aria-hidden="true"
        />
        <view v-else class="tile-fallback" aria-hidden="true">{{
          asset.name.slice(0, 2)
        }}</view>
        <view class="tile-copy">
          <text>{{ asset.name }}</text>
          <text>{{
            money(asset.totalInvest ?? asset.totalCost ?? asset.currentValue)
          }}</text>
        </view>
      </view>
    </view>
    <template v-else>
      <AssetCard
        v-for="(asset, index) in assets"
        :key="asset.id"
        :asset="asset"
        :index="index"
        @select="detail"
      />
    </template>
    <BottomNav active="assets" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import AppHeader from "@/components/AppHeader.vue";
import BottomNav from "@/components/BottomNav.vue";
import PageBackButton from "@/components/PageBackButton.vue";
import AssetCard from "@/components/AssetCard.vue";
import TreeSelect from "@/components/TreeSelect.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  api,
  type Asset,
  type CategoryNode,
  type DictionaryBrand,
  type DictionaryPlatform,
  type DictionaryTag,
} from "@/services/api";
import { resolveMediaUrl } from "@/services/media";
import { categoryPathLabel } from "@/utils/dictionaries";

const keyword = ref(""),
  state = ref("全部"),
  states = ["全部", "使用中", "已闲置", "待出售", "已出售", "已丢弃"],
  assets = ref<Asset[]>([]),
  viewMode = ref<"list" | "grid">("list"),
  loading = ref(false),
  error = ref(""),
  filterExpanded = ref(false),
  categories = ref<CategoryNode[]>([]),
  brands = ref<DictionaryBrand[]>([]),
  platforms = ref<DictionaryPlatform[]>([]),
  tags = ref<DictionaryTag[]>([]),
  categoryId = ref<number>(),
  brandId = ref<number>(),
  platformId = ref<number>(),
  tagIds = ref<number[]>([]),
  sortKey = ref("purchase-desc");

const brandOptions = computed(() => brands.value),
  platformOptions = computed(() => platforms.value),
  selectedBrand = computed(() =>
    brands.value.find((item) => item.id === brandId.value),
  ),
  selectedPlatform = computed(() =>
    platforms.value.find((item) => item.id === platformId.value),
  ),
  activeFilterCount = computed(
    () =>
      Number(!!categoryId.value) +
      Number(!!brandId.value) +
      Number(!!platformId.value) +
      tagIds.value.length,
  );

const sortOptions = [
    { label: "最近购买", value: "purchase-desc" },
    { label: "最早购买", value: "purchase-asc" },
    { label: "名称 A-Z", value: "name-asc" },
    { label: "投入从高到低", value: "cost-desc" },
  ],
  currentSort = computed(
    () => sortOptions.find((item) => item.value === sortKey.value) || sortOptions[0],
  );

function sortAssets(rows: Asset[]) {
  const copy = [...rows];
  if (sortKey.value === "purchase-asc")
    return copy.sort(
      (a, b) =>
        new Date(a.purchaseDate || 0).getTime() -
        new Date(b.purchaseDate || 0).getTime(),
    );
  if (sortKey.value === "name-asc")
    return copy.sort((a, b) => a.name.localeCompare(b.name, "zh-CN"));
  if (sortKey.value === "cost-desc")
    return copy.sort(
      (a, b) =>
        Number(b.totalInvest || b.totalCost || 0) -
        Number(a.totalInvest || a.totalCost || 0),
    );
  return copy.sort(
    (a, b) =>
      new Date(b.purchaseDate || 0).getTime() -
      new Date(a.purchaseDate || 0).getTime(),
  );
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const rows = await api.assets({
      q: keyword.value.trim(),
      status: state.value === "全部" ? "" : state.value,
      category_id: categoryId.value,
      brand_id: brandId.value,
      platform_id: platformId.value,
      tag_ids: tagIds.value.join(","),
    });
    assets.value = sortAssets(
      rows.map((asset) => ({
        ...asset,
        categoryName:
          categoryPathLabel(categories.value, asset.categoryId) ||
          asset.categoryName,
      })),
    );
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

let timer: ReturnType<typeof setTimeout> | undefined;
function scheduleLoad() {
  clearTimeout(timer);
  timer = setTimeout(load, 280);
}
function clearKeyword() {
  keyword.value = "";
  load();
}
function pickBrand(e: any) {
  brandId.value = brandOptions.value[Number(e.detail.value)]?.id;
  load();
}
function pickPlatform(e: any) {
  platformId.value = platformOptions.value[Number(e.detail.value)]?.id;
  load();
}
function pickSort(e: any) {
  sortKey.value = sortOptions[Number(e.detail.value)]?.value || "purchase-desc";
  assets.value = sortAssets(assets.value);
}
function resetFilters() {
  categoryId.value = undefined;
  brandId.value = undefined;
  platformId.value = undefined;
  tagIds.value = [];
  load();
}
function toggleView() {
  viewMode.value = viewMode.value === "list" ? "grid" : "list";
}
const money = (value?: number) =>
  `¥ ${Number(value || 0).toLocaleString("zh-CN", {
    maximumFractionDigits: 2,
  })}`;
const detail = (id: number) =>
  uni.navigateTo({ url: `/pages/assets/detail?id=${id}` });

onLoad(async () => {
  const [categoryRows, brandRows, platformRows, tagRows] = await Promise.all([
    api.categories().catch(() => []),
    api.brands().catch(() => []),
    api.platforms().catch(() => []),
    api.tags().catch(() => []),
  ]);
  categories.value = categoryRows;
  brands.value = brandRows;
  platforms.value = platformRows;
  tags.value = tagRows;
  load();
});
onShow(() => {
  if (assets.value.length) load();
});
</script>
<style scoped>
.search-page {
  background: var(--dl-bg);
  padding-bottom: calc(112px + env(safe-area-inset-bottom));
}
.search-page__header {
  display: flex;
  align-items: flex-start;
  gap: 6px;
}
.search-page__header :deep(.page-back) {
  margin-top: 2px;
}
.search-page__header :deep(.header) {
  flex: 1;
  min-width: 0;
}
.search {
  min-height: 52px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  border: 0;
  border-radius: 999px;
  background: var(--dl-card);
  box-shadow: var(--shadow-soft);
}
.search input {
  flex: 1;
  height: 52px;
  min-width: 0;
  font-size: 14px;
}
.search-icon {
  width: 18px;
  height: 18px;
  margin-right: 12px;
  opacity: 0.78;
}
.clear {
  min-height: 36px;
  color: var(--dl-deep-accent);
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}
.status-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 18px 0 10px;
}
.section-label {
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.filter-toggle {
  min-height: 30px;
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  background: var(--dl-card);
  color: var(--dl-text-secondary);
  box-shadow: 0 2px 8px rgba(15, 16, 14, 0.04);
  gap: 6px;
  font-size: 12px;
  font-weight: 500;
}
.filter-toggle.active {
  background: var(--dl-accent-soft);
  color: var(--dl-text);
  font-weight: 600;
}
.filter-toggle-cue {
  color: var(--dl-muted);
  font-size: 11px;
}
.pills {
  display: flex;
  flex-wrap: nowrap;
  overflow-x: auto;
  width: 100%;
  gap: 8px;
  padding-bottom: 2px;
}
.pills .pill {
  min-height: 36px;
  flex: 0 0 auto;
  padding: 0 18px;
  font-size: 13px;
  white-space: nowrap;
}
.filter-panel {
  margin-top: 12px;
  padding: 18px;
  border-radius: 24px;
  box-shadow: var(--shadow-card);
}
.filter-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 10px;
}
.filter-field + .filter-field,
.filter-grid + .filter-field {
  margin-top: 14px;
}
.filter-grid .filter-field + .filter-field {
  margin-top: 0;
}
.filter-field > text {
  display: block;
  margin-bottom: 8px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.picker {
  min-height: 48px;
  padding: 0 14px;
  border: 0;
  border-radius: 16px;
  background: var(--dl-bg);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  font-size: 13px;
}
.reset-row {
  margin-top: 16px;
  padding-top: 10px;
  border-top: 1px solid var(--dl-bg);
  display: flex;
  align-items: center;
  justify-content: flex-end;
}
.reset {
  width: auto;
  min-height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--dl-bg);
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.results {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin: 22px 0 14px;
}
.found {
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 700;
  color: var(--dl-text);
}
.sort {
  color: var(--dl-text-secondary);
  font-size: 12px;
  white-space: nowrap;
}
.result-actions {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}
.view-toggle {
  width: 34px;
  min-width: 34px;
  min-height: 34px;
  height: 34px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-card);
  color: var(--dl-text);
  box-shadow: var(--shadow-soft);
}
.mode-icon {
  width: 14px;
  height: 14px;
}
.mode-icon.grid-cue {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  grid-template-rows: repeat(2, 1fr);
  gap: 2px;
}
.mode-icon.grid-cue > view {
  border-radius: 2px;
  background: currentColor;
}
.mode-icon.list-cue {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
}
.mode-icon.list-cue > view {
  width: 100%;
  height: 2px;
  border-radius: 999px;
  background: currentColor;
}
.mode-icon.list-cue > view:last-child {
  display: none;
}
.asset-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.asset-tile {
  position: relative;
  min-width: 0;
  min-height: 0;
  aspect-ratio: 1;
  padding: 0;
  border: 0;
  border-radius: 24px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}
.tile-fallback {
  width: 100%;
  height: 100%;
  background: var(--dl-accent-soft);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 24px;
  font-weight: 700;
}
.tile-copy {
  position: absolute;
  inset: auto 0 0;
  min-width: 0;
  min-height: 54px;
  padding: 8px 12px;
  background: rgba(15, 16, 14, 0.84);
  color: #ffffff;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
}
.tile-copy text {
  display: block;
  max-width: 100%;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.tile-copy text:first-child {
  font-size: 13px;
  font-weight: 700;
}
.tile-copy text:last-child {
  margin-top: 3px;
  font-size: 11px;
  font-weight: 600;
  color: var(--dl-lime);
  font-variant-numeric: tabular-nums;
}
</style>
