<template>
  <view class="page settings-page">
    <AppHeader title="设置" subtitle="管理分类、品牌、标签和数据" />

    <view class="profile">
      <view class="avatar">DL</view>
      <view class="profile-copy">
        <text class="profile-title">DigiLedger 物品库</text>
        <text class="profile-meta">{{ currentLabel }} · {{ statusText }}</text>
      </view>
    </view>

    <text class="section">管理</text>
    <view class="manage-list">
      <view
        v-for="item in management"
        :key="item.key"
        class="setting card touch"
        role="button"
        tabindex="0"
        @click="openDictionary(item.key)"
        @keyup.enter="openDictionary(item.key)"
        @keyup.space="openDictionary(item.key)"
      >
        <image :src="item.icon" mode="aspectFit" aria-hidden="true" />
        <text class="setting-label">{{ item.label }}</text>
        <text class="count">{{ counts[item.key] || 0 }} {{ item.unit }}</text>
        <view class="chevron" aria-hidden="true" />
      </view>
      <view
        class="setting card touch"
        role="button"
        tabindex="0"
        @click="openRoutes"
        @keyup.enter="openRoutes"
        @keyup.space="openRoutes"
      >
        <image src="/static/icons/upgrade.svg" class="icon-dark" mode="aspectFit" aria-hidden="true" />
        <text class="setting-label">升级路线</text>
        <text class="count">只读查看</text>
        <view class="chevron" aria-hidden="true" />
      </view>
    </view>

    <text class="section">连接</text>
    <view
      class="setting card touch"
      role="button"
      tabindex="0"
      @click="serverExpanded = !serverExpanded"
      @keyup.enter="serverExpanded = !serverExpanded"
      @keyup.space="serverExpanded = !serverExpanded"
    >
      <image src="/static/icons/settings.svg" class="icon-dark" mode="aspectFit" aria-hidden="true" />
      <text class="setting-label">服务器与故障转移</text>
      <text class="count">{{ serverExpanded ? "收起" : "展开" }}</text>
      <view class="chevron" :class="{ open: serverExpanded }" aria-hidden="true" />
    </view>

    <view v-if="serverExpanded" class="card server">
      <view class="field">
        <text>主服务器地址</text>
        <input
          v-model="form.primaryUrl"
          placeholder="https://server.example.com/api"
        />
      </view>
      <view class="test-row">
        <button
          class="test"
          :loading="testing.primary"
          @click="test('primary')"
        >
          测试主节点
        </button>
        <text :class="nodeState.primary">{{ nodeText.primary }}</text>
      </view>
      <view class="field">
        <text>备用服务器地址</text>
        <input
          v-model="form.secondaryUrl"
          placeholder="https://backup.example.com/api"
        />
      </view>
      <view class="test-row">
        <button
          class="test"
          :loading="testing.secondary"
          @click="test('secondary')"
        >
          测试备用节点
        </button>
        <text :class="nodeState.secondary">{{ nodeText.secondary }}</text>
      </view>
      <view class="field">
        <text>首选节点</text>
        <picker
          :range="['主节点', '备用节点']"
          :value="form.preferred === 'primary' ? 0 : 1"
          @change="
            form.preferred =
              Number($event.detail.value) === 0 ? 'primary' : 'secondary'
          "
        >
          <view class="picker">{{
            form.preferred === "primary" ? "主节点" : "备用节点"
          }}</view>
        </picker>
      </view>
      <view class="switch-row">
        <text>自动故障转移</text>
        <switch
          :checked="form.autoFailover"
          color="#0f100e"
          @change="form.autoFailover = $event.detail.value"
        />
      </view>
      <view class="field">
        <text>连接超时（毫秒）</text>
        <input
          :value="timeoutInput"
          type="text"
          inputmode="numeric"
          maxlength="5"
          @input="onTimeoutInput"
        />
      </view>
      <button class="primary lime save-server" @click="save">
        保存服务器设置
      </button>
      <text class="policy">读取失败时自动切换；写入不会自动重试。</text>
    </view>

    <button class="primary signout" @click="signOut">退出登录</button>

    <BottomNav active="settings" />
  </view>
</template>
<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import AppHeader from "@/components/AppHeader.vue";
import BottomNav from "@/components/BottomNav.vue";
import {
  getServerProfile,
  saveServerProfile,
  type NodeName,
  type ServerProfile,
} from "@/services/server-profile";
import { testNode, mobileLogout } from "@/services/http";
import { api } from "@/services/api";
import { flattenTree } from "@/utils/dictionaries";

async function signOut() {
  try {
    await mobileLogout();
  } catch (error) {
    uni.showToast({ title: (error as Error).message, icon: "none" });
  }
}

const form = reactive<ServerProfile>(getServerProfile()),
  serverExpanded = ref(false),
  timeoutInput = ref(String(form.timeoutMs)),
  testing = reactive({ primary: false, secondary: false }),
  nodeState = reactive({ primary: "idle", secondary: "idle" }),
  nodeText = reactive({ primary: "未测试", secondary: "未测试" }),
  statusText = ref("已同步"),
  counts = reactive<Record<string, number>>({
    categories: 0,
    brands: 0,
    tags: 0,
  });

