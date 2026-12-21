<template>
  <view
    class="asset-card card touch"
    role="button"
    tabindex="0"
    @click="$emit('select', asset.id)"
    @keyup.enter="$emit('select', asset.id)"
    @keyup.space="$emit('select', asset.id)"
  >
    <view class="visual" :class="{ soft: index % 2 === 0 }">
      <MediaImage
        v-if="asset.coverImageUrl"
        :src="resolveMediaUrl(asset.coverImageUrl)"
        mode="aspectFill"
      />
      <text v-else>{{ initials }}</text>
    </view>
    <view class="content">
      <text class="name">{{ asset.name }}</text>
      <text class="meta">
        {{ asset.categoryName || asset.categoryPath || "未分类" }} ·
        {{ asset.status || "未设置" }}
      </text>
      <text class="price">{{
        money(asset.totalInvest ?? asset.totalCost ?? asset.currentValue)
      }}</text>
    </view>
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
const money = (v?: number) => `¥ ${Number(v || 0).toLocaleString("zh-CN")}`;
</script>
<style scoped>
.asset-card {
  height: 108px;
  padding: 14px;
  border: 0;
  border-radius: 28px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
  justify-content: flex-start;
  margin-bottom: 14px;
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
  overflow: hidden;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 700;
}
.visual.soft {
  background: var(--dl-accent-soft);
}
.content {
  align-self: stretch;
  min-width: 0;
  flex: 1;
  padding: 4px 4px 4px 16px;
  display: flex;
  flex-direction: column;
}
.name {
  color: var(--dl-text);
  font-size: 16px;
  line-height: 1.35;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.meta {
  margin-top: 5px;
  color: var(--dl-muted);
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.price {
  margin-top: auto;
  color: var(--dl-text);
  font-family: var(--font-label);
  font-size: 16px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
</style>
