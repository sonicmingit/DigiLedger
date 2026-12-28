<template>
  <view class="page-flush quick-add-page">
    <view class="hero">
      <view class="top-bar">
        <PageBackButton fallback="/pages/assets/home" />
        <text class="top-title">新增记录</text>
        <view class="top-spacer" />
      </view>

      <text class="hero-question">想记点什么?</text>

      <view
        class="featured-action touch"
        role="button"
        tabindex="0"
        @click="go('/pages/assets/editor')"
      >
        <view class="featured-copy">
          <text class="featured-title">新物品</text>
          <text class="featured-sub">主购信息与物品档案</text>
          <view class="arrow-circle">
            <text>→</text>
          </view>
        </view>
        <view class="featured-badge">
          <image src="/static/icons/nav-assets-active.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>
    </view>

    <view class="sheet-surface action-sheet">
      <view
        v-for="item in actions"
        :key="item.title"
        class="action-row touch"
        role="button"
        tabindex="0"
        @click="go(item.path)"
      >
        <view class="action-icon-box">
          <image :src="item.icon" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="action-copy">
          <text class="action-title">{{ item.title }}</text>
          <text class="action-sub">{{ item.sub }}</text>
        </view>
        <view class="chevron-right" aria-hidden="true" />
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import PageBackButton from "@/components/PageBackButton.vue";

const actions = [
  {
    title: "新建数字会员",
    sub: "买断 / 周期 / 单次 / 充值",
    icon: "/static/icons/nav-memberships.svg",
    path: "/pages/memberships/editor",
  },
  {
    title: "会员续费 / 充值",
    sub: "选择已有会员快速记续费或额度",
    icon: "/static/icons/nav-memberships.svg",
    path: "/pages/memberships/index?intent=record",
  },
  {
    title: "添加心愿",
    sub: "记录目标价与关注渠道",
    icon: "/static/icons/nav-wishlist.svg",
    path: "/pages/wishlist/editor",
  },
  {
    title: "升级路线",
    sub: "查看设备代际演进脉络",
    icon: "/static/icons/nav-routes.svg",
    path: "/pages/routes/index",
  },
  {
    title: "为已有物品记一笔",
    sub: "选择物品添加配件或服务",
    icon: "/static/icons/nav-assets.svg",
    path: "/pages/assets/search?intent=purchase",
  },
  {
    title: "记录出售",
    sub: "选择在用或闲置物品登记出售",
    icon: "/static/icons/nav-stats.svg",
    path: "/pages/assets/search?intent=sale",
  },
];

function go(url: string) {
  uni.navigateTo({ url });
}
</script>

<style scoped>
.quick-add-page {
  background: var(--dl-accent-soft);
}
.hero {
  background: var(--dl-accent-soft);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 12px) 20px 36px;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.hero-question {
  display: block;
  margin-top: 24px;
  color: var(--dl-ink);
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.featured-action {
  margin-top: 26px;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.featured-copy {
  flex: 1;
  min-width: 0;
}
.featured-title,
.featured-sub {
  display: block;
}
.featured-title {
  color: var(--dl-ink);
  font-size: 22px;
  font-weight: 700;
}
.featured-sub {
  margin-top: 6px;
  color: var(--dl-text-secondary);
  font-size: 14px;
}
.arrow-circle {
  margin-top: 20px;
  width: 46px;
  height: 46px;
  border-radius: 50%;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-size: 20px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--shadow-soft);
}
.featured-badge {
  width: 112px;
  height: 112px;
  border-radius: 32px;
  background: rgba(255, 255, 255, 0.58);
  display: flex;
  align-items: center;
  justify-content: center;
}
.featured-badge image {
  width: 56px;
  height: 56px;
}
.action-sheet {
  margin-top: -12px;
  padding-bottom: calc(36px + env(safe-area-inset-bottom));
}
.action-row {
  min-height: 76px;
  padding: 10px 0;
  justify-content: flex-start;
  gap: 16px;
}
.action-icon-box {
  width: 54px;
  height: 54px;
  flex: 0 0 54px;
  border-radius: 16px;
  background: var(--dl-accent-soft);
  display: flex;
  align-items: center;
  justify-content: center;
}
.action-icon-box image {
  width: 24px;
  height: 24px;
  filter: brightness(0);
}
.action-copy {
  flex: 1;
  min-width: 0;
}
.action-title,
.action-sub {
  display: block;
}
.action-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.action-sub {
  margin-top: 3px;
  color: var(--dl-muted);
  font-size: 12px;
}
</style>
