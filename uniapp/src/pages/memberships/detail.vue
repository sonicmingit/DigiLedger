<template>
  <view class="page m-detail-page">
    <!-- 顶部层级回退面包屑（对齐物品中心与 Web 端） -->
    <view class="top-bar">
      <view class="breadcrumb-trail">
        <view class="crumb-pill touch" role="button" @click="goBackList">
          <text>← 数字会员</text>
        </view>
        <template v-if="detail?.categoryName">
          <text class="crumb-sep">/</text>
          <view class="crumb-pill cat touch" role="button" @click="goCategoryList">
            <view
              v-if="detail.categoryColor"
              class="crumb-dot"
              :style="{ background: detail.categoryColor }"
            />
            <text class="crumb-cat-txt">{{ detail.categoryName }}</text>
          </view>
        </template>
      </view>
      <view class="top-right-btn touch" role="button" @click="goEdit">
        <text>编辑</text>
      </view>
    </view>

    <view v-if="loading" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>

    <template v-else-if="detail">
      <view class="detail-layout">
        <view class="detail-left">
          <view class="hero-card">
            <view class="hero-top">
              <MembershipIconBadge :icon="detail.icon" :icon-url="detail.iconUrl" :name="detail.name" size="md" />
              <view class="hero-top-copy">
                <text class="hero-name">{{ detail.name }}</text>
                <view class="hero-chip">
                  <text>{{ heroChip }}</text>
                </view>
              </view>
            </view>
            <text class="hero-val">{{ heroMain }}</text>
            <text class="hero-sub">{{ heroSub }}</text>
          </view>

          <view class="info-card">
            <view class="kv">
              <text class="k">分类 / 类型</text>
              <view class="v-cat">
                <view
                  v-if="detail.categoryColor"
                  class="crumb-dot"
                  :style="{ background: detail.categoryColor }"
                />
                <text class="v">{{ detail.categoryName || "未分类" }} · {{ TYPE_TEXT[detail.billingType] }}</text>
              </view>
            </view>
            <view class="kv"><text class="k">当前状态</text><text class="v">{{ STATUS_TEXT[detail.status] }}</text></view>
            <view v-if="detail.billingType === 'RECURRING'" class="kv"><text class="k">续费意向</text><text class="v">{{ INTENT_TEXT[detail.renewalIntent] }}</text></view>
            <view v-if="detail.billingType === 'RECURRING'" class="kv"><text class="k">提醒阈值</text><text class="v">{{ detail.remindEnabled ? `${detail.effectiveRemindDays ?? detail.remindDays ?? 30} 天` : "已静音" }}</text></view>
            <view v-if="detail.billingType === 'RECURRING' && detail.manualStatus !== 'STOPPED'" class="kv">
              <text class="k">自动续费</text>
              <view class="kv-right">
                <text v-if="unactivatedCount > 0 && detail.renewalIntent !== 'AUTO_RENEW'" class="mutex-txt">有待启用流水</text>
                <switch
                  :checked="detail.renewalIntent === 'AUTO_RENEW'"
                  :disabled="unactivatedCount > 0 && detail.renewalIntent !== 'AUTO_RENEW'"
                  color="#0f100e"
                  @change="toggleAutoRenew"
                />
              </view>
            </view>
            <view v-if="detail.usePlatform" class="kv"><text class="k">使用平台</text><text class="v">{{ detail.usePlatform }}</text></view>
            <view v-if="detail.seatLimit" class="kv"><text class="k">设备/席位</text><text class="v">{{ detail.seatLimit }}</text></view>
            <view v-if="detail.loginAccount" class="kv"><text class="k">登录账号</text><text class="v" @click="copyVal(detail.loginAccount, '登录账号')">{{ detail.loginAccount }}</text></view>
            <view v-if="detail.loginEmail" class="kv"><text class="k">绑定邮箱</text><text class="v" @click="copyVal(detail.loginEmail, '绑定邮箱')">{{ detail.loginEmail }}</text></view>
            <view v-if="detail.loginPhone" class="kv"><text class="k">绑定手机</text><text class="v" @click="copyVal(detail.loginPhone, '绑定手机')">{{ detail.loginPhone }}</text></view>
            <view v-if="detail.quickLoginProviders?.length" class="kv"><text class="k">快捷登录</text><text class="v">{{ quickLoginText }}</text></view>
            <view v-if="!hasStructuredLogin && detail.accountHint" class="kv"><text class="k">账号提示</text><text class="v">{{ detail.accountHint }}</text></view>
            <view v-if="detail.websiteUrl" class="kv"><text class="k">官网网址</text><text class="v link-txt" @click="copyVal(detail.websiteUrl, '官网链接')">复制链接</text></view>
            <view v-if="detail.externalNoteUrl" class="kv"><text class="k">外部笔记</text><text class="v link-txt" @click="copyVal(detail.externalNoteUrl, '笔记链接')">复制链接</text></view>
            <text v-if="detail.description" class="desc-txt">{{ detail.description }}</text>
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
        </view>

        <view class="detail-right">
          <view class="records-card">
            <view class="rec-head-row">
              <text class="sec-title" style="margin-bottom: 0">流水记录（¥{{ Number(detail.totalSpendCny || 0).toFixed(2) }} · {{ detail.recordCount }} 笔）</text>
              <text v-if="unactivatedCount > 0" class="pending-badge">{{ unactivatedCount }} 笔待启用</text>
            </view>
            <view v-if="!detail.records?.length" class="empty-rec">暂无流水记录</view>
            <view
              v-for="r in detail.records"
              :key="r.id"
              class="rec-card"
              :class="{ unactivated: r.isEnabled === false }"
            >
              <view class="rec-top">
                <view class="rec-title-wrap">
                  <text class="rec-title">{{ RECORD_TEXT[r.recordType] }}{{ r.planName ? ` · ${r.planName}` : "" }}</text>
                  <text v-if="detail.billingType === 'RECURRING' && r.isEnabled === false" class="tag-pill pending">待启用</text>
                </view>
                <text class="rec-amt">{{ r.amountCny != null ? `¥${Number(r.amountCny).toFixed(2)}` : (r.originalAmount != null ? `${r.originalAmount} ${r.currency}` : "缺价") }}</text>
              </view>
              <text class="rec-meta">
                购入 {{ r.purchaseDate || "无日期" }}
                <template v-if="r.isEnabled !== false && r.activatedDate && r.activatedDate !== r.purchaseDate"> · 启用 {{ r.activatedDate }}</template>
                <template v-if="r.platformName"> · {{ r.platformName }}</template>
              </text>
              <text v-if="r.isEnabled === false" class="rec-meta pending-meta">
                待启用 · 预估 {{ r.periodDays || 30 }} 天（启用后按启用日顺延）
              </text>
              <text v-else-if="r.periodStart || r.periodEnd" class="rec-meta">
                周期 {{ r.periodStart || "—" }} ~ {{ r.periodEnd || "—" }}
              </text>
              <text v-if="r.exhaustedDate" class="rec-meta">
                用完 {{ r.exhaustedDate }}
              </text>
              <text v-if="r.currency !== 'CNY'" class="rec-meta">
                原币 {{ r.originalAmount ?? "—" }} {{ r.currency }}
                <template v-if="r.exchangeRate"> × {{ formatRate(r.exchangeRate) }}</template>
              </text>
              <text v-if="r.orderNo" class="rec-meta">订单号 {{ r.orderNo }}</text>
              <text v-if="r.purchaseUrl" class="rec-meta link-txt" @click="copyVal(r.purchaseUrl, '购买链接')">购买链接（点击复制）</text>
              <text v-if="r.notes" class="rec-meta">备注：{{ r.notes }}</text>
              <view class="rec-ops">
                <text v-if="detail.billingType === 'ONE_TIME' && r.durationDays != null" class="rec-calc">
                  {{ r.isOngoing ? "进行中" : "持续" }} {{ r.durationDays }} 天{{ r.avgMonthlySpendCny != null ? ` · ¥${r.avgMonthlySpendCny.toFixed(2)}/月` : "" }}
                </text>
                <view v-else />
                <view class="rec-btn-group">
                  <picker
                    v-if="detail.billingType === 'RECURRING' && r.isEnabled === false"
                    mode="date"
                    :value="todayIso"
                    @change="(e: any) => activateRecord(r, e.detail.value)"
                  >
                    <view class="mini-pill touch"><text>启用</text></view>
                  </picker>
                  <picker
                    v-if="detail.billingType === 'ONE_TIME' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP') && !r.exhaustedDate"
                    mode="date"
                    :start="r.purchaseDate || '2015-01-01'"
                    :end="todayIso"
                    @change="(e: any) => markExhaust(r.id, e.detail.value)"
                  >
                    <view class="mini-pill touch"><text>标记用完</text></view>
                  </picker>
                  <view
                    v-else-if="detail.billingType === 'ONE_TIME' && r.exhaustedDate"
                    class="mini-pill muted touch"
                    @click="undoExhaust(r.id)"
                  >
                    <text>撤销用完</text>
                  </view>
                  <view class="mini-pill muted touch" @click="goEditRecord(r.id)">
                    <text>编辑</text>
                  </view>
                  <view class="mini-pill danger touch" @click="askDeleteRecord(r.id)">
                    <text>删除</text>
                  </view>
                </view>
              </view>
            </view>
          </view>

          <view class="danger-zone">
            <view class="delete-mem-btn touch" @click="askDeleteMembership">
              <text>删除此会员及全部流水</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 底部固定操作栏 -->
      <view class="bottom-bar-wrap">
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
      </view>
    </template>

    <!-- 统一曜石黑风格确认弹窗 -->
    <DlConfirmModal
      :visible="confirmState.visible"
      :title="confirmState.title"
      :message="confirmState.message"
      tone="danger"
      :confirm-text="confirmState.confirmText"
      :loading="confirmState.loading"
      @cancel="closeConfirm"
      @confirm="executeConfirm"
    />
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onHide, onLoad, onShow, onUnload } from "@dcloudio/uni-app";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import DlConfirmModal from "@/components/DlConfirmModal.vue";
import { todayLocalIso } from "@/utils/date";
import {
  INTENT_TEXT,
  QUICK_PROVIDER_OPTIONS,
  RECORD_TEXT,
  STATUS_TEXT,
  TYPE_TEXT,
  membershipApi,
  type MembershipDetail,
  type MembershipQuickLogin,
  type MembershipRecordItem,
} from "@/services/memberships";

