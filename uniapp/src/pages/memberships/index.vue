<template>
  <view class="page m-list-page" :class="{ 'has-dock': intent !== 'record' }">
    <view class="top-bar">
      <template v-if="intent === 'record'">
        <PageBackButton fallback="/pages/quick-add/index" />
        <text class="top-title">选择会员记一笔</text>
        <view class="top-spacer" />
      </template>
      <template v-else>
        <text class="hero-title">数字会员</text>
        <view class="top-actions">
          <view class="top-right-btn touch" role="button" @click="goStats">
            <text>统计</text>
          </view>
          <view class="icon-circle touch" role="button" tabindex="0" aria-label="偏好与连接" @click="openSettings">
            <image src="/static/icons/user.svg" mode="aspectFit" aria-hidden="true" />
          </view>
        </view>
      </template>
    </view>

    <!-- 到期提醒条：展示前 2 条摘要，点击直接按待办提醒筛选当前列表 -->
    <view
      v-if="intent !== 'record' && expiring && expiring.noticeCount > 0"
      class="calm-notice touch"
      :class="{ active: noticeOnly }"
      @click="toggleNoticeOnly"
    >
      <view class="notice-left">
        <view class="notice-dot" :class="{ overdue: expiring.overdueCount > 0 }" />
        <text class="notice-txt">
          {{ expiring.noticeCount }} 项待关注
          <template v-if="noticePreviewText"> · {{ noticePreviewText }}</template>
        </text>
      </view>
      <view class="notice-go" :class="{ active: noticeOnly }">
        <text>{{ noticeOnly ? `已筛待办 (${expiring.noticeCount}) ×` : `筛选全部 (${expiring.noticeCount})` }}</text>
      </view>
    </view>

    <view class="filter-dropdown-row">
      <picker :range="typeLabels" :value="typeIdx" @change="onTypeChange">
        <view class="filter-select" :class="{ active: typeIdx > 0 }">
          <text class="sel-txt">{{ typeIdx === 0 ? "全部类型" : typeLabels[typeIdx] }}</text>
          <text class="sel-caret">▾</text>
        </view>
      </picker>
      <picker :range="expireLabels" :value="expireIdx" @change="onExpireChange">
        <view class="filter-select" :class="{ active: expireIdx > 0 || noticeOnly }">
          <text class="sel-txt">
            {{ noticeOnly ? "待关注提醒" : (expireIdx === 0 ? "到期筛选" : expireLabels[expireIdx]) }}
          </text>
          <text class="sel-caret">▾</text>
        </view>
      </picker>
      <picker :range="categoryLabels" :value="catIdx" @change="onCatChange">
        <view class="filter-select" :class="{ active: catIdx > 0 }">
          <view class="sel-cat-inline">
            <view
              v-if="selectedCategoryColor"
              class="sel-cat-dot"
              :style="{ background: selectedCategoryColor }"
            />
            <text class="sel-txt">{{ catIdx === 0 ? "全部分类" : categoryLabels[catIdx] }}</text>
          </view>
          <text class="sel-caret">▾</text>
        </view>
      </picker>
    </view>

    <view v-if="loading" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>
    <view v-else-if="!items.length" class="state-txt">
      {{ noticeOnly ? "当前没有待关注提醒的会员" : "暂无数字会员，点右下角 + 添加" }}
    </view>

    <template v-else>
      <view class="card-list">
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
      <view v-if="hasMore" class="load-more touch" @click="loadMore">
        <text>{{ loadingMore ? "加载中…" : `加载更多（已显示 ${items.length} / ${total}）` }}</text>
      </view>
      <view v-else-if="items.length > 0" class="load-done">
        <text>已加载全部 {{ total }} 项</text>
      </view>
    </template>

    <view class="fab touch" :class="{ 'above-dock': intent !== 'record' }" role="button" aria-label="新增数字会员" @click="goNew">
      <text>+</text>
    </view>

    <BottomNav v-if="intent !== 'record'" active="memberships" />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onPullDownRefresh, onReachBottom, onShow } from "@dcloudio/uni-app";
import BottomNav from "@/components/BottomNav.vue";
import PageBackButton from "@/components/PageBackButton.vue";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import {
  CYCLE_TEXT,
  STATUS_TEXT,
  TYPE_TEXT,
  membershipApi,
  type MembershipCategory,
  type MembershipExpiringResponse,
  type MembershipListItem,
} from "@/services/memberships";

