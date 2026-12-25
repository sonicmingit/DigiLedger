<template>
  <!-- 10.5 服务地址子视图 -->
  <view v-if="subView === 'server'" class="page settings-page">
    <view class="top-bar">
      <view class="icon-circle touch" role="button" tabindex="0" aria-label="返回偏好与连接" @click="subView = 'main'">
        <view class="back-chevron" />
      </view>
      <text class="top-title">服务地址</text>
      <view class="top-spacer" />
    </view>

    <view class="tip-banner">
      <text>只在本机保存服务地址。</text>
    </view>

    <view class="kv-row">
      <text class="kv-label">主服务</text>
      <input
        v-model="form.primaryUrl"
        class="kv-input"
        placeholder="https://ledger.example.com/api"
      />
    </view>

    <view class="kv-row">
      <text class="kv-label">备用服务</text>
      <input
        v-model="form.secondaryUrl"
        class="kv-input"
        placeholder="https://backup.example.com/api"
      />
    </view>

    <picker
      :range="['主服务', '备用服务']"
      :value="form.preferred === 'primary' ? 0 : 1"
      @change="form.preferred = Number($event.detail.value) === 0 ? 'primary' : 'secondary'"
    >
      <view class="kv-row touch">
        <text class="kv-label">当前连接</text>
        <view class="row-right">
          <text class="kv-value">{{ form.preferred === "primary" ? "主服务" : "备用服务" }}</text>
          <view class="chevron-right" />
        </view>
      </view>
    </picker>

    <view class="kv-row">
      <text class="kv-label">切换方式</text>
      <view class="row-right">
        <text class="switch-hint">{{ form.autoFailover ? "主服务不可用时切换" : "仅使用首选节点" }}</text>
        <switch
          :checked="form.autoFailover"
          color="#171915"
          @change="form.autoFailover = $event.detail.value"
        />
      </view>
    </view>

    <view class="kv-row">
      <text class="kv-label">连接超时（毫秒）</text>
      <input
        :value="timeoutInput"
        class="kv-input"
        type="text"
        inputmode="numeric"
        maxlength="5"
        @input="onTimeoutInput"
      />
    </view>

    <view class="test-status-row">
      <view class="status-chip" :class="nodeState.primary" @click="test('primary')">
        <text>主节点：{{ nodeText.primary }}</text>
      </view>
      <view class="status-chip" :class="nodeState.secondary" @click="test('secondary')">
        <text>备用节点：{{ nodeText.secondary }}</text>
      </view>
    </view>

    <view class="bottom-bar">
      <button class="primary full-btn" :loading="testing.primary || testing.secondary" @click="saveAndTest">
        保存并测试连接
      </button>
    </view>
  </view>

  <!-- 01.6 偏好与连接主视图 -->
  <view v-else class="page settings-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/assets/home" />
      <text class="top-title">偏好与连接</text>
      <view class="top-spacer" />
    </view>

    <view class="brand-row">
      <image class="brand-icon" src="/static/app-icon.png" mode="aspectFit" />
      <view class="brand-copy">
        <text class="brand-name">DigiLedger</text>
        <text class="brand-meta">个人账本 · {{ currentLabel }}</text>
      </view>
    </view>

    <text class="section-heading">常用设置</text>

    <view class="kv-row touch" role="button" tabindex="0" @click="subView = 'server'">
      <text class="kv-label">服务地址</text>
      <view class="row-right">
        <text class="kv-value">主备切换</text>
        <view class="chevron-right" />
      </view>
    </view>

    <view class="kv-row touch" role="button" tabindex="0" @click="toggleDefaultView">
      <text class="kv-label">默认视图</text>
      <view class="row-right">
        <text class="kv-value">{{ defaultView === "gallery" ? "画廊" : "清单" }}</text>
        <view class="chevron-right" />
      </view>
    </view>

    <view class="kv-row touch" role="button" tabindex="0" @click="openWishlist">
      <text class="kv-label">心愿单</text>
      <view class="row-right">
        <text class="kv-value">{{ counts.wishlist || 0 }} 个计划中</text>
        <view class="chevron-right" />
      </view>
    </view>

    <view
      v-for="item in management"
      :key="item.key"
      class="kv-row touch"
      role="button"
      tabindex="0"
      @click="openDictionary(item.key)"
    >
      <text class="kv-label">{{ item.label }}</text>
      <view class="row-right">
        <text class="kv-value">{{ counts[item.key] || 0 }} {{ item.unit }}</text>
        <view class="chevron-right" />
      </view>
    </view>

    <text class="footnote">平台和外部搜图服务可在电脑端管理。</text>

    <view class="bottom-bar">
      <button class="primary white full-btn danger-btn" @click="signOut">退出登录</button>
    </view>

    <DlConfirmModal
      :visible="logoutOpen"
      title="退出登录"
      message="退出后需重新输入密码登录。"
      tone="danger"
      confirm-text="确认退出"
      :loading="loggingOut"
      @cancel="logoutOpen = false"
      @confirm="confirmSignOut"
    />
  </view>
</template>
<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import DlConfirmModal from "@/components/DlConfirmModal.vue";
import {
  getServerProfile,
  saveServerProfile,
  type NodeName,
  type ServerProfile,
} from "@/services/server-profile";
import { testNode, mobileLogout } from "@/services/http";
import { api } from "@/services/api";
import { flattenTree } from "@/utils/dictionaries";

