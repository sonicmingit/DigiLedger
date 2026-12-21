<template>
  <view
    class="asset-row touch"
    role="button"
    tabindex="0"
    @click="$emit('select', asset.id)"
    @keyup.enter="$emit('select', asset.id)"
    @keyup.space="$emit('select', asset.id)"
  >
    <view class="thumb" :class="thumbTone">
      <MediaImage
        v-if="asset.coverImageUrl"
        :src="resolveMediaUrl(asset.coverImageUrl)"
        mode="aspectFill"
      />
      <text v-else class="thumb-text">{{ initials }}</text>
    </view>
    <view class="info">
      <text class="name">{{ asset.name }}</text>
      <text class="meta">{{ subtitle }}</text>
    </view>
    <text class="price">{{ priceLabel }}</text>
  </view>
</template>
<script setup lang="ts">
import { computed } from "vue";
import MediaImage from "@/components/MediaImage.vue";
import type { Asset } from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const props = withDefaults(defineProps<{ asset: Asset; index?: number }>(), {
  index: 0,
});
defineEmits<{ (e: "select", id: number): void }>();

const initials = computed(() => props.asset.name.slice(0, 2));
const thumbTone = computed(() => {
  const mod = props.index % 3;
  if (mod === 1) return "tone-lime";
  if (mod === 2) return "tone-gray";
  return "tone-white";
});
const money = (v?: number) => `¥${Number(v || 0).toLocaleString("zh-CN")}`;
const priceLabel = computed(() =>
  money(props.asset.totalInvest ?? props.asset.totalCost ?? props.asset.currentValue),
);
const subtitle = computed(() => {
  const status = props.asset.status || "使用中";
  if (status === "已出售" && props.asset.lastNetIncome != null) {
    return `${status} · 净收入 ${money(props.asset.lastNetIncome)}`;
  }
  if (props.asset.useDays != null && props.asset.useDays > 0) {
    return `${status} · 已用 ${props.asset.useDays} 天`;
  }
  return `${status} · ${props.asset.categoryName || props.asset.categoryPath || "未分类"}`;
});
</script>
<style scoped>
.asset-row {
  min-height: 82px;
  padding: 8px 0;
  justify-content: flex-start;
  gap: 14px;
}
.thumb {
  width: 64px;
  height: 64px;
  flex: 0 0 64px;
  border-radius: 18px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.thumb.tone-white {
  background: var(--dl-bg);
}
.thumb.tone-lime {
  background: var(--dl-accent-soft);
}
.thumb.tone-gray {
  background: var(--dl-bg-alt);
}
.thumb-text {
  color: var(--dl-ink);
  font-family: var(--font-display);
  font-size: 16px;
  font-weight: 700;
}
.info {
  min-width: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.name {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.meta {
  color: var(--dl-muted);
  font-size: 13px;
  line-height: 1.35;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.price {
  flex: 0 0 auto;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
</style>