const id = ref(0);
const loading = ref(false);
const error = ref("");
const detail = ref<MembershipDetail>();
const quickLogins = ref<MembershipQuickLogin[]>([]);
const revealedKey = ref<string | null>(null);
const todayIso = computed(() => todayLocalIso());

const confirmState = reactive({
  visible: false,
  title: "",
  message: "",
  confirmText: "确认删除",
  loading: false,
  action: null as null | (() => Promise<void>),
});

const unactivatedCount = computed(() =>
  (detail.value?.records || []).filter((r) => r.isEnabled === false).length,
);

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
  const map = new Map<string, string>(QUICK_PROVIDER_OPTIONS.map((o) => [o.value, o.label]));
  for (const item of quickLogins.value) {
    map.set(item.code, item.name);
  }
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

const formatRate = (rate: number) => Number(Number(rate).toFixed(6)).toString();

function goBackList() {
  const pages = getCurrentPages();
  if (pages.length > 1) {
    uni.navigateBack();
    return;
  }
  uni.reLaunch({ url: "/pages/memberships/index" });
}

function goCategoryList() {
  const cid = detail.value?.categoryId;
  if (!cid) {
    goBackList();
    return;
  }
  uni.reLaunch({ url: `/pages/memberships/index?categoryId=${cid}` });
}

