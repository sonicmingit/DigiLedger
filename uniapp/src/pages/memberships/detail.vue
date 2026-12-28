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
                <view class="hero-chip-row">
                  <view class="hero-chip" :class="{ exhausted: detail.billingType === 'RECHARGE' && detail.status === 'EXHAUSTED' }">
                    <text>{{ heroChip }}</text>
                  </view>
                  <view v-if="detail.billingType === 'RECHARGE'" class="hero-bal-btn touch" @click="openBalanceModal">
                    <text>✎ 修改余额</text>
                  </view>
                </view>
              </view>
            </view>
            <text v-if="detail.billingType === 'ONE_TIME'" class="hero-lbl">总支出</text>
            <text v-else-if="detail.billingType === 'RECHARGE'" class="hero-lbl">当前余额</text>
            <text class="hero-val" :class="{ zero: detail.billingType === 'RECHARGE' && rechargeBalance <= 0 }">{{ heroMain }}</text>
            <text v-if="heroFxSub" class="hero-fx-sub">{{ heroFxSub }}</text>
            <view v-if="detail.billingType === 'RECHARGE'" class="hero-metrics">
              <view class="hm-col">
                <text class="hm-k">累计充值</text>
                <text class="hm-v">¥{{ Number(detail.totalSpendCny || 0).toFixed(2) }}</text>
                <text class="hm-s">共 {{ detail.recordCount }} 笔</text>
              </view>
              <view class="hm-col div">
                <text class="hm-k">参考月均</text>
                <text class="hm-v lime">{{ rechargeMonthlyText }}</text>
                <text class="hm-s">{{ detail.oneTimeStats?.avgExhaustDays != null ? `平均 ${detail.oneTimeStats.avgExhaustDays} 天/笔` : "待用完回溯" }}</text>
              </view>
            </view>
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
              <text class="sec-title" style="margin-bottom: 0">{{ detail.billingType === "RECHARGE" ? "充值流水" : "流水记录" }}（¥{{ Number(detail.totalSpendCny || 0).toFixed(2) }} · {{ detail.recordCount }} 笔）</text>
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
                  <text
                    v-if="detail.billingType === 'RECHARGE' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP')"
                    class="tag-pill"
                    :class="r.exhaustedDate ? 'done' : 'active'"
                  >
                    {{ r.exhaustedDate ? "已用完" : "进行中" }}
                  </text>
                </view>
                <view class="rec-amt-col">
                  <text class="rec-amt">{{ r.amountCny != null ? `¥${Number(r.amountCny).toFixed(2)}` : (r.originalAmount != null ? `${r.originalAmount} ${r.currency}` : "缺价") }}</text>
                  <text v-if="r.currency !== 'CNY' && r.originalAmount != null && r.amountCny != null" class="rec-amt-sub">{{ r.originalAmount }} {{ r.currency }}</text>
                </view>
              </view>
              <text class="rec-meta">
                {{ detail.billingType === "RECHARGE" ? "充值" : "购入" }} {{ r.purchaseDate || "无日期" }}
                <template v-if="r.isEnabled !== false && r.activatedDate && r.activatedDate !== r.purchaseDate"> · 启用 {{ r.activatedDate }}</template>
                <template v-if="r.platformName"> · {{ r.platformName }}</template>
              </text>
              <text v-if="r.isEnabled === false" class="rec-meta pending-meta">
                待启用 · 预估 {{ r.periodDays || 30 }} 天（启用后按启用日顺延）
              </text>
              <text v-else-if="r.periodStart || r.periodEnd" class="rec-meta">
                周期 {{ r.periodStart || "—" }} ~ {{ r.periodEnd || "—" }}
              </text>
              <text v-if="detail.billingType === 'RECHARGE' && r.exhaustedDate" class="rec-meta">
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
                <text v-if="detail.billingType === 'RECHARGE' && r.durationDays != null" class="rec-calc">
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
                  <view
                    v-if="detail.billingType === 'RECHARGE' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP') && !r.exhaustedDate"
                    class="mini-pill touch"
                    @click="openExhaustModal(r)"
                  >
                    <text>标记用完</text>
                  </view>
                  <view
                    v-else-if="detail.billingType === 'RECHARGE' && r.exhaustedDate"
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
            v-else-if="detail.billingType === 'RECHARGE' && activeQuotas.length > 0"
            class="sec-btn dark touch"
            @click="openExhaustModal(activeQuotas[0])"
          >
            <text style="color: #fff">标记用完</text>
          </view>
          <view class="pri-btn touch" @click="goAddRecord">
            <text>{{ detail.billingType === "RECURRING" ? "+ 极速续费" : (detail.billingType === "RECHARGE" ? "+ 充值" : (detail.billingType === "ONE_TIME" ? "+ 记一笔" : "+ 升级/赠送")) }}</text>
          </view>
        </view>
      </view>
    </template>

    <!-- 修改余额曜石黑弹窗 -->
    <view v-if="balanceModal.visible" class="sheet-mask" @click="balanceModal.visible = false">
      <view class="sheet-box" @click.stop>
        <view class="sheet-head">
          <text class="sheet-title">修改余额</text>
          <view class="sheet-close touch" @click="balanceModal.visible = false"><text>✕</text></view>
        </view>
        <view class="sheet-body">
          <text class="sheet-lbl">当前余额（人民币 CNY，最低 0）</text>
          <input v-model="balanceModal.value" type="digit" class="sheet-input" placeholder="0.00" />
          <view class="sheet-chips">
            <view class="sheet-chip touch" @click="balanceModal.value = '0'"><text>清零 ¥0</text></view>
            <view class="sheet-chip touch" @click="balanceModal.value = String(Math.max(0, Number((Number(balanceModal.value || 0) - 10).toFixed(2))))"><text>- ¥10</text></view>
            <view class="sheet-chip touch" @click="balanceModal.value = String(Math.max(0, Number((Number(balanceModal.value || 0) - 20).toFixed(2))))"><text>- ¥20</text></view>
          </view>
          <view v-if="Number(balanceModal.value || 0) === 0 && activeQuotas.length > 0" class="sheet-zero-row">
            <text class="sheet-zero-txt">归零并同时将 {{ activeQuotas.length }} 笔进行中充值标记为今日用完</text>
            <switch :checked="balanceModal.exhaustOnZero" color="#0f100e" @change="(e: any) => (balanceModal.exhaustOnZero = Boolean(e?.detail?.value))" />
          </view>
        </view>
        <view class="sheet-foot">
          <view class="sheet-cancel touch" @click="balanceModal.visible = false"><text>取消</text></view>
          <view class="sheet-save touch" @click="submitBalance"><text>{{ balanceModal.saving ? "保存中…" : "保存余额" }}</text></view>
        </view>
      </view>
    </view>

    <!-- 标记用完 + 余额扣减微调弹窗 -->
    <view v-if="exhaustModal.visible" class="sheet-mask" @click="exhaustModal.visible = false">
      <view class="sheet-box" @click.stop>
        <view class="sheet-head">
          <text class="sheet-title">标记用完</text>
          <view class="sheet-close touch" @click="exhaustModal.visible = false"><text>✕</text></view>
        </view>
        <view class="sheet-body">
          <text class="sheet-lbl">用完日期</text>
          <picker mode="date" :value="exhaustModal.date" :start="exhaustModal.minDate" :end="todayIso" @change="(e: any) => (exhaustModal.date = e.detail.value)">
            <view class="sheet-input"><text>{{ exhaustModal.date }}</text></view>
          </picker>
          <text class="sheet-lbl">扣减后最终余额（CNY，可微调，最低 0）</text>
          <input v-model="exhaustModal.balance" type="digit" class="sheet-input" placeholder="0.00" />
          <text class="sheet-hint">{{ exhaustModal.hint }}</text>
        </view>
        <view class="sheet-foot">
          <view class="sheet-cancel touch" @click="exhaustModal.visible = false"><text>取消</text></view>
          <view class="sheet-save touch" @click="submitExhaust"><text>{{ exhaustModal.saving ? "保存中…" : "确认用完" }}</text></view>
        </view>
      </view>
    </view>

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