const intent = ref<string>("");
const typeIdx = ref(0);
const expireIdx = ref(0);
const catIdx = ref(0);
const pendingCategoryId = ref<number | null>(null);
const noticeOnly = ref(false);
const categories = ref<MembershipCategory[]>([]);
const loading = ref(false);
const loadingMore = ref(false);
const error = ref("");
const items = ref<MembershipListItem[]>([]);
const pageNum = ref(1);
const pageSize = 20;
const total = ref(0);
const hasMore = computed(() => items.value.length < total.value);
const expiring = ref<MembershipExpiringResponse>();

const noticePreviewText = computed(() => {
  const list = expiring.value?.items?.slice(0, 2) || [];
  if (!list.length) return "";
  return list
    .map((it) => {
      const day =
        it.daysRemaining < 0
          ? `已逾期 ${Math.abs(it.daysRemaining)} 天`
          : `${it.daysRemaining} 天后到期`;
      return `${it.name} ${day}`;
    })
    .join(" / ");
});

const typeOptions = [
  { key: "", label: "全部类型" },
  { key: "PERMANENT", label: "买断" },
  { key: "RECURRING", label: "周期" },
  { key: "ONE_TIME", label: "单次" },
  { key: "RECHARGE", label: "充值" },
];
const typeLabels = typeOptions.map((o) => o.label);

const expireOptions = [
  { key: "", label: "全部状态" },
  { key: "WITHIN_30", label: "30 天内到期" },
  { key: "WITHIN_90", label: "90 天内到期" },
  { key: "OVERDUE", label: "已过期" },
  { key: "STOPPED_LOST", label: "已停用 / 丢失" },
];
const expireLabels = expireOptions.map((o) => o.label);

const categoryLabels = computed(() => ["全部分类", ...categories.value.map((c) => c.name)]);
const selectedCategoryColor = computed(() => {
  if (catIdx.value <= 0) return "";
  return categories.value[catIdx.value - 1]?.color || "";
});

function syncPendingCategory() {
  if (pendingCategoryId.value == null || !categories.value.length) return;
  const idx = categories.value.findIndex((c) => c.id === pendingCategoryId.value);
  if (idx >= 0) {
    catIdx.value = idx + 1;
  }
  pendingCategoryId.value = null;
}

function buildFilterParams() {
  const params: Record<string, unknown> = {};
  const bt = typeOptions[typeIdx.value]?.key;
  if (bt) params.billingType = bt;
  if (noticeOnly.value) {
    params.noticeOnly = true;
  } else {
    const ex = expireOptions[expireIdx.value]?.key;
    if (ex === "WITHIN_30" || ex === "WITHIN_90" || ex === "OVERDUE") {
      params.expireBucket = ex;
    } else if (ex === "STOPPED_LOST") {
      params.statusIn = "STOPPED,LOST";
    }
  }
  if (pendingCategoryId.value != null) {
    params.categoryId = pendingCategoryId.value;
  } else if (catIdx.value > 0) {
    const cat = categories.value[catIdx.value - 1];
    if (cat) params.categoryId = cat.id;
  }
  return params;
}

async function load() {
  loading.value = true;
  error.value = "";
  pageNum.value = 1;
  try {
    const [page, exp, cats] = await Promise.all([
      membershipApi.list({ page: 1, pageSize, ...buildFilterParams() }),
      membershipApi.expiring(3).catch(() => undefined),
      categories.value.length ? Promise.resolve(categories.value) : membershipApi.categories().catch(() => []),
    ]);
    items.value = page.items || [];
    total.value = page.total || 0;
    expiring.value = exp;
    categories.value = cats;
    syncPendingCategory();
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
    uni.stopPullDownRefresh();
  }
}

async function loadMore() {
  if (loading.value || loadingMore.value || !hasMore.value) return;
  loadingMore.value = true;
  try {
    const nextPage = pageNum.value + 1;
    const page = await membershipApi.list({ page: nextPage, pageSize, ...buildFilterParams() });
    const nextItems = page.items || [];
    const seen = new Set(items.value.map((it) => it.id));
    for (const it of nextItems) {
      if (!seen.has(it.id)) items.value.push(it);
    }
    pageNum.value = nextPage;
    total.value = page.total || items.value.length;
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "加载更多失败", icon: "none" });
  } finally {
    loadingMore.value = false;
  }
}

function toggleNoticeOnly() {
  noticeOnly.value = !noticeOnly.value;
  if (noticeOnly.value) {
    expireIdx.value = 0;
  }
  load();
}