function copyVal(val: string | null | undefined, label: string) {
  if (!val) return;
  uni.setClipboardData({
    data: val,
    success: () => uni.showToast({ title: `已复制${label}`, icon: "none" }),
  });
}

async function load() {
  if (!id.value) return;
  loading.value = true;
  error.value = "";
  revealedKey.value = null;
  try {
    const [d, qls] = await Promise.all([
      membershipApi.detail(id.value),
      quickLogins.value.length ? Promise.resolve(quickLogins.value) : membershipApi.quickLogins().catch(() => []),
    ]);
    detail.value = d;
    quickLogins.value = qls;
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
  try {
    await membershipApi.updateIntent(detail.value.id, enabled ? "AUTO_RENEW" : "PLANNED");
    uni.showToast({ title: enabled ? "已开启自动续费" : "已关闭自动续费", icon: "none" });
  } catch (err) {
    uni.showToast({ title: (err as Error).message || "操作失败", icon: "none" });
  } finally {
    await load();
  }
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

async function activateRecord(r: MembershipRecordItem, dateStr: string) {
  if (!detail.value || !dateStr) return;
  try {
    await membershipApi.activateRecord(detail.value.id, r.id, {
      activatedDate: dateStr,
      periodDays: r.periodDays ?? null,
      billingCycleSnapshot: r.billingCycleSnapshot ?? null,
      periodEnd: null,
    });
    uni.showToast({ title: "已启用并顺延到期日", icon: "success" });
    await load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "启用失败", icon: "none" });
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

function closeConfirm() {
  confirmState.visible = false;
  confirmState.action = null;
}

async function executeConfirm() {
  if (!confirmState.action) return;
  confirmState.loading = true;
  try {
    await confirmState.action();
    closeConfirm();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "操作失败", icon: "none" });
  } finally {
    confirmState.loading = false;
  }
}

