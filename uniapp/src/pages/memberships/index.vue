<template>
  <view class="page m-list-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/statistics/index" />
      <text class="top-title">{{ intent === "record" ? "选择会员记一笔" : "数字会员" }}</text>
      <view class="top-right-btn touch" role="button" @click="goStats">
        <text>统计</text>
      </view>
    </view>

    <!-- 简洁轻量提醒条 -->
    <view
      v-if="intent !== 'record' && expiring && expiring.noticeCount > 0"
      class="calm-notice touch"
      @click="topExpiring && goDetail(topExpiring.id)"
    >
      <view class="notice-left">
        <view class="notice-dot" :class="{ overdue: expiring.overdueCount > 0 }" />
        <text class="notice-txt">
          {{ expiring.noticeCount }} 项待关注
          <template v-if="topExpiring">
            · {{ topExpiring.name }} {{ topExpiring.daysRemaining < 0 ? `已逾期 ${Math.abs(topExpiring.daysRemaining)} 天` : `${topExpiring.daysRemaining} 天后到期` }}
          </template>
        </text>
      </view>
      <text class="notice-go">查看 ›</text>
    </view>

    <scroll-view scroll-x class="pill-scroll" :show-scrollbar="false">
      <view class="pill-row">
        <view
          v-for="p in pills"
          :key="p.key"
          class="pill-chip touch"
          :class="{ active: activePill === p.key }"
          @click="selectPill(p.key)"
        >
          <text>{{ p.label }}</text>
        </view>
      </view>
    </scroll-view>

    <view v-if="loading" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>
    <view v-else-if="!items.length" class="state-txt">暂无数字会员，点右下角 + 添加</view>

    <view v-else class="card-list">
      <view
        v-for="item in items"
        :key="item.id"
        class="m-card touch"
        @click="onTapItem(item)"
      >
        <MembershipIconBadge :icon="item.icon" :icon-url="item.iconUrl" :name="item.name" size="md" />
        <view class="m-mid">
          <text class="m-name">{{ item.name }}</text>
          <text class="m-sub">{{ subLine(item) }}</text>
        </view>
        <view class="m-right">
          <text class="m-amt">{{ spendText(item) }}</text>
          <view class="m-badge" :class="badgeTone(item)">
            <text>{{ badgeText(item) }}</text>
          </view>
        </view>
      </view>
    </view>

    <view class="fab touch" role="button" aria-label="新增数字会员" @click="goNew">
      <text>+</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import {
  CYCLE_TEXT,
  STATUS_TEXT,
  TYPE_TEXT,
  membershipApi,
  type MembershipExpiringResponse,
  type MembershipListItem,
} from "@/services/memberships";

const intent = ref<string>("");
const activePill = ref("all");
const loading = ref(false);
const error = ref("");
const items = ref<MembershipListItem[]>([]);
const expiring = ref<MembershipExpiringResponse>();
const topExpiring = computed(() => expiring.value?.items?.[0] || null);

const pills = [
  { key: "all", label: "全部" },
  { key: "WITHIN_30", label: "30天内" },
  { key: "WITHIN_90", label: "90天内" },
  { key: "OVERDUE", label: "已过期" },
  { key: "RECURRING", label: "周期" },
  { key: "PERMANENT", label: "永久" },
  { key: "ONE_TIME", label: "一次性" },
];

