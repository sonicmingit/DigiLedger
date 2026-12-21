<template>
  <!-- 02.3 筛选与排序视图 -->
  <view v-if="filterExpanded" class="page filter-page">
    <view class="top-bar">
      <view class="icon-circle touch" role="button" tabindex="0" aria-label="关闭筛选" @click="filterExpanded = false">
        <view class="back-chevron" />
      </view>
      <text class="top-title">筛选与排序</text>
      <view class="top-spacer" />
    </view>

    <view class="filter-group">
      <text class="group-label">状态</text>
      <view class="chip-grid">
        <view
          v-for="item in states"
          :key="item"
          class="pill"
          :class="{ active: state === item }"
          role="button"
          tabindex="0"
          @click="state = item"
        >
          {{ item }}
        </view>
      </view>
    </view>

    <view class="filter-group">
      <text class="group-label">类别</text>
      <view class="chip-grid">
        <view
          class="pill"
          :class="{ active: !categoryId }"
          role="button"
          tabindex="0"
          @click="categoryId = undefined"
        >
          全部
        </view>
        <view
          v-for="cat in categories.slice(0, 6)"
          :key="cat.id"
          class="pill"
          :class="{ active: categoryId === cat.id }"
          role="button"
          tabindex="0"
          @click="categoryId = cat.id"
        >
          {{ cat.name }}
        </view>
      </view>
      <view v-if="categories.length > 6" class="tree-wrap">
        <TreeSelect
          v-model="categoryId"
          :nodes="categories"
          placeholder="更多层级分类"
          clear-label="全部分类"
          search-placeholder="搜索分类"
        />
      </view>
    </view>

    <view class="filter-group">
      <text class="group-label">品牌</text>
      <view class="chip-grid">
        <view
          class="pill"
          :class="{ active: !brandId }"
          role="button"
          tabindex="0"
          @click="brandId = undefined"
        >
          全部
        </view>
        <view
          v-for="b in brands.slice(0, 8)"
          :key="b.id"
          class="pill"
          :class="{ active: brandId === b.id }"
          role="button"
          tabindex="0"
          @click="brandId = b.id"
        >
          {{ b.name }}
        </view>
      </view>
    </view>

    <view v-if="platforms.length" class="filter-group">
      <text class="group-label">来源平台</text>
      <view class="chip-grid">
        <view
          class="pill"
          :class="{ active: !platformId }"
          role="button"
          tabindex="0"
          @click="platformId = undefined"
        >
          全部
        </view>
        <view
          v-for="p in platforms.slice(0, 6)"
          :key="p.id"
          class="pill"
          :class="{ active: platformId === p.id }"
          role="button"
          tabindex="0"
          @click="platformId = p.id"
        >
          {{ p.name }}
        </view>
      </view>
    </view>

    <view v-if="tags.length" class="filter-group">
      <text class="group-label">标签</text>
      <TreeSelect
        v-model="tagIds"
        :nodes="tags"
        multiple
        placeholder="全部标签"
        clear-label="不限标签"
        search-placeholder="搜索标签"
      />
    </view>

    <view class="filter-group">
      <text class="group-label">排序</text>
      <view class="chip-grid">
        <view
          v-for="opt in sortOptions"
          :key="opt.value"
          class="pill"
          :class="{ active: sortKey === opt.value }"
          role="button"
          tabindex="0"
          @click="sortKey = opt.value"
        >
          {{ opt.label }}
        </view>
      </view>
    </view>

    <view class="bottom-bar">
      <button class="primary white reset-btn" @click="resetFilters">重置</button>
      <button class="primary apply-btn" @click="applyFilters">查看结果</button>
    </view>
  </view>

  <!-- 02.2 搜索物品视图 -->
  <view v-else class="page search-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/assets/home" />
      <text class="top-title">{{ pageTitle }}</text>
      <view
        class="icon-circle touch"
        :class="{ 'has-filter': activeFilterCount > 0 }"
        role="button"
        tabindex="0"
        aria-label="筛选与排序"
        @click="filterExpanded = true"
      >
        <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
      </view>
    </view>

    <view v-if="intentHint" class="intent-tip">
      <text>{{ intentHint }}</text>
    </view>

    <view class="search-box">
      <image class="search-icon" src="/static/icons/search-dark.svg" aria-hidden="true" />
      <input
        v-model="keyword"
        confirm-type="search"
        placeholder="搜索名称、品牌或备注"
        @confirm="confirmSearch"
        @input="scheduleLoad"
      />
      <view
        v-if="keyword"
        class="clear-btn touch"
        role="button"
        tabindex="0"
        aria-label="清除搜索"
        @click="clearKeyword"
      >
        ×
      </view>
    </view>

    <view v-if="activeFilterCount > 0 || state !== '全部'" class="active-chips">
      <view v-if="state !== '全部'" class="active-chip" @click="state = '全部'; load()">
        <text>{{ state }} ×</text>
      </view>
      <view v-if="categoryId" class="active-chip" @click="categoryId = undefined; load()">
        <text>{{ categoryLabel }} ×</text>
      </view>
      <view v-if="brandId" class="active-chip" @click="brandId = undefined; load()">
        <text>{{ selectedBrand?.name }} ×</text>
      </view>
      <view v-if="platformId" class="active-chip" @click="platformId = undefined; load()">
        <text>{{ selectedPlatform?.name }} ×</text>
      </view>
      <view v-if="tagIds.length" class="active-chip" @click="tagIds = []; load()">
        <text>标签 {{ tagIds.length }} ×</text>
      </view>
    </view>

    <view class="result-head">
      <text class="found" aria-live="polite">{{ assets.length }} 件相关物品</text>
      <text class="sort-hint">{{ currentSort.label }}</text>
    </view>

    <view v-if="loading" class="loading">搜索中…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <view v-else-if="!assets.length" class="empty">没有匹配的物品</view>
    <view v-else class="result-list">
      <AssetCard
        v-for="(asset, index) in assets"
        :key="asset.id"
        :asset="asset"
        :index="index"
        @select="detail"
      />
    </view>

    <view v-if="recentSearches.length" class="recent-section">
      <text class="group-label">最近搜索</text>
      <view class="chip-grid">
        <view
          v-for="term in recentSearches"
          :key="term"
          class="pill"
          :class="{ active: keyword.trim() === term }"
          role="button"
          tabindex="0"
          @click="keyword = term; load()"
        >
          {{ term }}
        </view>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import AssetCard from "@/components/AssetCard.vue";
