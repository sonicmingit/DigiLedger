<template>
  <view class="page wishlist-page">
    <AppHeader title="心愿单" subtitle="把想买的先放这里，等合适时机">
      <view
        class="round-add touch"
        role="button"
        tabindex="0"
        aria-label="新增心愿"
        @click="openEditor"
        @keyup.enter="openEditor"
        @keyup.space="openEditor"
      >
        <image src="/static/icons/plus.svg" aria-hidden="true" />
      </view>
    </AppHeader>

    <view class="budget">
      <view class="budget-copy">
        <text class="budget-label">计划预算</text>
        <text class="budget-value">{{ money(total) }}</text>
      </view>
      <view class="badge">{{ items.length }} 件物品</view>
    </view>

    <view class="search card">
      <image src="/static/icons/search.svg" aria-hidden="true" />
      <input v-model="keyword" placeholder="搜索名称、品牌或来源" />
    </view>

    <view class="filter-group">
      <view class="filter-head">
        <text class="section-label">优先级</text>
        <view class="status-switch" role="tablist" aria-label="心愿状态">
          <view
            v-for="item in statuses"
            :key="item.value"
            class="status-chip"
            :class="{ active: status === item.value }"
            role="tab"
            tabindex="0"
            :aria-selected="status === item.value"
            @click="status = item.value"
            @keyup.enter="status = item.value"
            @keyup.space="status = item.value"
          >
            {{ item.label }}
          </view>
        </view>
      </view>
      <view class="pills">
        <view
          v-for="p in priorities"
          :key="p.value"
          class="pill"
          :class="{ active: priority === p.value }"
          role="button"
          tabindex="0"
          @click="priority = p.value"
          @keyup.enter="priority = p.value"
          @keyup.space="priority = p.value"
        >
          {{ p.label }}
        </view>
      </view>
    </view>

    <view v-if="loading" class="loading">载入心愿中…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}</view>
    <view v-else-if="!filtered.length" class="empty card">暂时没有心愿</view>
    <view
      v-for="(item, index) in filtered"
      :key="item.id"
      class="wish card touch"
      role="button"
      tabindex="0"
      @click="openDetail(item.id)"
      @keyup.enter="openDetail(item.id)"
      @keyup.space="openDetail(item.id)"
    >
      <view class="visual" :class="{ soft: index % 2 === 0 }">
        <MediaImage
          v-if="item.imageUrl"
          :src="resolveMediaUrl(item.imageUrl)"
          mode="aspectFill"
        />
        <text v-else>{{ item.name.slice(0, 2) }}</text>
      </view>
      <view class="wish-info">
        <text class="wish-name">{{ item.name }}</text>
        <text class="wish-meta">
          {{ priorityLabel(item.priority) }} ·
          {{ item.categoryName || item.source || "未分类" }}
        </text>
        <text class="wish-price">{{
          money(item.currentPrice || item.expectedPrice)
        }}</text>
      </view>
    </view>

    <BottomNav active="wishlist" />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import AppHeader from "@/components/AppHeader.vue";
import BottomNav from "@/components/BottomNav.vue";
import MediaImage from "@/components/MediaImage.vue";
import { api, type Wishlist } from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const items = ref<Wishlist[]>([]),
  loading = ref(false),
  error = ref(""),
  priority = ref(0),
  keyword = ref(""),
  status = ref<"all" | "pending" | "purchased">("all");

const priorities = [
    { label: "全部", value: 0 },
    { label: "高", value: 3 },
    { label: "中", value: 2 },
    { label: "低", value: 1 },
  ],
  statuses = [
    { label: "全部", value: "all" as const },
    { label: "计划中", value: "pending" as const },
    { label: "已购买", value: "purchased" as const },
  ],
  filtered = computed(() => {
    const query = keyword.value.trim().toLocaleLowerCase();
    return items.value.filter((item) => {
      const matchesPriority = !priority.value || item.priority === priority.value;
      const purchased = item.status === "已购买";
      const matchesStatus =
        status.value === "all" ||
        (status.value === "purchased" ? purchased : !purchased);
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
      return (
        matchesPriority &&
        matchesStatus &&
        (!query || searchable.includes(query))
      );
    });
  }),
  total = computed(() =>
    items.value.reduce(
      (n, x) => n + Number(x.currentPrice || x.expectedPrice || 0),
      0,
    ),
  );

