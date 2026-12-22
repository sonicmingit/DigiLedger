<template>
  <view class="page m-detail-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/memberships/index" />
      <text class="top-title">{{ detail?.name || "会员详情" }}</text>
      <view class="top-right-btn touch" role="button" @click="goEdit">
        <text>编辑</text>
      </view>
    </view>

    <view v-if="loading" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>

    <template v-else-if="detail">
      <view class="hero-card">
        <view class="hero-top">
          <MembershipIconBadge :icon="detail.icon" :icon-url="detail.iconUrl" :name="detail.name" size="md" />
          <view class="hero-chip">
            <text>{{ heroChip }}</text>
          </view>
        </view>
        <text class="hero-val">{{ heroMain }}</text>
        <text class="hero-sub">{{ heroSub }}</text>
      </view>

      <view class="info-card">
        <view class="kv"><text class="k">分类 / 类型</text><text class="v">{{ detail.categoryName || "未分类" }} · {{ TYPE_TEXT[detail.billingType] }}</text></view>
        <view class="kv"><text class="k">当前状态</text><text class="v">{{ STATUS_TEXT[detail.status] }}</text></view>
        <view v-if="detail.billingType === 'RECURRING'" class="kv"><text class="k">提醒阈值</text><text class="v">{{ detail.remindEnabled ? `${detail.effectiveRemindDays} 天` : "已静音" }}</text></view>
        <view v-if="detail.billingType === 'RECURRING' && detail.manualStatus !== 'STOPPED'" class="kv">
          <text class="k">自动续费</text>
          <switch :checked="detail.renewalIntent === 'AUTO_RENEW'" color="#0f100e" @change="toggleAutoRenew" />
        </view>
        <view v-if="detail.seatLimit" class="kv"><text class="k">设备/席位</text><text class="v">{{ detail.seatLimit }}</text></view>
        <view v-if="detail.loginAccount" class="kv"><text class="k">登录账号</text><text class="v">{{ detail.loginAccount }}</text></view>
        <view v-if="detail.loginEmail" class="kv"><text class="k">绑定邮箱</text><text class="v">{{ detail.loginEmail }}</text></view>
        <view v-if="detail.loginPhone" class="kv"><text class="k">绑定手机</text><text class="v">{{ detail.loginPhone }}</text></view>
        <view v-if="detail.quickLoginProviders?.length" class="kv"><text class="k">快捷登录</text><text class="v">{{ quickLoginText }}</text></view>
        <view v-if="!hasStructuredLogin && detail.accountHint" class="kv"><text class="k">账号提示</text><text class="v">{{ detail.accountHint }}</text></view>
      </view>

      <view v-if="detail.hasLicenseKey" class="license-card">
        <text class="sec-title">授权激活码</text>
        <view class="license-row">
          <text class="key-txt">{{ revealedKey !== null ? revealedKey : (detail.licenseKeyMasked || "********") }}</text>
          <view class="dark-mini touch" @click="handleReveal">
            <text>{{ revealedKey !== null ? "复制并隐藏" : "揭示/复制" }}</text>
          </view>
        </view>
        <text class="hint-txt">切后台或离开页面自动清除明文。</text>
      </view>

      <view class="records-card">
        <text class="sec-title">流水记录（¥{{ Number(detail.totalSpendCny || 0).toFixed(2) }} · {{ detail.recordCount }} 笔）</text>
        <view v-if="!detail.records?.length" class="empty-rec">暂无流水记录</view>
        <view v-for="r in detail.records" :key="r.id" class="rec-card">
          <view class="rec-top">
            <text class="rec-title">{{ RECORD_TEXT[r.recordType] }}{{ r.planName ? ` · ${r.planName}` : "" }}</text>
            <text class="rec-amt">{{ r.amountCny != null ? `¥${Number(r.amountCny).toFixed(2)}` : (r.originalAmount != null ? `${r.originalAmount} ${r.currency}` : "缺价") }}</text>
          </view>
          <text class="rec-meta">
            购入 {{ r.purchaseDate || "无日期" }}
            <template v-if="r.platformName"> · {{ r.platformName }}</template>
          </text>
          <text v-if="r.periodStart || r.periodEnd" class="rec-meta">
            周期 {{ r.periodStart || "—" }} ~ {{ r.periodEnd || "—" }}
          </text>
          <text v-if="r.exhaustedDate" class="rec-meta">
            用完 {{ r.exhaustedDate }}
          </text>
          <view v-if="detail.billingType === 'ONE_TIME' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP')" class="rec-ops">
            <text v-if="r.durationDays != null" class="rec-calc">
              {{ r.isOngoing ? "进行中" : "持续" }} {{ r.durationDays }} 天{{ r.avgMonthlySpendCny != null ? ` · ¥${r.avgMonthlySpendCny.toFixed(2)}/月` : "" }}
            </text>
            <picker
              v-if="!r.exhaustedDate"
              mode="date"
              :start="r.purchaseDate || '2015-01-01'"
              :end="todayIso"
              @change="(e: any) => markExhaust(r.id, e.detail.value)"
            >
              <view class="mini-pill touch"><text>标记用完</text></view>
            </picker>
            <view v-else class="mini-pill muted touch" @click="undoExhaust(r.id)">
              <text>撤销用完</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 底部固定操作栏 -->
      <view class="bottom-bar">
        <view
          v-if="detail.billingType === 'RECURRING' && detail.manualStatus !== 'STOPPED'"
          class="sec-btn touch"
          @click="toggleIntent"
        >
          <text>{{ detail.renewalIntent === "DO_NOT_RENEW" ? "恢复提醒" : "设为不续" }}</text>
        </view>
        <view
          v-else-if="detail.billingType === 'ONE_TIME' && activeQuotas.length === 1"
          class="sec-btn dark touch"
        >
          <picker
            mode="date"
            :start="activeQuotas[0].purchaseDate || '2015-01-01'"
            :end="todayIso"
            @change="(e: any) => markExhaust(activeQuotas[0].id, e.detail.value)"
          >
            <text style="color: #fff">标记用完</text>
          </picker>
        </view>
        <view class="pri-btn touch" @click="goAddRecord">
          <text>{{ detail.billingType === "RECURRING" ? "+ 极速续费" : (detail.billingType === "ONE_TIME" ? "+ 充值额度" : "+ 升级/赠送") }}</text>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onHide, onLoad, onShow, onUnload } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import {
  QUICK_PROVIDER_OPTIONS,
  RECORD_TEXT,
  STATUS_TEXT,
  TYPE_TEXT,
  membershipApi,
  type MembershipDetail,
} from "@/services/memberships";