function askDeleteRecord(recordId: number) {
  if (!detail.value) return;
  const mid = detail.value.id;
  confirmState.title = "删除流水";
  confirmState.message = "确认删除该条消费流水？主档到期日与状态将自动重算。";
  confirmState.confirmText = "确认删除";
  confirmState.action = async () => {
    await membershipApi.deleteRecord(mid, recordId);
    uni.showToast({ title: "流水已删除", icon: "success" });
    await load();
  };
  confirmState.visible = true;
}

function askDeleteMembership() {
  if (!detail.value) return;
  const mid = detail.value.id;
  const name = detail.value.name;
  confirmState.title = "删除数字会员";
  confirmState.message = `确认删除「${name}」及其全部消费流水？此操作不可撤销。`;
  confirmState.confirmText = "确认删除";
  confirmState.action = async () => {
    await membershipApi.deleteMembership(mid);
    uni.showToast({ title: "已删除", icon: "success" });
    setTimeout(() => goBackList(), 350);
  };
  confirmState.visible = true;
}

const goEdit = () => uni.navigateTo({ url: `/pages/memberships/editor?mode=edit&id=${id.value}` });
const goAddRecord = () => uni.navigateTo({ url: `/pages/memberships/editor?mode=record&id=${id.value}` });
const goEditRecord = (recordId: number) =>
  uni.navigateTo({ url: `/pages/memberships/editor?mode=record&id=${id.value}&recordId=${recordId}` });

onLoad((q) => {
  id.value = Number(q?.id || 0);
});
onShow(() => { load(); });
onHide(() => { revealedKey.value = null; });
onUnload(() => { revealedKey.value = null; });
</script>

