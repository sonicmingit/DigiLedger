<template>
  <view class="page-flush login-page">
    <view class="login-hero">
      <image class="login-logo" src="/static/app-icon.png" mode="aspectFit" />
      <view class="hero-row">
        <view class="brand-copy">
          <text class="brand-name">DigiLedger</text>
          <text class="brand-sub">数字账本</text>
        </view>
        <view class="hero-mark">
          <image src="/static/icons/nav-assets-active.svg" mode="aspectFit" aria-hidden="true" />
        </view>
      </view>
    </view>

    <view class="sheet-surface login-sheet">
      <text class="sheet-heading">登录账本</text>

      <input
        v-model="password"
        class="login-input"
        password
        placeholder="输入访问密码"
        :maxlength="-1"
        :disabled="busy"
        @confirm="submit"
      />

      <view class="remember-row touch" role="switch" :aria-checked="rememberPassword" @click="toggleRemember">
        <view class="remember-check" :class="{ checked: rememberPassword }">
          <text v-if="rememberPassword" class="remember-tick">✓</text>
        </view>
        <text class="remember-label">记住密码并自动登录</text>
      </view>

      <text v-if="message" class="login-error">{{ message }}</text>

      <button class="primary login-submit" :loading="busy" :disabled="busy" @click="submit">
        登录
      </button>

      <view class="server-toggle kv-row touch" role="button" tabindex="0" @click="showServer = !showServer">
        <text class="kv-label">主服务</text>
        <view class="server-status">
          <text class="kv-value">{{ serverStatusLabel }}</text>
          <view class="chevron-right" />
        </view>
      </view>

      <view v-if="showServer" class="server-editor">
        <text class="server-tip">只在本机保存服务地址。</text>
        <input
          v-model="server"
          class="login-input"
          placeholder="https://server.example.com/api"
          :disabled="busy"
        />
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { Capacitor } from "@capacitor/core";
import { onLoad } from "@dcloudio/uni-app";
import { apiRequest, type LoginStatus } from "@/services/http";
import { getServerProfile, nodeUrl, saveServerProfile } from "@/services/server-profile";

const SAVED_LOGIN_KEY = "__dl_saved_login__";
const MANUAL_LOGOUT_KEY = "__dl_manual_logout__";

function loadSavedLogin(): { remember: boolean; password: string } {
  try {
    const raw = uni.getStorageSync(SAVED_LOGIN_KEY);
    if (raw && typeof raw === "object") {
      return {
        remember: raw.remember !== false,
        password: typeof raw.password === "string" ? raw.password : "",
      };
    }
  } catch (_) {}
  return { remember: true, password: "" };
}

function persistSavedLogin(remember: boolean, pwd: string) {
  try {
    if (remember && pwd) {
      uni.setStorageSync(SAVED_LOGIN_KEY, { remember: true, password: pwd });
    } else {
      uni.removeStorageSync(SAVED_LOGIN_KEY);
    }
  } catch (_) {}
}