function onTypeChange(e: any) {
  typeIdx.value = Number(e?.detail?.value || 0);
  load();
}
function onExpireChange(e: any) {
  expireIdx.value = Number(e?.detail?.value || 0);
  noticeOnly.value = false;
  load();
}
function onCatChange(e: any) {
  catIdx.value = Number(e?.detail?.value || 0);
  pendingCategoryId.value = null;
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
  if (item.billingType === "RECHARGE") {
    const bal = Math.max(0, Number(item.remainingBalance ?? 0));
    return `余额 ¥${bal.toFixed(2)} · 累计 ${item.recordCount} 笔 · ${STATUS_TEXT[item.status]}`;
  }
  return `单次 · ${item.firstPurchaseDate || "已购"} · ${STATUS_TEXT[item.status]}`;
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
const openSettings = () => uni.navigateTo({ url: "/pages/settings/index" });

onLoad((q) => {
  if (q?.intent) intent.value = String(q.intent);
  if (q?.noticeOnly === "1" || q?.noticeOnly === "true") {
    noticeOnly.value = true;
  }
  if (q?.categoryId) {
    const cid = Number(q.categoryId);
    if (Number.isFinite(cid) && cid > 0) pendingCategoryId.value = cid;
  }
});
onShow(() => { load(); });
onPullDownRefresh(() => { load(); });
onReachBottom(() => { loadMore(); });
</script>

<style scoped>
.m-list-page {
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 14px) 16px calc(96px + env(safe-area-inset-bottom));
  background: #f5f6f3;
  min-height: 100vh;
}
.m-list-page.has-dock { padding-bottom: calc(168px + env(safe-area-inset-bottom)); }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 18px; font-weight: 700; color: #171915; }
.hero-title { font-size: 26px; font-weight: 700; color: #171915; }
.top-spacer { width: 44px; }
.top-actions { display: flex; align-items: center; gap: 10px; }
.top-right-btn { height: 38px; padding: 0 14px; display: flex; align-items: center; border-radius: 999px; background: #e8ebe4; font-size: 13px; font-weight: 600; color: #171915; }
.calm-notice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 14px;
  margin-bottom: 12px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e5e8e0;
  transition: background-color 0.16s ease, border-color 0.16s ease;
}
.calm-notice.active {
  background: #fffbeb;
  border-color: #f5a623;
}
.notice-left { display: flex; align-items: center; gap: 8px; flex: 1; min-width: 0; }
.notice-dot { width: 8px; height: 8px; border-radius: 999px; background: #f5a623; flex: 0 0 8px; }
.notice-dot.overdue { background: #d94b4b; }
.notice-txt { font-size: 12px; color: #4e534b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.notice-go {
  font-size: 11px;
  font-weight: 700;
  color: #171915;
  background: #eef0eb;
  padding: 5px 11px;
  border-radius: 999px;
  flex: 0 0 auto;
}
.notice-go.active {
  background: #0f100e;
  color: #b7ff3c;
}
.filter-dropdown-row { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; margin-bottom: 14px; }
.filter-select { height: 36px; padding: 0 11px; border-radius: 12px; background: #fff; border: 1px solid #e2e6dd; display: flex; align-items: center; justify-content: space-between; gap: 4px; font-size: 12px; font-weight: 600; color: #4e534b; }
.filter-select.active { background: #0f100e; border-color: #0f100e; color: #b7ff3c; }
.sel-cat-inline { display: flex; align-items: center; gap: 6px; min-width: 0; overflow: hidden; }
.sel-cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: 0 0 8px; }
.sel-txt { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sel-caret { font-size: 10px; opacity: 0.7; flex: 0 0 auto; }
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.card-list { display: grid; grid-template-columns: minmax(0, 1fr); gap: 10px; }
.m-card { display: flex; align-items: center; gap: 12px; padding: 13px 14px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; min-width: 0; }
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
.fab { position: fixed; right: 20px; bottom: calc(24px + env(safe-area-inset-bottom)); width: 52px; height: 52px; border-radius: 18px; background: #b7ff3c; color: #0f100e; display: flex; align-items: center; justify-content: center; font-size: 26px; font-weight: 700; box-shadow: 0 8px 20px rgba(15,16,14,0.16); z-index: 20; }
.fab.above-dock { bottom: calc(92px + env(safe-area-inset-bottom)); }
.load-more, .load-done { padding: 14px 0 8px; text-align: center; font-size: 12px; color: #7a8075; }
.load-more { color: #171915; font-weight: 600; }

/* Xiaomi 18 Fold 展开内屏适配（双栏网格 + 24px 中轴折痕避让） */
@media (min-width: 580px) {
  .m-list-page {
    padding-left: 24px;
    padding-right: 24px;
  }
  .card-list {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px 24px;
  }
  .fab.above-dock {
    right: 28px;
    bottom: calc(96px + env(safe-area-inset-bottom));
  }
}
@media (min-width: 860px) {
  .card-list {
    gap: 14px 28px;
  }
}
</style>
