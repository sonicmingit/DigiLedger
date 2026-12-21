<template>
  <view class="m-icon" :class="`sz-${size}`" aria-hidden="true">
    <image v-if="presetSrc" class="m-svg" :src="presetSrc" mode="aspectFit" />
    <MediaImage v-else-if="customUrl" :src="customUrl" mode="aspectFit" />
    <text v-else class="m-glyph">{{ fallbackText }}</text>
  </view>
</template>

<script setup lang="ts">
import { computed } from "vue";
import MediaImage from "@/components/MediaImage.vue";
import { findMembershipIconPreset, resolveMembershipIconImageUrl } from "@/utils/membershipIcons";

const props = withDefaults(
  defineProps<{
    icon?: string | null;
    iconUrl?: string | null;
    name?: string | null;
    size?: "sm" | "md" | "lg";
  }>(),
  { size: "md" },
);

const presetSrc = computed(() => findMembershipIconPreset(props.icon)?.src || "");
const customUrl = computed(() => resolveMembershipIconImageUrl(props.icon, props.iconUrl));
const fallbackText = computed(() => {
  const clean = (props.name || "").trim();
  return clean ? Array.from(clean)[0].toUpperCase() : "会";
});
</script>

<style scoped>
.m-icon {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  border: 1px solid rgba(23, 25, 21, 0.09);
  box-shadow: 0 1px 2px rgba(15, 16, 14, 0.04);
  overflow: hidden;
}
.m-svg {
  width: 100%;
  height: 100%;
  display: block;
}
.m-icon.sz-sm { width: 28px; height: 28px; padding: 3px; border-radius: 8px; }
.m-icon.sz-md { width: 38px; height: 38px; padding: 4px; border-radius: 11px; }
.m-icon.sz-lg { width: 48px; height: 48px; padding: 5px; border-radius: 14px; }
.m-glyph { font-weight: 800; line-height: 1; color: #2f332c; }
.sz-sm .m-glyph { font-size: 12px; }
.sz-md .m-glyph { font-size: 14px; }
.sz-lg .m-glyph { font-size: 18px; }
</style>
