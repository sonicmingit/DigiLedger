<template>
  <view
    class="m-icon"
    :class="`sz-${size}`"
    :style="badgeStyle"
    aria-hidden="true"
  >
    <MediaImage v-if="customUrl" :src="customUrl" mode="aspectFit" />
    <text v-else class="m-glyph" :style="textStyle">{{ glyphText }}</text>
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

const preset = computed(() => findMembershipIconPreset(props.icon));
const customUrl = computed(() => resolveMembershipIconImageUrl(props.icon, props.iconUrl));
const glyphText = computed(() => {
  if (preset.value) return preset.value.glyph;
  const clean = (props.name || "").trim();
  return clean ? Array.from(clean)[0].toUpperCase() : "会";
});
const badgeStyle = computed(() =>
  preset.value
    ? { backgroundColor: preset.value.bg, borderColor: "transparent" }
    : {},
);
const textStyle = computed(() =>
  preset.value ? { color: preset.value.fg } : {},
);
</script>

<style scoped>
.m-icon {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: #f1f3ee;
  border: 1px solid rgba(23, 25, 21, 0.08);
  overflow: hidden;
}
.m-icon.sz-sm { width: 28px; height: 28px; border-radius: 8px; }
.m-icon.sz-md { width: 38px; height: 38px; border-radius: 11px; }
.m-icon.sz-lg { width: 48px; height: 48px; border-radius: 14px; }
.m-glyph { font-weight: 800; line-height: 1; color: #2f332c; }
.sz-sm .m-glyph { font-size: 12px; }
.sz-md .m-glyph { font-size: 14px; }
.sz-lg .m-glyph { font-size: 18px; }
</style>