const rechargeBalance = computed(() => Math.max(0, Number(detail.value?.remainingBalance ?? 0)));

const rechargeMonthlyText = computed(() => {
  const w = detail.value?.oneTimeStats?.weightedMonthlySpendCny;
  return w != null ? `¥${w.toFixed(2)}/月` : "—";
});

const heroFxSub = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "RECHARGE" && d.balanceCurrency && d.balanceCurrency !== "CNY") {
    if (d.balanceExchangeRate && d.balanceExchangeRate > 0) {
      const approx = (rechargeBalance.value / d.balanceExchangeRate).toFixed(2);
      return `约 ${approx} ${d.balanceCurrency}（汇率 ${formatRate(d.balanceExchangeRate)}）`;
    }
    return `原币种 ${d.balanceCurrency}`;
  }
  if (d.billingType === "ONE_TIME") {
    const fRecs = (d.records || []).filter((r) => r.currency && r.currency !== "CNY" && r.originalAmount != null);
    if (fRecs.length) {
      const map = new Map<string, number>();
      for (const r of fRecs) map.set(r.currency, (map.get(r.currency) || 0) + Number(r.originalAmount || 0));
      return "含外币 " + Array.from(map.entries()).map(([c, a]) => `${a.toFixed(2)} ${c}`).join(" + ");
    }
  }
  return "";
});