const id = ref(0);
const loading = ref(false);
const error = ref("");
const detail = ref<MembershipDetail>();
const revealedKey = ref<string | null>(null);
const todayIso = new Date().toISOString().slice(0, 10);

const activeQuotas = computed(() =>
  (detail.value?.records || []).filter(
    (r) => (r.recordType === "INITIAL" || r.recordType === "TOPUP") && !r.exhaustedDate,
  ),
);

const hasStructuredLogin = computed(() => {
  const d = detail.value;
  return Boolean(d?.loginAccount || d?.loginEmail || d?.loginPhone || d?.quickLoginProviders?.length);
});

const quickLoginText = computed(() => {
  const d = detail.value;
  if (!d?.quickLoginProviders?.length) return "";
  const map = new Map(QUICK_PROVIDER_OPTIONS.map((o) => [o.value, o.label]));
  return d.quickLoginProviders
    .map((c) => (c === "OTHER" && d.quickLoginOther ? d.quickLoginOther : map.get(c) || c))
    .join(" / ");
});

const heroChip = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return "买断";
  if (d.billingType === "ONE_TIME") return `单购 · ${d.oneTimeStats?.activeQuotaCount || 0} 笔进行中`;
  return d.renewalIntent === "AUTO_RENEW" ? "自动续费将扣款" : STATUS_TEXT[d.status];
});

const heroMain = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return d.useMonths != null ? `已用 ${d.useMonths} 个月` : "永久有效";
  if (d.billingType === "ONE_TIME") {
    const w = d.oneTimeStats?.weightedMonthlySpendCny;
    return w != null ? `¥${w.toFixed(2)} / 月` : `¥${Number(d.totalSpendCny || 0).toFixed(2)}`;
  }
  if (d.daysRemaining == null) return "未填到期日";
  return d.daysRemaining < 0 ? `逾期 ${Math.abs(d.daysRemaining)} 天` : `剩余 ${d.daysRemaining} 天`;
});

const heroSub = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return d.longTermUntil ? `长效至 ${d.longTermUntil}` : `首次购入 ${d.firstPurchaseDate || "未记录"}`;
  if (d.billingType === "ONE_TIME") return `累计充值 ¥${Number(d.totalSpendCny || 0).toFixed(2)}`;
  return `最后有效日 ${d.currentExpireDate || "未填写"}（含当日）`;
});

async function load() {
  if (!id.value) return;
  loading.value = true;
  error.value = "";
  revealedKey.value = null;
  try {
    detail.value = await membershipApi.detail(id.value);
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
  }
}

async function handleReveal() {
  if (!detail.value) return;
  if (revealedKey.value !== null) {
    uni.setClipboardData({ data: revealedKey.value });
    revealedKey.value = null;
    return;
  }
  try {
    const res = await membershipApi.revealLicenseKey(detail.value.id);
    revealedKey.value = res.licenseKey || "";
    if (res.licenseKey) uni.setClipboardData({ data: res.licenseKey });
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  }
}

