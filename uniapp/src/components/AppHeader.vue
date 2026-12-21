<template>
  <view class="header">
    <view class="header-copy">
      <text class="title">{{ title }}</text>
      <text v-if="subtitle" class="subtitle">{{ subtitle }}</text>
    </view>
    <slot />
  </view>
</template>
<script setup lang="ts">
defineProps<{ title: string; subtitle?: string }>();
</script>
<style scoped>
.header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}
.header-copy {
  min-width: 0;
  flex: 1;
}
.title,
.subtitle {
  display: block;
}
.title {
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 28px;
  line-height: 1.2;
  font-weight: 700;
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}
.subtitle {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  line-height: 1.45;
}
</style>
