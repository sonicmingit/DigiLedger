<template>
  <view class="dial" :style="{ width: `${size}px`, height: `${size}px` }">
    <svg
      class="dial-svg"
      :viewBox="`0 0 ${size} ${size}`"
      aria-hidden="true"
    >
      <line
        v-for="tick in ticks"
        :key="tick.i"
        :x1="tick.x1"
        :y1="tick.y1"
        :x2="tick.x2"
        :y2="tick.y2"
        :stroke="strokeColor"
        :stroke-width="tick.major ? 1.5 : 1"
        stroke-linecap="round"
        :opacity="tick.major ? 0.55 : 0.3"
      />
    </svg>
    <view class="dial-inner">
      <slot />
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    size?: number;
    tone?: "lime" | "light";
  }>(),
  { size: 224, tone: "light" },
);

const strokeColor = computed(() =>
  props.tone === "lime" ? "#3d5f0b" : "#8a9085",
);

const ticks = computed(() => {
  const count = 60;
  const cx = props.size / 2;
  const cy = props.size / 2;
  const outer = props.size / 2 - 4;
  return Array.from({ length: count }, (_, i) => {
    const angle = (i / count) * Math.PI * 2 - Math.PI / 2;
    const major = i % 5 === 0;
    const inner = outer - (major ? 12 : 6);
    return {
      i,
      major,
      x1: cx + Math.cos(angle) * inner,
      y1: cy + Math.sin(angle) * inner,
      x2: cx + Math.cos(angle) * outer,
      y2: cy + Math.sin(angle) * outer,
    };
  });
});
</script>

<style scoped>
.dial {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
}
.dial-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
.dial-inner {
  position: relative;
  z-index: 1;
  width: 72%;
  height: 72%;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
