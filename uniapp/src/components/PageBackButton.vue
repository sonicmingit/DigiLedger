<template>
  <view
    class="page-back touch"
    :class="{ ghost }"
    role="button"
    tabindex="0"
    aria-label="返回上一级"
    @click="goBack"
    @keyup.enter="goBack"
    @keyup.space="goBack"
  >
    <view class="page-back__chevron" aria-hidden="true" />
  </view>
</template>

<script setup lang="ts">
import { returnToPreviousPage } from "@/utils/navigation";

const props = withDefaults(
  defineProps<{ fallback?: string; ghost?: boolean }>(),
  { fallback: "/pages/assets/home", ghost: false },
);

function goBack() {
  returnToPreviousPage(props.fallback);
}
</script>

<style scoped>
.page-back {
  width: 44px;
  min-width: 44px;
  height: 44px;
  min-height: 44px;
  flex: 0 0 44px;
  border: 0;
  border-radius: 50%;
  background: var(--dl-white);
  box-shadow: var(--shadow-soft);
}
.page-back.ghost {
  background: transparent;
  box-shadow: none;
}
.page-back__chevron {
  width: 9px;
  height: 9px;
  margin-left: 3px;
  border-bottom: 1.8px solid var(--dl-ink);
  border-left: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
</style>