import TreeSelect from "@/components/TreeSelect.vue";
import {
  api,
  type Asset,
  type CategoryNode,
  type DictionaryBrand,
  type DictionaryPlatform,
  type DictionaryTag,
} from "@/services/api";
import { categoryPathLabel } from "@/utils/dictionaries";

const RECENT_KEY = "__dl_recent_searches__";
const keyword = ref(""),
  state = ref("全部"),
  intent = ref<"" | "purchase" | "sale">(""),
  states = ["全部", "使用中", "已闲置", "待出售", "已出售", "已丢弃"],
  assets = ref<Asset[]>([]),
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
  sortKey = ref("purchase-desc"),
  recentSearches = ref<string[]>([]);

const pageTitle = computed(() =>
  intent.value === "purchase"
    ? "选择物品记一笔"
    : intent.value === "sale"
      ? "选择出售物品"
      : "搜索物品",
);
const intentHint = computed(() =>
  intent.value === "purchase"
    ? "选择一件物品后，在详情底部打开「收支记录」添加配件或服务。"
    : intent.value === "sale"
      ? "选择要登记出售的物品，进入详情后点击「出售」。"
      : "",
);

const selectedBrand = computed(() =>
    brands.value.find((item) => item.id === brandId.value),
  ),
  selectedPlatform = computed(() =>
    platforms.value.find((item) => item.id === platformId.value),
  ),
  categoryLabel = computed(
    () => categoryPathLabel(categories.value, categoryId.value) || "已选分类",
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
    { label: "总投入", value: "cost-desc" },
    { label: "日均成本", value: "daily-desc" },
    { label: "最早购买", value: "purchase-asc" },
    { label: "名称 A-Z", value: "name-asc" },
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
  if (sortKey.value === "daily-desc")
    return copy.sort(
      (a, b) =>
        Number(b.avgCostPerDay || b.dailyCost || 0) -
        Number(a.avgCostPerDay || a.dailyCost || 0),
    );
  return copy.sort(
    (a, b) =>
      new Date(b.purchaseDate || 0).getTime() -
      new Date(a.purchaseDate || 0).getTime(),
  );
}

