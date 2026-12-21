<template>
  <view
    class="page-back touch"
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

const props = withDefaults(defineProps<{ fallback?: string }>(), {
  fallback: "/pages/assets/home",
});

function goBack() {
  returnToPreviousPage(props.fallback);
}
</script>

<style scoped>
.page-back {
  width: 36px;
  min-width: 36px;
  min-height: 36px;
  height: 36px;
  flex: 0 0 36px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  box-shadow: none;
  margin-left: -8px;
}

.page-back__chevron {
  width: 10px;
  height: 10px;
  margin-left: 4px;
  border-bottom: 2px solid var(--dl-text);
  border-left: 2px solid var(--dl-text);
  transform: rotate(45deg);
}
</style>



