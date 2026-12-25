<template>
  <view class="nav-dock" role="navigation" aria-label="主要导航">
    <view class="nav-inner">
      <view
        v-for="item in items"
        :key="item.key"
        class="nav-slot"
        :class="{ active: active === item.key, center: item.key === 'add' }"
        role="button"
        tabindex="0"
        :aria-label="item.label"
        :aria-current="active === item.key ? 'page' : undefined"
        @click="handleTap(item)"
        @keyup.enter="handleTap(item)"
        @keyup.space="handleTap(item)"
      >
        <view v-if="item.key === 'add'" class="center-btn">
          <image class="center-icon" :src="item.icon" mode="aspectFit" aria-hidden="true" />
        </view>
        <template v-else>
          <image
            class="nav-icon"
            :src="active === item.key ? item.activeIcon : item.icon"
            mode="aspectFit"
            aria-hidden="true"
          />
          <text class="nav-label">{{ item.label }}</text>
        </template>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
defineProps<{
  active: "assets" | "memberships" | "routes" | "statistics";
}>();

const items = [
  {
    key: "assets",
    label: "物品",
    path: "/pages/assets/home",
    icon: "/static/icons/nav-assets.svg",
    activeIcon: "/static/icons/nav-assets-active.svg",
  },
  {
    key: "memberships",
    label: "数字会员",
    path: "/pages/memberships/index",
    icon: "/static/icons/nav-memberships.svg",
    activeIcon: "/static/icons/nav-memberships-active.svg",
  },
  {
    key: "add",
    label: "新增记录",
    path: "/pages/quick-add/index",
    icon: "/static/icons/nav-add.svg",
    activeIcon: "/static/icons/nav-add.svg",
  },
  {
    key: "routes",
    label: "路线",
    path: "/pages/routes/index",
    icon: "/static/icons/nav-routes.svg",
    activeIcon: "/static/icons/nav-routes-active.svg",
  },
  {
    key: "statistics",
    label: "统计",
    path: "/pages/statistics/index",
    icon: "/static/icons/nav-stats.svg",
    activeIcon: "/static/icons/nav-stats-active.svg",
  },
] as const;

function handleTap(item: (typeof items)[number]) {
  if (item.key === "add") {
    uni.navigateTo({ url: item.path });
    return;
  }
  const pages = getCurrentPages();
  if (pages[pages.length - 1]?.route === item.path.slice(1)) return;
  uni.reLaunch({ url: item.path });
}
</script>
<style scoped>
.nav-dock {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  background: var(--dl-nav-bg);
  padding-bottom: env(safe-area-inset-bottom);
  transform: translateX(-50%);
}
.nav-inner {
  height: 70px;
  padding: 0 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.nav-slot {
  min-width: 0;
  flex: 1;
  height: 66px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: rgba(255, 255, 255, 0.72);
  -webkit-tap-highlight-color: transparent;
  transition: transform var(--dur-short) var(--ease-out);
}
.nav-slot:active {
  transform: scale(0.95);
}
.nav-icon {
  width: 24px;
  height: 24px;
}
.nav-label {
  font-size: 11px;
  font-weight: 500;
  line-height: 1;
  white-space: nowrap;
}
.nav-slot.active {
  color: var(--dl-lime);
}
.nav-slot.active .nav-label {
  font-weight: 700;
}
.center-btn {
  width: 48px;
  height: 48px;
  border-radius: 16px;
  background: var(--dl-lime);
  display: flex;
  align-items: center;
  justify-content: center;
}
.center-icon {
  width: 24px;
  height: 24px;
}

/* 小米 18 Fold 外屏（宽短 √2:1）微收紧底栏高度 */
@media (max-height: 700px) and (max-width: 579px) {
  .nav-inner {
    height: 62px;
  }
  .nav-slot {
    height: 58px;
  }
  .center-btn {
    width: 44px;
    height: 44px;
    border-radius: 14px;
  }
}

/* 小米 18 Fold 展开内屏（>=580dp）：居中悬浮深色胶囊 Dock，不强行拉满宽屏 */
@media (min-width: 580px) {
  .nav-dock {
    width: calc(100% - 48px);
    max-width: var(--app-dock-max, 460px);
    bottom: calc(14px + env(safe-area-inset-bottom));
    padding-bottom: 0;
    border-radius: 26px;
    box-shadow: 0 12px 32px rgba(15, 16, 14, 0.24);
  }
  .nav-inner {
    height: 68px;
    padding: 0 16px;
  }
}
</style>