const VIEW_PREF_KEY = "__dl_default_view__";
const subView = ref<"main" | "server">("main");
const defaultView = ref<"list" | "gallery">(
  String(uni.getStorageSync(VIEW_PREF_KEY) || "list") === "gallery" ? "gallery" : "list",
);

const form = reactive<ServerProfile>(getServerProfile()),
  timeoutInput = ref(String(form.timeoutMs)),
  testing = reactive({ primary: false, secondary: false }),
  nodeState = reactive({ primary: "idle", secondary: "idle" }),
  nodeText = reactive({ primary: "点击测试", secondary: "点击测试" }),
  counts = reactive<Record<string, number>>({
    categories: 0,
    brands: 0,
    tags: 0,
    wishlist: 0,
  });

const management = [
  { key: "categories", label: "物品分类", unit: "个分类" },
  { key: "brands", label: "品牌管理", unit: "个品牌" },
  { key: "tags", label: "标签管理", unit: "个标签" },
];

const currentLabel = computed(() =>
  form.preferred === "primary" ? "已连接主服务" : "已连接备用服务",
);

function toggleDefaultView() {
  defaultView.value = defaultView.value === "gallery" ? "list" : "gallery";
  uni.setStorageSync(VIEW_PREF_KEY, defaultView.value);
  uni.showToast({
    title: `默认视图已切换为${defaultView.value === "gallery" ? "画廊" : "清单"}`,
    icon: "none",
  });
}

const logoutOpen = ref(false),
  loggingOut = ref(false);

function signOut() {
  logoutOpen.value = true;
}

async function confirmSignOut() {
  loggingOut.value = true;
  try {
    await mobileLogout();
    logoutOpen.value = false;
  } catch (error) {
    uni.showToast({ title: (error as Error).message, icon: "none" });
  } finally {
    loggingOut.value = false;
  }
}

async function test(node: NodeName) {
  syncTimeout();
  saveServerProfile(form);
  testing[node] = true;
  nodeText[node] = "连接中…";
  try {
    await testNode(node);
    nodeState[node] = "ok";
    nodeText[node] = "连接正常";
  } catch (e) {
    nodeState[node] = "bad";
    nodeText[node] = (e as Error).message;
  } finally {
    testing[node] = false;
  }
}

async function saveAndTest() {
  syncTimeout();
  Object.assign(form, saveServerProfile(form));
  timeoutInput.value = String(form.timeoutMs);
  await test(form.preferred);
  if (nodeState[form.preferred] === "ok") {
    uni.showToast({ title: "已保存并连通", icon: "success" });
  }
}

function onTimeoutInput(event: any) {
  timeoutInput.value = String(event.detail?.value ?? "")
    .replace(/\D/g, "")
    .slice(0, 5);
  return timeoutInput.value;
}
function syncTimeout() {
  form.timeoutMs = Number(timeoutInput.value) || 12000;
}

async function loadCounts() {
  const [c, b, t, w] = await Promise.all([
    api.categories(),
    api.brands(),
    api.tags(),
    api.wishlist().catch(() => []),
  ]);
  counts.categories = flattenTree(c).length;
  counts.brands = b.length;
  counts.tags = flattenTree(t).length;
  counts.wishlist = w.filter((item) => item.status !== "已购买").length;
}

function openWishlist() {
  uni.navigateTo({ url: "/pages/wishlist/index" });
}

function openDictionary(key: string) {
  uni.navigateTo({ url: `/pages/settings/dictionary?type=${key}` });
}

onLoad(() => loadCounts().catch(() => {}));
onShow(() => {
  if (Object.values(counts).some(Boolean)) loadCounts().catch(() => {});
});
</script>
<style scoped>
.settings-page {
  background: var(--dl-bg);
  padding-bottom: calc(116px + env(safe-area-inset-bottom));
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 22px;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.back-chevron {
  width: 9px;
  height: 9px;
  margin-left: 3px;
  border-bottom: 1.8px solid var(--dl-ink);
  border-left: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
.brand-row {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 30px;
}
.brand-icon {
  width: 60px;
  height: 60px;
  flex: 0 0 60px;
  border-radius: 50%;
  background: var(--dl-white);
  box-shadow: var(--shadow-soft);
}
.brand-name,
.brand-meta {
  display: block;
}
.brand-name {
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 24px;
  font-weight: 700;
}
.brand-meta {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.section-heading {
  display: block;
  margin-bottom: 8px;
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.row-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.switch-hint {
  color: var(--dl-ink);
  font-size: 13px;
  font-weight: 600;
}
.kv-input {
  flex: 1;
  min-width: 0;
  height: 48px;
  text-align: right;
  font-size: 14px;
  font-weight: 600;
  color: var(--dl-ink);
}
.tip-banner {
  margin-bottom: 14px;
  padding: 18px 20px;
  border-radius: 20px;
  background: var(--dl-accent-soft);
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 600;
}
.test-status-row {
  margin-top: 18px;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.status-chip {
  padding: 8px 14px;
  border-radius: 999px;
  background: var(--dl-white);
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 600;
}
.status-chip.ok {
  background: var(--dl-accent-soft);
  color: var(--dl-deep-accent);
}
.status-chip.bad {
  background: #fdecec;
  color: var(--dl-danger);
}
.footnote {
  display: block;
  margin-top: 22px;
  color: var(--dl-muted);
  font-size: 13px;
  line-height: 1.5;
}
.bottom-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  padding: 14px 20px calc(18px + env(safe-area-inset-bottom));
  background: var(--dl-bg);
  transform: translateX(-50%);
}
.full-btn {
  width: 100%;
}
.danger-btn {
  color: var(--dl-danger);
}
</style>
