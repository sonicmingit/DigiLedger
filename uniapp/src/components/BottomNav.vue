<template>
  <view class="nav-shell" role="navigation" aria-label="主要导航">
    <view
      v-for="item in items"
      :key="item.key"
      class="nav-item"
      :class="[item.key, { active: active === item.key }]"
      role="button"
      tabindex="0"
      :aria-current="active === item.key ? 'page' : undefined"
      @click="go(item.path)"
      @keyup.enter="go(item.path)"
      @keyup.space="go(item.path)"
    >
      <image
        class="nav-icon"
        :src="item.icon"
        mode="aspectFit"
        aria-hidden="true"
      />
      <text>{{ item.label }}</text>
    </view>
  </view>
</template>
<script setup lang="ts">
defineProps<{
  active: "assets" | "wishlist" | "statistics" | "settings";
}>();
const items = [
  {
    key: "assets",
    label: "物品",
    path: "/pages/assets/home",
    icon: "/static/icons/box.svg",
  },
  {
    key: "wishlist",
    label: "心愿",
    path: "/pages/wishlist/index",
    icon: "/static/icons/heart.svg",
  },
  {
    key: "statistics",
    label: "统计",
    path: "/pages/statistics/index",
    icon: "/static/icons/stats.svg",
  },
  {
    key: "settings",
    label: "设置",
    path: "/pages/settings/index",
    icon: "/static/icons/settings.svg",
  },
];
function go(path: string) {
  const pages = getCurrentPages();
  if (pages[pages.length - 1]?.route === path.slice(1)) return;
  uni.reLaunch({ url: path });
}
</script>
<style scoped>
.nav-shell {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  right: auto;
  width: calc(100% - 32px);
  max-width: var(--app-control-max);
  bottom: calc(16px + env(safe-area-inset-bottom));
  height: 68px;
  padding: 6px;
  box-sizing: border-box;
  border: 0;
  border-radius: 999px;
  background: var(--dl-black);
  box-shadow: 0 12px 32px rgba(15, 16, 14, 0.18);
  display: flex;
  align-items: center;
  justify-content: space-between;
  transform: translateX(-50%);
}
.nav-item {
  min-width: 0;
  flex: 1;
  height: 56px;
  border-radius: 999px;
  color: rgba(255, 255, 255, 0.9);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  font-size: 11px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
  -webkit-tap-highlight-color: transparent;
  transition:
    transform var(--dur-micro) var(--ease-out),
    background-color var(--dur-short) var(--ease-out),
    color var(--dur-short) var(--ease-out);
}
.nav-item.active {
  background: var(--dl-lime);
  color: var(--dl-black);
  font-weight: 700;
}
.nav-item:active {
  transform: scale(0.96);
}
.nav-item:focus-visible {
  outline: 2px solid var(--dl-lime);
  outline-offset: 2px;
}
.nav-icon {
  width: 18px;
  height: 18px;
  filter: brightness(0) invert(1);
  transition: filter var(--dur-short) var(--ease-out);
}
.nav-item.active .nav-icon {
  filter: brightness(0);
}
@media (hover: hover) and (pointer: fine) {
  .nav-item:not(.active):hover {
    background: rgba(255, 255, 255, 0.1);
  }
}
@media (prefers-reduced-motion: reduce) {
  .nav-item:active,
  .nav-icon {
    transform: none;
    transition: none;
  }
}
</style>