const heroChip = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return "买断";
  if (d.billingType === "ONE_TIME") return `单次 · ${STATUS_TEXT[d.status]}`;
  if (d.billingType === "RECHARGE") {
    return d.status === "EXHAUSTED"
      ? "充值 · 已用完"
      : `充值 · ${d.oneTimeStats?.activeQuotaCount || 0} 笔进行中`;
  }
  return d.renewalIntent === "AUTO_RENEW" ? "自动续费将扣款" : STATUS_TEXT[d.status];
});

const heroMain = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return d.useMonths != null ? `已用 ${d.useMonths} 个月` : "永久有效";
  if (d.billingType === "ONE_TIME") return `¥${Number(d.totalSpendCny || 0).toFixed(2)}`;
  if (d.billingType === "RECHARGE") return `¥${rechargeBalance.value.toFixed(2)}`;
  if (d.daysRemaining == null) return "未填到期日";
  return d.daysRemaining < 0 ? `逾期 ${Math.abs(d.daysRemaining)} 天` : `剩余 ${d.daysRemaining} 天`;
});

const heroSub = computed(() => {
  const d = detail.value;
  if (!d) return "";
  if (d.billingType === "PERMANENT") return d.longTermUntil ? `长效至 ${d.longTermUntil}` : `首次购入 ${d.firstPurchaseDate || "未记录"}`;
  if (d.billingType === "ONE_TIME") return `购入日期 ${d.firstPurchaseDate || "未记录"}`;
  if (d.billingType === "RECHARGE") return `已用完 ${d.oneTimeStats?.exhaustedCount || 0} / ${d.oneTimeStats?.quotaCount || 0} 笔`;
  return `最后有效日 ${d.currentExpireDate || "未填写"}（含当日）`;
});

const balanceModal = reactive({
  visible: false,
  value: "0.00",
  exhaustOnZero: false,
  saving: false,
});

const exhaustModal = reactive({
  visible: false,
  recordId: 0,
  date: todayLocalIso(),
  minDate: "2015-01-01",
  balance: "0.00",
  hint: "",
  saving: false,
});

function openBalanceModal() {
  balanceModal.value = rechargeBalance.value.toFixed(2);
  balanceModal.exhaustOnZero = false;
  balanceModal.visible = true;
}

async function submitBalance() {
  if (!detail.value || balanceModal.saving) return;
  const parsed = Number(balanceModal.value);
  if (!Number.isFinite(parsed) || parsed < 0) {
    uni.showToast({ title: "余额不能小于 0", icon: "none" });
    return;
  }
  balanceModal.saving = true;
  try {
    await membershipApi.updateBalance(detail.value.id, parsed, parsed === 0 && balanceModal.exhaustOnZero);
    balanceModal.visible = false;
    uni.showToast({ title: "余额已更新", icon: "success" });
    await load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "保存失败", icon: "none" });
  } finally {
    balanceModal.saving = false;
  }
}

function openExhaustModal(r: MembershipRecordItem) {
  if (!detail.value) return;
  const isLast = activeQuotas.value.length === 1 && activeQuotas.value[0]?.id === r.id;
  const suggested = isLast ? 0 : Math.max(0, Number((rechargeBalance.value - Number(r.amountCny || 0)).toFixed(2)));
  exhaustModal.recordId = r.id;
  exhaustModal.date = todayIso.value;
  exhaustModal.minDate = r.purchaseDate || "2015-01-01";
  exhaustModal.balance = suggested.toFixed(2);
  exhaustModal.hint = isLast
    ? "全部充值已用完，余额将自动归零为 ¥0.00"
    : `当前余额 ¥${rechargeBalance.value.toFixed(2)} - 本笔 ¥${Number(r.amountCny || 0).toFixed(2)} = 建议 ¥${suggested.toFixed(2)}`;
  exhaustModal.visible = true;
}