async function toggleAutoRenew(e: any) {
  if (!detail.value) return;
  const enabled = Boolean(e?.detail?.value);
  await membershipApi.updateIntent(detail.value.id, enabled ? "AUTO_RENEW" : "PLANNED");
  uni.showToast({ title: enabled ? "已开启自动续费" : "已关闭自动续费", icon: "none" });
  await load();
}

async function toggleIntent() {
  if (!detail.value) return;
  const next = detail.value.renewalIntent === "DO_NOT_RENEW" ? "PLANNED" : "DO_NOT_RENEW";
  try {
    await membershipApi.updateIntent(detail.value.id, next);
    uni.showToast({ title: next === "DO_NOT_RENEW" ? "已设为到期不续" : "已恢复提醒", icon: "success" });
    load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  }
}

async function markExhaust(recordId: number, dateStr: string) {
  if (!detail.value || !dateStr) return;
  try {
    await membershipApi.exhaustRecord(detail.value.id, recordId, dateStr);
    uni.showToast({ title: "已标记用完", icon: "success" });
    load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  }
}

async function undoExhaust(recordId: number) {
  if (!detail.value) return;
  try {
    await membershipApi.exhaustRecord(detail.value.id, recordId, null);
    uni.showToast({ title: "已撤销", icon: "success" });
    load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  }
}

const goEdit = () => uni.navigateTo({ url: `/pages/memberships/editor?mode=edit&id=${id.value}` });
const goAddRecord = () => uni.navigateTo({ url: `/pages/memberships/editor?mode=record&id=${id.value}` });

onLoad((q) => {
  id.value = Number(q?.id || 0);
});
onShow(() => { load(); });
onHide(() => { revealedKey.value = null; });
onUnload(() => { revealedKey.value = null; });
</script>

<style scoped>
.m-detail-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 100px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 17px; font-weight: 700; color: #171915; }
.top-right-btn { padding: 7px 14px; border-radius: 999px; background: #eef0eb; font-size: 12px; font-weight: 600; color: #171915; }
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.hero-card { padding: 20px; border-radius: 22px; background: #0f100e; margin-bottom: 12px; }
.hero-top { display: flex; align-items: center; gap: 10px; }
.hero-chip { padding: 4px 10px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 11px; font-weight: 700; }
.hero-val { display: block; margin-top: 12px; font-size: 28px; font-weight: 800; color: #b7ff3c; }
.hero-sub { display: block; margin-top: 4px; font-size: 12.5px; color: rgba(255,255,255,0.78); }
.info-card, .license-card, .records-card { padding: 16px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; margin-bottom: 12px; }
.kv { display: flex; justify-content: space-between; padding: 6px 0; font-size: 13px; }
.k { color: #7a8075; }
.v { color: #171915; font-weight: 600; }
.sec-title { display: block; font-size: 14px; font-weight: 700; color: #171915; margin-bottom: 10px; }
.license-row { display: flex; align-items: center; justify-content: space-between; padding: 10px 12px; border-radius: 12px; background: #f5f6f3; }
.key-txt { font-size: 14px; font-weight: 700; word-break: break-all; }
.dark-mini { padding: 6px 12px; border-radius: 999px; background: #0f100e; color: #fff; font-size: 11px; font-weight: 600; flex: 0 0 auto; }
.hint-txt { display: block; margin-top: 6px; font-size: 11px; color: #7a8075; }
.empty-rec { padding: 18px 0; text-align: center; font-size: 12px; color: #7a8075; }
.rec-card { padding: 12px; border-radius: 14px; background: #f8f9f6; margin-bottom: 8px; }
.rec-top { display: flex; justify-content: space-between; font-size: 13px; font-weight: 700; }
.rec-meta { display: block; margin-top: 4px; font-size: 11px; color: #7a8075; }
.rec-ops { display: flex; align-items: center; justify-content: space-between; margin-top: 8px; }
.rec-calc { font-size: 11px; color: #4e534b; }
.mini-pill { padding: 4px 10px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 11px; font-weight: 700; }
.mini-pill.muted { background: #eef0eb; color: #4e534b; }
.bottom-bar { position: fixed; left: 0; right: 0; bottom: 0; display: flex; gap: 10px; padding: 12px 16px calc(16px + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #ecefe8; }
.sec-btn { flex: 0 0 110px; height: 46px; border-radius: 999px; background: #eef0eb; color: #171915; font-size: 14px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.sec-btn.dark { background: #0f100e; color: #fff; }
.pri-btn { flex: 1; height: 46px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 14px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
</style>