const savedLogin = loadSavedLogin();
const profile = getServerProfile();
const server = ref(nodeUrl(profile, profile.preferred)),
  password = ref(savedLogin.remember ? savedLogin.password : ""),
  rememberPassword = ref(savedLogin.remember),
  message = ref(""),
  busy = ref(false),
  showServer = ref(Capacitor.isNativePlatform() && !/^https?:\/\//i.test(server.value.trim())),
  connected = ref(false);

const serverStatusLabel = computed(() =>
  connected.value ? "已连接" : server.value ? "点击配置" : "未设置",
);

function toggleRemember() {
  if (busy.value) return;
  rememberPassword.value = !rememberPassword.value;
  if (!rememberPassword.value) {
    persistSavedLogin(false, "");
  }
}

onLoad(async () => {
  if (Capacitor.isNativePlatform() && !/^https?:\/\//i.test(server.value.trim())) return;
  busy.value = true;
  const manualLogout = Boolean(uni.getStorageSync(MANUAL_LOGOUT_KEY));
  try {
    const status = await apiRequest<LoginStatus>("/auth/status", { allowFailover: false });
    connected.value = true;
    if (status.authenticated) {
      uni.removeStorageSync(MANUAL_LOGOUT_KEY);
      uni.reLaunch({ url: "/pages/assets/home" });
      return;
    }
    if (!status.configured) {
      message.value = "请先在服务器配置 DL_AUTH_PASSWORD 后重启服务";
      return;
    }
    if (!manualLogout && rememberPassword.value && password.value) {
      await apiRequest("/auth/login", { method: "POST", data: { password: password.value } });
      persistSavedLogin(true, password.value);
      uni.reLaunch({ url: "/pages/assets/home" });
    }
  } catch (error) {
    message.value = (error as Error).message;
  } finally {
    busy.value = false;
  }
});

async function submit() {
  if (busy.value) return;
  if (!server.value.trim() || !password.value) {
    message.value = "请填写服务器地址和密码";
    showServer.value = !server.value.trim();
    return;
  }
  if (Capacitor.isNativePlatform() && !/^https?:\/\//i.test(server.value.trim())) {
    message.value = "APK 请填写完整服务器地址，例如 https://ledger.example.com/api";
    showServer.value = true;
    return;
  }
  busy.value = true;
  message.value = "";
  try {
    const updated = getServerProfile();
    if (updated.preferred === "primary") updated.primaryUrl = server.value;
    else updated.secondaryUrl = server.value;
    saveServerProfile(updated);
    const status = await apiRequest<LoginStatus>("/auth/status", { allowFailover: false });
    connected.value = true;
    if (!status.configured) throw new Error("请先在服务器配置 DL_AUTH_PASSWORD 后重启服务");
    await apiRequest("/auth/login", { method: "POST", data: { password: password.value } });
    uni.removeStorageSync(MANUAL_LOGOUT_KEY);
    persistSavedLogin(rememberPassword.value, password.value);
    if (!rememberPassword.value) password.value = "";
    uni.reLaunch({ url: "/pages/assets/home" });
  } catch (error) {
    message.value = (error as Error).message;
  } finally {
    busy.value = false;
  }
}
</script>
<style scoped>
.login-page {
  background: var(--dl-lime);
}
.login-hero {
  background: var(--dl-lime);
  padding: calc(max(var(--status-bar-height, 0px), 16px) + 36px) 24px 42px;
}
.login-logo {
  width: 58px;
  height: 58px;
  border-radius: 50%;
  background: var(--dl-white);
  box-shadow: var(--shadow-soft);
}
.hero-row {
  margin-top: 32px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}
.brand-name,
.brand-sub {
  display: block;
  color: var(--dl-ink);
}
.brand-name {
  font-family: var(--font-num);
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: 1.1;
}
.brand-sub {
  margin-top: 8px;
  font-size: 20px;
  font-weight: 700;
}
.hero-mark {
  width: 92px;
  height: 92px;
  border-radius: 28px;
  background: rgba(23, 25, 21, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
}
.hero-mark image {
  width: 48px;
  height: 48px;
  filter: brightness(0);
}
.login-sheet {
  margin-top: -8px;
  padding: 32px 24px calc(32px + env(safe-area-inset-bottom));
}
.sheet-heading {
  display: block;
  color: var(--dl-ink);
  font-size: 22px;
  font-weight: 700;
  margin-bottom: 24px;
}
.login-input {
  width: 100%;
  height: 56px;
  padding: 0 20px;
  border: 0;
  border-radius: 18px;
  background: var(--dl-bg);
  color: var(--dl-ink);
  font-size: 16px;
}
.remember-row {
  margin-top: 16px;
  display: flex;
  align-items: center;
  gap: 10px;
}
.remember-check {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  border: 1.5px solid #c5cabf;
  background: var(--dl-white);
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 20px;
}
.remember-check.checked {
  background: var(--dl-ink);
  border-color: var(--dl-ink);
}
.remember-tick {
  color: var(--dl-lime);
  font-size: 13px;
  font-weight: 700;
  line-height: 1;
}
.remember-label {
  color: var(--dl-text-secondary);
  font-size: 14px;
  font-weight: 500;
}
.login-error {
  display: block;
  margin-top: 12px;
  color: var(--dl-danger);
  font-size: 13px;
  line-height: 1.5;
}
.login-submit {
  width: 100%;
  margin-top: 24px;
}
.server-toggle {
  margin-top: 32px;
}
.server-status {
  display: flex;
  align-items: center;
  gap: 8px;
}
.server-editor {
  margin-top: 14px;
}
.server-tip {
  display: block;
  margin-bottom: 10px;
  color: var(--dl-muted);
  font-size: 12px;
}
</style>