<style scoped>
.m-detail-page {
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 110px;
  background: #f5f6f3;
  min-height: 100vh;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 14px;
}
.breadcrumb-trail {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex: 1;
  overflow: hidden;
}
.crumb-pill {
  min-height: 36px;
  padding: 0 12px;
  border-radius: 999px;
  background: #eef0eb;
  color: #171915;
  font-size: 12.5px;
  font-weight: 700;
  white-space: nowrap;
  flex: 0 0 auto;
}
.crumb-pill.cat {
  background: #ffffff;
  border: 1px solid #e5e8e0;
  gap: 6px;
  max-width: 150px;
  overflow: hidden;
}
.crumb-cat-txt {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.crumb-sep {
  color: #8a9085;
  font-size: 12px;
  flex: 0 0 auto;
}
.crumb-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  flex: 0 0 8px;
}
.top-right-btn {
  min-height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  background: #eef0eb;
  font-size: 12.5px;
  font-weight: 700;
  color: #171915;
  flex: 0 0 auto;
}
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 12px;
}
.detail-left,
.detail-right {
  min-width: 0;
}
.hero-card { padding: 20px; border-radius: 22px; background: #0f100e; margin-bottom: 12px; }
.hero-top { display: flex; align-items: center; gap: 12px; }
.hero-top-copy { display: flex; flex-direction: column; align-items: flex-start; gap: 5px; min-width: 0; }
.hero-name { font-size: 17px; font-weight: 700; color: #ffffff; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%; }
.hero-chip { padding: 3px 10px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 11px; font-weight: 700; }
.hero-val { display: block; margin-top: 14px; font-size: 28px; font-weight: 800; color: #b7ff3c; }
.hero-sub { display: block; margin-top: 4px; font-size: 12.5px; color: rgba(255,255,255,0.78); }
.info-card, .license-card, .records-card { padding: 16px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; margin-bottom: 12px; }
.kv { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 6px 0; font-size: 13px; }
.kv-right { display: flex; align-items: center; gap: 8px; }
.v-cat { display: flex; align-items: center; gap: 6px; justify-content: flex-end; }
.mutex-txt { font-size: 11px; color: #a6670b; }
.k { color: #7a8075; flex: 0 0 auto; }
.v { color: #171915; font-weight: 600; text-align: right; word-break: break-all; }
.link-txt { color: #2563eb; }
.desc-txt { display: block; margin-top: 8px; font-size: 12px; color: #4e534b; line-height: 1.5; }
.sec-title { display: block; font-size: 14px; font-weight: 700; color: #171915; margin-bottom: 10px; }
.rec-head-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; }
.pending-badge { padding: 2px 8px; border-radius: 999px; background: #fff3d9; color: #a6670b; font-size: 11px; font-weight: 600; }
.license-row { display: flex; align-items: center; justify-content: space-between; padding: 10px 12px; border-radius: 12px; background: #f5f6f3; }
.key-txt { font-size: 14px; font-weight: 700; word-break: break-all; }
.dark-mini { padding: 6px 12px; border-radius: 999px; background: #0f100e; color: #fff; font-size: 11px; font-weight: 600; flex: 0 0 auto; }
.hint-txt { display: block; margin-top: 6px; font-size: 11px; color: #7a8075; }
.empty-rec { padding: 18px 0; text-align: center; font-size: 12px; color: #7a8075; }
.rec-card { padding: 12px; border-radius: 14px; background: #f8f9f6; margin-bottom: 8px; border: 1px solid transparent; }
.rec-card.unactivated { background: #fffdf5; border-style: dashed; border-color: #e8cf8a; }
.rec-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; font-size: 13px; font-weight: 700; }
.rec-title-wrap { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; min-width: 0; }
.tag-pill.pending { padding: 1px 7px; border-radius: 999px; background: #fff3d9; color: #a6670b; font-size: 10.5px; font-weight: 700; }
.rec-meta { display: block; margin-top: 4px; font-size: 11px; color: #7a8075; }
.pending-meta { color: #a6670b; }
.rec-ops { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 8px; flex-wrap: wrap; }
.rec-btn-group { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.rec-calc { font-size: 11px; color: #4e534b; }
.mini-pill { padding: 4px 10px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 11px; font-weight: 700; }
.mini-pill.muted { background: #eef0eb; color: #4e534b; }
.mini-pill.danger { background: #feeaea; color: #c03636; }
.danger-zone { margin-top: 4px; margin-bottom: 12px; }
.delete-mem-btn { height: 42px; border-radius: 14px; background: #fff; border: 1px solid #f5c2c2; color: #c03636; font-size: 13px; font-weight: 600; display: flex; align-items: center; justify-content: center; }
.bottom-bar-wrap {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  background: #fff;
  border-top: 1px solid #ecefe8;
  padding: 12px 16px calc(16px + env(safe-area-inset-bottom));
  z-index: var(--z-sticky, 200);
}
.bottom-bar {
  max-width: var(--app-max);
  margin: 0 auto;
  display: flex;
  gap: 10px;
}
.sec-btn { flex: 0 0 110px; height: 46px; border-radius: 999px; background: #eef0eb; color: #171915; font-size: 14px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.sec-btn.dark { background: #0f100e; color: #fff; }
.pri-btn { flex: 1; height: 46px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 14px; font-weight: 700; display: flex; align-items: center; justify-content: center; }

/* Xiaomi 18 Fold 展开内屏适配（左主档 + 右流水双栏，24px 折痕避让） */
@media (min-width: 580px) {
  .m-detail-page {
    padding-left: 24px;
    padding-right: 24px;
  }
  .detail-layout {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.12fr);
    gap: 24px;
    align-items: start;
  }
  .bottom-bar-wrap {
    padding-left: 24px;
    padding-right: 24px;
  }
  .bottom-bar {
    max-width: 560px;
  }
}
</style>