const management = [
  {
    key: "categories",
    label: "物品分类",
    unit: "个分类",
    icon: "/static/icons/folder.svg",
  },
  {
    key: "brands",
    label: "品牌管理",
    unit: "个品牌",
    icon: "/static/icons/tag.svg",
  },
  {
    key: "tags",
    label: "标签管理",
    unit: "个标签",
    icon: "/static/icons/tag.svg",
  },
];

const currentLabel = computed(() =>
  form.preferred === "primary" ? "主节点优先" : "备用节点优先",
);

async function test(node: NodeName) {
  syncTimeout();
  saveServerProfile(form);
  testing[node] = true;
  nodeText[node] = "连接中";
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

function save() {
  syncTimeout();
  Object.assign(form, saveServerProfile(form));
  timeoutInput.value = String(form.timeoutMs);
  statusText.value = "已保存";
  uni.showToast({ title: "设置已保存", icon: "success" });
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
  const [c, b, t] = await Promise.all([
    api.categories(),
    api.brands(),
    api.tags(),
  ]);
  counts.categories = flattenTree(c).length;
  counts.brands = b.length;
  counts.tags = flattenTree(t).length;
}

function openDictionary(key: string) {
  uni.navigateTo({ url: `/pages/settings/dictionary?type=${key}` });
}
function openRoutes() {
  uni.navigateTo({ url: "/pages/routes/index" });
}

onLoad(() => loadCounts().catch(() => {}));
onShow(() => {
  if (Object.values(counts).some(Boolean)) loadCounts().catch(() => {});
});
</script>
<style scoped>
.settings-page {
  background: var(--dl-bg);
}
.profile {
  min-height: 100px;
  border-radius: 28px;
  background: var(--dl-black);
  color: #ffffff;
  padding: 18px 20px;
  display: flex;
  align-items: center;
}
.avatar {
  width: 64px;
  height: 64px;
  flex: 0 0 64px;
  border-radius: 50%;
  background: var(--dl-lime);
  color: var(--dl-black);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 20px;
  font-weight: 700;
}
.profile-copy {
  min-width: 0;
  margin-left: 18px;
}
.profile-title,
.profile-meta {
  display: block;
}
.profile-title {
  font-size: 18px;
  font-weight: 700;
}
.profile-meta {
  margin-top: 6px;
  color: rgba(255, 255, 255, 0.62);
  font-size: 12px;
}
.section {
  display: block;
  margin: 22px 0 12px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.manage-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.setting {
  min-height: 60px;
  padding: 0 20px;
  border: 0;
  border-radius: 22px;
  background: var(--dl-card);
  box-shadow: var(--shadow-soft);
  justify-content: flex-start;
}
.setting image {
  width: 18px;
  height: 18px;
  flex: 0 0 18px;
  margin-right: 14px;
}
.setting image.icon-dark {
  filter: brightness(0);
}
.setting-label {
  color: var(--dl-text);
  font-size: 15px;
  font-weight: 600;
}
.count {
  margin-left: auto;
  color: var(--dl-muted);
  font-size: 13px;
}
.chevron {
  width: 7px;
  height: 7px;
  border-top: 1.5px solid var(--dl-muted);
  border-right: 1.5px solid var(--dl-muted);
  transform: rotate(45deg);
  margin-left: 10px;
  transition: transform var(--dur-short) var(--ease-out);
}
.chevron.open {
  transform: rotate(135deg);
}
.server {
  margin-top: 12px;
  padding: 20px;
  border: 0;
  border-radius: 24px;
  background: var(--dl-card);
  box-shadow: var(--shadow-card);
}
.field {
  margin-bottom: 14px;
}
.field > text {
  display: block;
  margin-bottom: 8px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.field input,
.picker {
  width: 100%;
  min-height: 48px;
  padding: 0 14px;
  border: 0;
  border-radius: 16px;
  background: var(--dl-bg);
  color: var(--dl-text);
  font-size: 14px;
}
.picker {
  display: flex;
  align-items: center;
}
.test-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: -4px 0 16px;
}
.test {
  width: 112px;
  min-height: 36px;
  height: 36px;
  margin: 0;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
}
.test-row text {
  min-height: 28px;
  max-width: 180px;
  padding: 0 10px;
  border-radius: 999px;
  background: var(--dl-bg);
  display: flex;
  align-items: center;
  color: var(--dl-muted);
  font-size: 11px;
}
.ok {
  background: var(--dl-accent-soft) !important;
  color: var(--dl-deep-accent) !important;
}
.bad {
  background: #fdecec !important;
  color: var(--dl-danger) !important;
}
.switch-row {
  min-height: 50px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--dl-text-secondary);
  font-size: 14px;
  font-weight: 500;
}
.save-server {
  width: 100%;
  min-height: 48px;
  margin-top: 10px;
  font-size: 14px;
}
.policy {
  display: block;
  margin-top: 10px;
  color: var(--dl-muted);
  font-size: 11px;
  text-align: center;
}
.signout {
  width: 100%;
  min-height: 52px;
  margin-top: 20px;
  background: var(--dl-card);
  color: var(--dl-danger);
  font-size: 15px;
  font-weight: 600;
  box-shadow: var(--shadow-soft);
}
</style>