async function submitExhaust() {
  if (!detail.value || exhaustModal.saving || !exhaustModal.recordId) return;
  const parsedBal = Number(exhaustModal.balance);
  if (!Number.isFinite(parsedBal) || parsedBal < 0) {
    uni.showToast({ title: "余额不能小于 0", icon: "none" });
    return;
  }
  exhaustModal.saving = true;
  try {
    await membershipApi.exhaustRecord(detail.value.id, exhaustModal.recordId, exhaustModal.date, parsedBal);
    exhaustModal.visible = false;
    uni.showToast({ title: "已标记用完并更新余额", icon: "success" });
    await load();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "操作失败", icon: "none" });
  } finally {
    exhaustModal.saving = false;
  }
}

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
.hero-top-copy { display: flex; flex-direction: column; align-items: flex-start; gap: 5px; min-width: 0; flex: 1; }
.hero-name { font-size: 17px; font-weight: 700; color: #ffffff; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 100%; }
.hero-chip-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.hero-chip { padding: 3px 10px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 11px; font-weight: 700; }
.hero-chip.exhausted { background: rgba(255,255,255,0.16); color: rgba(255,255,255,0.88); }
.hero-bal-btn { padding: 3px 10px; border-radius: 999px; border: 1px solid rgba(183,255,60,0.45); background: rgba(183,255,60,0.14); color: #b7ff3c; font-size: 11px; font-weight: 700; }
.hero-lbl { display: block; margin-top: 12px; font-size: 11px; color: rgba(255,255,255,0.62); }
.hero-val { display: block; margin-top: 4px; font-size: 28px; font-weight: 800; color: #b7ff3c; }
.hero-val.zero { color: rgba(255,255,255,0.45); }
.hero-fx-sub { display: block; margin-top: 2px; font-size: 11.5px; color: rgba(255,255,255,0.62); }
.hero-metrics { margin-top: 12px; padding: 10px 12px; border-radius: 14px; background: rgba(255,255,255,0.07); border: 1px solid rgba(183,255,60,0.2); display: flex; gap: 12px; }
.hm-col { flex: 1; min-width: 0; }
.hm-col.div { border-left: 1px solid rgba(255,255,255,0.14); padding-left: 12px; }
.hm-k { display: block; font-size: 10.5px; color: rgba(255,255,255,0.58); }
.hm-v { display: block; margin-top: 2px; font-size: 16px; font-weight: 800; color: #fff; }
.hm-v.lime { color: #e4ff9f; }
.hm-s { display: block; margin-top: 2px; font-size: 10.5px; color: rgba(255,255,255,0.5); }
.hero-sub { display: block; margin-top: 8px; font-size: 12.5px; color: rgba(255,255,255,0.78); }
.rec-amt-col { text-align: right; flex: 0 0 auto; }
.rec-amt-sub { display: block; font-size: 10.5px; color: #7a8075; font-weight: 500; }
.tag-pill { padding: 1px 7px; border-radius: 999px; font-size: 10.5px; font-weight: 700; }
.tag-pill.active { background: #dcfaec; color: #177a49; }
.tag-pill.done { background: #eef0eb; color: #7a8075; }
.sheet-mask { position: fixed; inset: 0; background: rgba(15,16,14,0.56); z-index: 400; display: flex; align-items: center; justify-content: center; padding: 20px; }
.sheet-box { width: 100%; max-width: 380px; border-radius: 20px; overflow: hidden; background: #f5f6f3; }
.sheet-head { background: #0f100e; color: #fff; padding: 14px 16px; display: flex; align-items: center; justify-content: space-between; }
.sheet-title { font-size: 15px; font-weight: 700; color: #fff; }
.sheet-close { width: 28px; height: 28px; border-radius: 999px; background: rgba(255,255,255,0.14); color: #fff; display: flex; align-items: center; justify-content: center; font-size: 13px; }
.sheet-body { padding: 16px; }
.sheet-lbl { display: block; font-size: 12px; font-weight: 600; color: #4e534b; margin: 10px 0 6px; }
.sheet-lbl:first-child { margin-top: 0; }
.sheet-input { height: 42px; padding: 0 12px; border-radius: 12px; background: #fff; border: 1px solid #dfe3da; font-size: 15px; font-weight: 700; color: #171915; display: flex; align-items: center; }
.sheet-chips { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
.sheet-chip { padding: 5px 12px; border-radius: 999px; background: #fff; border: 1px solid #d5dacd; font-size: 12px; font-weight: 600; color: #4e534b; }
.sheet-zero-row { margin-top: 12px; padding: 10px 12px; border-radius: 12px; background: #fff7e6; border: 1px solid #f2d59b; display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.sheet-zero-txt { font-size: 11.5px; color: #965d09; flex: 1; }
.sheet-hint { display: block; margin-top: 8px; font-size: 11.5px; color: #7a8075; }
.sheet-foot { padding: 10px 16px 16px; display: flex; gap: 10px; }
.sheet-cancel { flex: 1; height: 42px; border-radius: 999px; background: #eef0eb; color: #171915; font-size: 13.5px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
.sheet-save { flex: 1; height: 42px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 13.5px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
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