function saveRecent(term: string) {
  const clean = term.trim();
  if (!clean) return;
  const next = [clean, ...recentSearches.value.filter((t) => t !== clean)].slice(0, 6);
  recentSearches.value = next;
  try {
    uni.setStorageSync(RECENT_KEY, JSON.stringify(next));
  } catch (_) {}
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
function confirmSearch() {
  saveRecent(keyword.value);
  load();
}
function clearKeyword() {
  keyword.value = "";
  load();
}
function resetFilters() {
  state.value = "全部";
  categoryId.value = undefined;
  brandId.value = undefined;
  platformId.value = undefined;
  tagIds.value = [];
  sortKey.value = "purchase-desc";
}
function applyFilters() {
  filterExpanded.value = false;
  load();
}

const detail = (id: number) => {
  const suffix =
    intent.value === "purchase"
      ? "&open=records"
      : intent.value === "sale"
        ? "&open=sale"
        : "";
  uni.navigateTo({ url: `/pages/assets/detail?id=${id}${suffix}` });
};

onLoad(async (q) => {
  if (q?.filter === "1") filterExpanded.value = true;
  if (q?.intent === "purchase" || q?.intent === "sale") intent.value = q.intent;
  if (intent.value === "sale") state.value = "使用中";
  try {
    const raw = uni.getStorageSync(RECENT_KEY);
    if (raw) recentSearches.value = JSON.parse(raw);
  } catch (_) {}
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
.search-page,
.filter-page {
  background: var(--dl-bg);
  padding-bottom: calc(108px + env(safe-area-inset-bottom));
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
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
.has-filter {
  background: var(--dl-lime);
}
.intent-tip {
  margin-bottom: 14px;
  padding: 12px 16px;
  border-radius: 16px;
  background: var(--dl-accent-soft);
  color: var(--dl-ink);
  font-size: 13px;
  line-height: 1.5;
}
.search-box {
  height: 52px;
  padding: 0 16px;
  border-radius: 18px;
  background: var(--dl-white);
  display: flex;
  align-items: center;
  gap: 10px;
  box-shadow: var(--shadow-soft);
}
.search-icon {
  width: 19px;
  height: 19px;
  flex: 0 0 19px;
}
.search-box input {
  flex: 1;
  min-width: 0;
  height: 52px;
  font-size: 15px;
}
.clear-btn {
  width: 32px;
  min-width: 32px;
  min-height: 32px;
  color: var(--dl-ink);
  font-size: 22px;
  font-weight: 300;
}
.active-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}
.active-chip {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  background: var(--dl-ink);
  color: #ffffff;
  font-size: 12px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
}
.result-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin: 22px 0 8px;
}
.found {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.sort-hint {
  color: var(--dl-muted);
  font-size: 12px;
}
.result-list {
  margin-top: 4px;
}
.recent-section {
  margin-top: 28px;
}
.filter-group {
  margin-top: 22px;
}
.group-label {
  display: block;
  margin-bottom: 12px;
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 700;
}
.chip-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.chip-grid .pill {
  min-height: 44px;
  padding: 0 18px;
  border-radius: 16px;
}
.tree-wrap {
  margin-top: 10px;
}
.bottom-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  padding: 14px 20px calc(18px + env(safe-area-inset-bottom));
  background: var(--dl-bg);
  display: flex;
  gap: 12px;
  transform: translateX(-50%);
}
.reset-btn {
  width: 114px;
  flex: 0 0 114px;
}
.apply-btn {
  flex: 1;
}
</style>