const money = (n?: number) => `¥ ${Number(n || 0).toLocaleString("zh-CN")}`,
  priorityLabel = (p?: number) =>
    p === 3 ? "高优先级" : p === 2 ? "中优先级" : "低优先级";

async function load() {
  loading.value = true;
  error.value = "";
  try {
    items.value = await api.wishlist();
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

const openEditor = () => uni.navigateTo({ url: "/pages/wishlist/editor" }),
  openDetail = (id: number) =>
    uni.navigateTo({ url: `/pages/wishlist/detail?id=${id}` });

onLoad(load);
onShow(() => {
  if (items.value.length) load();
});
onPullDownRefresh(load);
</script>
<style scoped>
.wishlist-page {
  background: var(--dl-bg);
}
.round-add {
  flex: 0 0 42px;
  width: 42px;
  height: 42px;
  min-height: 42px;
  border-radius: 50%;
  background: var(--dl-black);
  box-shadow: 0 6px 16px rgba(15, 16, 14, 0.16);
}
.round-add image {
  width: 18px;
  height: 18px;
  filter: brightness(0) invert(1);
}
.budget {
  min-height: 132px;
  border-radius: 28px;
  background: var(--dl-black);
  color: #ffffff;
  padding: 22px 24px;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.budget-copy {
  min-width: 0;
  flex: 1;
}
.budget-label {
  display: block;
  color: rgba(255, 255, 255, 0.62);
  font-size: 13px;
}
.budget-value {
  display: block;
  font-family: var(--font-display);
  font-size: 34px;
  font-weight: 700;
  margin-top: 10px;
  line-height: 1.12;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.badge {
  flex: 0 0 auto;
  padding: 0 18px;
  height: 38px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  white-space: nowrap;
}
.search {
  min-height: 44px;
  margin-top: 14px;
  padding: 0 16px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-card);
  display: flex;
  align-items: center;
  box-shadow: var(--shadow-soft);
}
.search image {
  width: 16px;
  height: 16px;
  margin-right: 10px;
  opacity: 0.72;
}
.search input {
  flex: 1;
  min-height: 44px;
  font-size: 14px;
}
.filter-group {
  margin: 16px 0 16px;
}
.filter-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 10px;
}
.section-label {
  font-size: 13px;
  color: var(--dl-text-secondary);
  font-weight: 500;
}
.status-switch {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
}
.status-chip {
  min-height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 500;
  display: flex;
  align-items: center;
  justify-content: center;
  white-space: nowrap;
}
.status-chip.active {
  background: var(--dl-card);
  color: var(--dl-text);
  font-weight: 700;
  box-shadow: 0 1px 4px rgba(15, 16, 14, 0.08);
}
.pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.pills .pill {
  min-height: 36px;
  min-width: 54px;
  padding: 0 18px;
  font-size: 13px;
}
.wish {
  height: 108px;
  margin-bottom: 14px;
  padding: 14px;
  border: 0;
  border-radius: 28px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
  justify-content: flex-start;
  overflow: hidden;
}
.visual {
  width: 80px;
  height: 80px;
  flex: 0 0 80px;
  border-radius: 22px;
  background: var(--dl-bg-alt);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 700;
  overflow: hidden;
}
.visual.soft {
  background: var(--dl-accent-soft);
}
.wish-info {
  align-self: stretch;
  min-width: 0;
  flex: 1;
  padding: 4px 4px 4px 16px;
  display: flex;
  flex-direction: column;
}
.wish-name {
  color: var(--dl-text);
  font-weight: 700;
  font-size: 16px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-meta {
  font-size: 12px;
  color: var(--dl-muted);
  margin-top: 5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-price {
  color: var(--dl-text);
  font-family: var(--font-label);
  font-size: 16px;
  font-weight: 600;
  margin-top: auto;
  font-variant-numeric: tabular-nums;
}
</style>