function paramsForPill(key: string) {
  if (["WITHIN_30", "WITHIN_90", "OVERDUE"].includes(key)) return { expireBucket: key };
  if (["RECURRING", "PERMANENT", "ONE_TIME"].includes(key)) return { billingType: key };
  return {};
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const [page, exp] = await Promise.all([
      membershipApi.list({ page: 1, pageSize: 100, ...paramsForPill(activePill.value) }),
      membershipApi.expiring(3).catch(() => undefined),
    ]);
    items.value = page.items || [];
    expiring.value = exp;
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

function selectPill(key: string) {
  activePill.value = key;
  load();
}

function subLine(item: MembershipListItem) {
  if (item.billingType === "RECURRING") {
    const day = item.daysRemaining != null
      ? (item.daysRemaining < 0 ? `逾期${Math.abs(item.daysRemaining)}天` : `剩${item.daysRemaining}天`)
      : "未填到期";
    return `${CYCLE_TEXT[item.billingCycle]} · ${day}${item.currentExpireDate ? ` · ${item.currentExpireDate}` : ""}`;
  }
  if (item.billingType === "PERMANENT") {
    return item.longTermUntil
      ? `长效至 ${item.longTermUntil}`
      : `永久 · ${item.useMonths != null ? `已用${item.useMonths}个月` : (item.firstPurchaseDate || "已买断")}`;
  }
  return `一次性 · ${item.recordCount} 笔 · ${STATUS_TEXT[item.status]}`;
}

function spendText(item: MembershipListItem) {
  if (item.recordCount === 0) return "无流水";
  if (item.pendingFxRecordCount > 0 && item.totalSpendCny === 0) return "待折算";
  return `¥${Number(item.totalSpendCny || 0).toFixed(item.totalSpendCny % 1 ? 2 : 0)}`;
}

function badgeTone(item: MembershipListItem) {
  if (item.expireLevel === "OVERDUE" || item.expireLevel === "URGENT") return "err";
  if (item.expireLevel === "SOON_30" || item.pendingFxRecordCount > 0) return "warn";
  if (item.expireLevel === "SOON_90") return "info";
  if (item.expireLevel === "MUTED") return "muted";
  return "ok";
}

function badgeText(item: MembershipListItem) {
  if (item.expireLevel === "URGENT" && item.renewalIntent === "AUTO_RENEW") return "自动扣款";
  if (item.pendingFxRecordCount > 0) return "待折算";
  return item.categoryName || TYPE_TEXT[item.billingType];
}

function onTapItem(item: MembershipListItem) {
  if (intent.value === "record") {
    uni.navigateTo({ url: `/pages/memberships/editor?mode=record&id=${item.id}` });
    return;
  }
  goDetail(item.id);
}

const goDetail = (id: number) => uni.navigateTo({ url: `/pages/memberships/detail?id=${id}` });
const goStats = () => uni.navigateTo({ url: "/pages/memberships/stats" });
const goNew = () => uni.navigateTo({ url: "/pages/memberships/editor" });

onLoad((q) => {
  if (q?.intent) intent.value = String(q.intent);
});
onShow(() => { load(); });
onPullDownRefresh(() => { load(); });
</script>

<style scoped>
.m-list-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 96px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 18px; font-weight: 700; color: #171915; }
.top-right-btn { padding: 7px 14px; border-radius: 999px; background: #eef0eb; font-size: 12px; font-weight: 600; color: #171915; }
.calm-notice { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 14px; margin-bottom: 12px; border-radius: 14px; background: #fff; border: 1px solid #e5e8e0; }
.notice-left { display: flex; align-items: center; gap: 8px; flex: 1; min-width: 0; }
.notice-dot { width: 8px; height: 8px; border-radius: 999px; background: #f5a623; flex: 0 0 8px; }
.notice-dot.overdue { background: #d94b4b; }
.notice-txt { font-size: 12px; color: #4e534b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.notice-go { font-size: 11px; font-weight: 600; color: #171915; background: #eef0eb; padding: 4px 10px; border-radius: 999px; flex: 0 0 auto; }
.pill-scroll { width: 100%; white-space: nowrap; margin-bottom: 14px; }
.pill-row { display: inline-flex; gap: 8px; }
.pill-chip { padding: 6px 13px; border-radius: 999px; background: #fff; border: 1px solid #e5e8e0; font-size: 12px; font-weight: 600; color: #4e534b; }
.pill-chip.active { background: #0f100e; border-color: #0f100e; color: #b7ff3c; }
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.card-list { display: flex; flex-direction: column; gap: 10px; }
.m-card { display: flex; align-items: center; gap: 12px; padding: 13px 14px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; }
.m-mid { flex: 1; min-width: 0; }
.m-name { display: block; font-size: 14.5px; font-weight: 700; color: #171915; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.m-sub { display: block; margin-top: 3px; font-size: 11.5px; color: #7a8075; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.m-right { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; flex: 0 0 auto; }
.m-amt { font-size: 14px; font-weight: 700; color: #171915; }
.m-badge { padding: 2px 8px; border-radius: 999px; font-size: 10.5px; font-weight: 600; }
.m-badge.err { background: #feeaea; color: #c03636; }
.m-badge.warn { background: #fff3d9; color: #a6670b; }
.m-badge.info { background: #e2eeff; color: #1d4ed8; }
.m-badge.ok { background: #dcfaec; color: #177a49; }
.m-badge.muted { background: #eef0eb; color: #7a8075; }
.fab { position: fixed; right: 20px; bottom: calc(24px + env(safe-area-inset-bottom)); width: 52px; height: 52px; border-radius: 18px; background: #b7ff3c; color: #0f100e; display: flex; align-items: center; justify-content: center; font-size: 26px; font-weight: 700; box-shadow: 0 8px 20px rgba(15,16,14,0.16); }
</style>
