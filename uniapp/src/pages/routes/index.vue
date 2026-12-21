<template>
  <view class="page routes-page">
    <view class="top-bar">
      <text class="page-title">升级路线</text>
      <view class="top-actions">
        <view
          class="icon-circle touch"
          :class="{ active: statusFilter !== 'ALL' }"
          role="button"
          tabindex="0"
          aria-label="筛选路线"
          @click="pickStatus"
        >
          <image src="/static/icons/sliders.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
          <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>
    </view>

    <view v-if="loading" class="loading">加载路线…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <view v-else-if="!visibleRoutes.length" class="empty">暂无升级路线</view>
    <template v-else>
      <!-- 主推路线大卡片 (01.3) -->
      <view
        v-if="featuredRoute"
        class="featured-card card touch"
        role="button"
        tabindex="0"
        @click="openRoute(featuredRoute.id)"
      >
        <view class="featured-head">
          <view>
            <text class="featured-title">{{ featuredRoute.name }}</text>
            <text class="featured-meta">
              {{ featuredRoute.actualSummary?.assetCount || 0 }} 件物品 · 净投入 {{ money(featuredRoute.actualSummary?.netInvestment) }}
            </text>
          </view>
          <text class="arrow-ne">↗</text>
        </view>

        <view class="featured-diagram">
          <view class="diagram-col" v-for="col in featuredCovers" :key="col.key">
            <view class="node-box large">
              <MediaImage v-if="col.top" :src="resolveMediaUrl(col.top)" mode="aspectFill" />
              <image v-else class="fallback-icon" src="/static/icons/nav-routes.svg" mode="aspectFit" aria-hidden="true" />
            </view>
            <text class="up-arrow">↑</text>
            <view class="node-box small">
              <MediaImage v-if="col.bottom" :src="resolveMediaUrl(col.bottom)" mode="aspectFill" />
              <image v-else class="fallback-icon small-icon" src="/static/icons/nav-assets.svg" mode="aspectFit" aria-hidden="true" />
            </view>
          </view>
        </view>
      </view>

      <view v-if="otherRoutes.length" class="other-head">
        <text class="other-title">其他路线</text>
        <text class="other-hint">只读查看</text>
      </view>

      <view
        v-for="(route, index) in otherRoutes"
        :key="route.id"
        class="route-row touch"
        role="button"
        tabindex="0"
        @click="openRoute(route.id)"
      >
        <view class="route-thumb" :class="index % 2 === 0 ? 'tone-gray' : 'tone-white'">
          <MediaImage
            v-if="route.coverImageUrls?.[0]"
            :src="resolveMediaUrl(route.coverImageUrls[0])"
            mode="aspectFill"
          />
          <image v-else class="fallback-icon" src="/static/icons/nav-routes.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="route-copy">
          <text class="route-name">{{ route.name }}</text>
          <text class="route-meta">
            {{ statusLabel(route.status) }} · {{ route.actualSummary?.assetCount || 0 }} 件物品 · 净投入 {{ money(route.actualSummary?.netInvestment) }}
          </text>
        </view>
        <view class="chevron-right" />
      </view>
    </template>

    <BottomNav active="routes" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh } from "@dcloudio/uni-app";
import BottomNav from "@/components/BottomNav.vue";
import MediaImage from "@/components/MediaImage.vue";
import { api, type UpgradeRoute } from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const routes = ref<UpgradeRoute[]>([]),
  statusFilter = ref<"ALL" | "ACTIVE" | "COMPLETED" | "ARCHIVED">("ALL"),
  loading = ref(false),
  error = ref("");

const visibleRoutes = computed(() =>
  statusFilter.value === "ALL"
    ? routes.value
    : routes.value.filter((r) => (r.status || "ACTIVE") === statusFilter.value),
);
const featuredRoute = computed(() => visibleRoutes.value[0]);
const otherRoutes = computed(() => visibleRoutes.value.slice(1));
const featuredCovers = computed(() => {
  const covers = featuredRoute.value?.coverImageUrls || [];
  return [
    { key: "left", top: covers[0] || "", bottom: covers[2] || "" },
    { key: "right", top: covers[1] || "", bottom: covers[3] || "" },
  ];
});

const money = (value?: number) =>
    `¥${Number(value || 0).toLocaleString("zh-CN", { maximumFractionDigits: 0 })}`,
  statusLabel = (status?: UpgradeRoute["status"]) =>
    status === "COMPLETED" ? "已完成" : status === "ARCHIVED" ? "已归档" : "进行中";

function pickStatus() {
  const opts: Array<{ label: string; value: typeof statusFilter.value }> = [
    { label: "全部路线", value: "ALL" },
    { label: "进行中", value: "ACTIVE" },
    { label: "已完成", value: "COMPLETED" },
    { label: "已归档", value: "ARCHIVED" },
  ];
  uni.showActionSheet({
    itemList: opts.map((o) => o.label),
    success: (res) => {
      if (opts[res.tapIndex]) statusFilter.value = opts[res.tapIndex].value;
    },
  });
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    routes.value = (await api.upgradeRoutes()).sort(
      (a, b) =>
        new Date(b.updatedAt || 0).getTime() - new Date(a.updatedAt || 0).getTime(),
    );
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

const openRoute = (id: number) =>
    uni.navigateTo({ url: `/pages/routes/detail?id=${id}` }),
  openSettings = () => uni.navigateTo({ url: "/pages/settings/index" });

onLoad(load);
onPullDownRefresh(load);
</script>

<style scoped>
.routes-page {
  background: var(--dl-bg);
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}
.top-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.icon-circle.active {
  background: var(--dl-lime);
}
.featured-card {
  padding: 22px 20px 24px;
  border-radius: 28px;
  display: block;
}
.featured-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}
.featured-title,
.featured-meta {
  display: block;
}
.featured-title {
  color: var(--dl-ink);
  font-size: 22px;
  font-weight: 700;
}
.featured-meta {
  margin-top: 6px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.arrow-ne {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 600;
}
.featured-diagram {
  margin-top: 22px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
}
.diagram-col {
  display: flex;
  flex-direction: column;
  align-items: center;
}
.node-box {
  border-radius: 22px;
  background: var(--dl-bg-alt);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.node-box.large {
  width: 112px;
  height: 92px;
}
.node-box.small {
  width: 68px;
  height: 68px;
  border-radius: 18px;
}
.up-arrow {
  margin: 8px 0;
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 500;
  line-height: 1;
}
.fallback-icon {
  width: 30px;
  height: 30px;
  filter: brightness(0);
  opacity: 0.48;
}
.small-icon {
  width: 22px;
  height: 22px;
}
.other-head {
  margin: 26px 0 10px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.other-title {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.other-hint {
  color: var(--dl-muted);
  font-size: 12px;
}
.route-row {
  min-height: 82px;
  padding: 8px 0;
  justify-content: flex-start;
  gap: 14px;
}
.route-thumb {
  width: 64px;
  height: 64px;
  flex: 0 0 64px;
  border-radius: 18px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.route-thumb.tone-gray {
  background: var(--dl-bg-alt);
}
.route-thumb.tone-white {
  background: var(--dl-white);
}
.route-copy {
  flex: 1;
  min-width: 0;
}
.route-name,
.route-meta {
  display: block;
}
.route-name {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.route-meta {
  margin-top: 5px;
  color: var(--dl-muted);
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
