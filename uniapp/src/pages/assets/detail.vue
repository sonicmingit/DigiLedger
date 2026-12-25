<template>
  <!-- 03.2 规格与备注 -->
  <view v-if="asset && subView === 'specs'" class="page specs-page">
    <view class="top-bar">
      <view class="icon-circle touch" role="button" tabindex="0" aria-label="返回详情" @click="subView = 'main'">
        <view class="back-chevron" />
      </view>
      <text class="top-title">规格与备注</text>
      <view class="top-spacer" />
    </view>

    <view class="kv-list">
      <view class="kv-row">
        <text class="kv-label">品牌与分类</text>
        <text class="kv-value">
          {{ [asset.brandName || asset.brand?.name, asset.categoryName || asset.categoryPath].filter(Boolean).join(" / ") || "—" }}
        </text>
      </view>
      <view class="kv-row">
        <text class="kv-label">型号</text>
        <text class="kv-value">{{ asset.model || "—" }}</text>
      </view>
      <view class="kv-row">
        <text class="kv-label">序列号</text>
        <text class="kv-value">{{ asset.serialNo || "—" }}</text>
      </view>
      <view class="kv-row">
        <text class="kv-label">规格</text>
        <text class="kv-value">{{ asset.specifications || "—" }}</text>
      </view>
      <view class="kv-row">
        <text class="kv-label">保修到期</text>
        <text class="kv-value">{{ formatDotDate(asset.warrantyExpireDate || primaryPurchase?.warrantyExpireDate) }}</text>
      </view>
      <view class="kv-row">
        <text class="kv-label">购买平台</text>
        <text class="kv-value">{{ primaryPurchase?.platformName || primaryPurchase?.seller || "—" }}</text>
      </view>
      <view v-if="manualUseDuration" class="kv-row">
        <text class="kv-label">手动使用时间</text>
        <text class="kv-value">{{ manualUseDuration }}</text>
      </view>
      <view class="kv-row">
        <text class="kv-label">标签</text>
        <text class="kv-value">{{ asset.tags?.length ? asset.tags.map((t) => t.name).join(" · ") : "—" }}</text>
      </view>
      <view
        v-for="link in relatedLinks"
        :key="`${link.url}-${link.description || ''}`"
        class="kv-row touch"
        @click="copyLink(link.url)"
      >
        <text class="kv-label">相关链接</text>
        <text class="kv-value">{{ link.description || "商品链接" }} ↗</text>
      </view>
      <view class="kv-row note-row">
        <text class="kv-label">备注</text>
        <text class="kv-value note-val">{{ asset.notes || "暂无备注" }}</text>
      </view>
    </view>
  </view>

  <!-- 05.1 收支记录 -->
  <view v-else-if="asset && subView === 'records'" class="page-flush records-page">
    <view class="records-hero">
      <view class="top-bar">
        <view class="icon-circle touch" role="button" tabindex="0" aria-label="返回详情" @click="subView = 'main'">
          <view class="back-chevron" />
        </view>
        <text class="top-title">收支记录</text>
        <text
          class="top-action touch"
          :class="{ disabled: !canStartSale }"
          role="button"
          tabindex="0"
          @click="canStartSale && openSale()"
          >出售</text
        >
      </view>

      <view class="records-summary">
        <view class="records-copy">
          <text class="records-label">累计投入</text>
          <text class="records-total">{{ money(asset.totalInvest ?? asset.totalCost) }}</text>
          <text class="records-breakdown">
            主购 {{ money(primaryTotal) }}
            <template v-if="extraTotal > 0"> + 配件/服务 {{ money(extraTotal) }}</template>
          </text>
        </view>
        <view class="records-thumb">
          <MediaImage v-if="assetImages[0]" :src="assetImages[0]" mode="aspectFill" />
          <text v-else>{{ heroInitials }}</text>
        </view>
      </view>
    </view>

    <view class="sheet-surface records-sheet">
      <text class="section-heading">购买记录（{{ purchaseRecords.length }}）</text>
      <view v-if="purchaseRecords.length" class="timeline">
        <view
          v-for="record in purchaseRecords"
          :key="record.id || `${record.type}-${record.purchaseDate}`"
          class="tl-item"
        >
          <view class="tl-rail">
            <view class="tl-dot" />
            <view class="tl-line" />
          </view>
          <view class="tl-body">
            <view class="tl-head">
              <text class="tl-name">{{
                record.type === "PRIMARY" ? asset.name : record.name || "未命名记录"
              }}</text>
              <text class="tl-amount">{{ money(record.price) }}</text>
            </view>
            <text class="tl-meta">
              {{ formatShortDate(record.purchaseDate) }} · {{ purchaseTypeLabel(record.type) }}
              <template v-if="record.platformName || record.seller">
                · {{ record.platformName || record.seller }}
              </template>
            </text>
            <view class="tl-actions">
              <text @click="recordSheets?.editPurchase(record)">编辑</text>
              <text v-if="record.productLink" @click="copyLink(record.productLink)">复制链接</text>
              <text v-if="record.attachments?.length" @click="previewAttachments(record.attachments)">
                附件 {{ record.attachments.length }}
              </text>
            </view>
            <text v-if="record.notes" class="tl-note">{{ record.notes }}</text>
          </view>
        </view>
      </view>
      <view v-else class="empty-inline">暂无购买记录</view>

      <text class="section-heading sale-heading">出售记录（{{ saleRecords.length }}）</text>
      <view v-if="saleRecords.length" class="timeline">
        <view v-for="record in saleRecords" :key="record.id" class="tl-item">
          <view class="tl-rail">
            <view class="tl-dot sale" />
            <view class="tl-line" />
          </view>
          <view class="tl-body">
            <view class="tl-head">
              <text class="tl-name">{{ record.saleScope === "ASSET" ? "出售主商品" : "出售配件" }}</text>
              <text class="tl-amount sale-amount">+{{ money(record.netIncome ?? record.salePrice) }}</text>
            </view>
            <text class="tl-meta">
              {{ formatShortDate(record.saleDate) }} · 售价 {{ money(record.salePrice) }} · 费用 {{ money(totalSaleFee(record)) }}
            </text>
            <view class="tl-actions">
              <text @click="recordSheets?.editSale(record)">编辑</text>
              <text v-if="record.attachments?.length" @click="previewAttachments(record.attachments)">
                附件 {{ record.attachments.length }}
              </text>
            </view>
            <text v-if="record.notes" class="tl-note">{{ record.notes }}</text>
          </view>
        </view>
      </view>
      <view v-else class="empty-inline">暂无出售记录</view>
    </view>

    <view class="bottom-bar white-bg">
      <button class="primary ghost left-btn" @click="openPurchase">记服务</button>
      <button class="primary right-btn" @click="openPurchase">添加配件</button>
    </view>

    <AssetRecordSheets
      ref="recordSheets"
      :asset-id="asset.id"
      :asset-status="asset.status"
      :purchases="purchaseRecords"
      :sales="saleRecords"
      @saved="load"
    />
  </view>

  <!-- 03.1 物品详情主视图 -->
  <view v-else class="page detail-page">
    <view v-if="loading" class="loading">加载物品详情…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <template v-else-if="asset">
      <view class="top-bar">
        <PageBackButton fallback="/pages/assets/home" ghost />
        <text class="top-title">物品详情</text>
        <view
          class="more-btn touch"
          role="button"
          tabindex="0"
          aria-label="更多操作"
          @click="openMenu"
        >
          <view class="more-dots" aria-hidden="true">
            <view /><view /><view />
          </view>
        </view>
      </view>

      <view class="dial-stage">
        <HoldingDial :size="248" tone="light">
          <view class="hero-media" role="button" tabindex="0" aria-label="查看物品大图" @click="previewAssetImages">
            <MediaImage v-if="assetImages[activeImage]" :src="assetImages[activeImage]" mode="aspectFill" />
            <view v-else class="hero-monogram">{{ heroInitials }}</view>
          </view>
        </HoldingDial>
        <text v-if="assetImages.length > 0" class="photo-index">
          {{ activeImage + 1 }} / {{ assetImages.length }}
        </text>
      </view>

      <scroll-view v-if="assetImages.length > 1" scroll-x class="thumb-strip">
        <view class="thumb-row">
          <view
            v-for="(url, index) in assetImages"
            :key="url"
            class="thumb-chip"
            :class="{ selected: activeImage === index }"
            @click="activeImage = index"
          >
            <MediaImage :src="url" mode="aspectFill" />
          </view>
        </view>
      </scroll-view>

      <view class="headline">
        <text class="item-name">{{ asset.name }}</text>
        <view class="status-badge touch" role="button" tabindex="0" @click="changeStatus">
          <text>{{ asset.status || "使用中" }}</text>
        </view>
      </view>
      <text class="item-sub">{{ headerSubtitle }}</text>

      <view class="metrics-strip">
        <view class="metric-col">
          <text class="metric-label">总投入</text>
          <text class="metric-val">{{ money(asset.totalInvest ?? asset.totalCost) }}</text>
        </view>
        <view class="metric-col">
          <text class="metric-label">日均成本</text>
          <text class="metric-val">{{ dailyCostShort }}</text>
        </view>
        <view class="metric-col">
          <text class="metric-label">已用天数</text>
          <text class="metric-val">{{ asset.useDays || 0 }}</text>
        </view>
      </view>

      <view class="nav-rows">
        <view class="kv-row touch" role="button" tabindex="0" @click="subView = 'specs'">
          <text class="kv-label">规格与备注</text>
          <view class="row-right">
            <text class="kv-value">序列号、链接和标签</text>
            <view class="chevron-right" />
          </view>
        </view>

        <view
          v-if="asset.predecessorAsset || asset.upgradeContext?.ambiguous"
          class="kv-row touch"
          role="button"
          tabindex="0"
          @click="openPredecessor"
        >
          <text class="kv-label">升级前代</text>
          <view class="row-right">
            <text class="kv-value">{{ asset.predecessorAsset?.name || "前代关系不唯一" }}</text>
            <view v-if="asset.predecessorAsset" class="chevron-right" />
          </view>
        </view>

        <view v-if="asset.lastNetIncome" class="kv-row">
          <text class="kv-label">最近出售净收入</text>
          <text class="kv-value">{{ money(asset.lastNetIncome) }}</text>
        </view>
      </view>

      <view class="bottom-bar white-bg">
        <button class="primary ghost left-btn" @click="edit">编辑</button>
        <button class="primary right-btn" @click="subView = 'records'">
          收支记录 · {{ totalRecordCount }} 笔
        </button>
      </view>

      <AssetRecordSheets
        ref="recordSheets"
        :asset-id="asset.id"
        :asset-status="asset.status"
        :purchases="purchaseRecords"
        :sales="saleRecords"
        @saved="load"
      />
    </template>

    <DlConfirmModal
      :visible="deleteOpen"
      title="删除物品"
      message="删除后无法恢复，确认继续？"
      tone="danger"
      confirm-text="确认删除"
      :loading="deleting"
      @cancel="deleteOpen = false"
      @confirm="confirmRemove"
    />
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import HoldingDial from "@/components/HoldingDial.vue";
import AssetRecordSheets from "@/components/AssetRecordSheets.vue";
import MediaImage from "@/components/MediaImage.vue";
import DlConfirmModal from "@/components/DlConfirmModal.vue";
import {
  api,
  type Asset,
  type PurchaseRecord,
  type SaleRecord,
} from "@/services/api";
import { resolveMediaUrl, resolveMediaUrls } from "@/services/media";
import { categoryPathLabel } from "@/utils/dictionaries";

const id = ref(0),
  asset = ref<Asset>(),
  subView = ref<"main" | "specs" | "records">("main"),
  pendingOpen = ref<"" | "records" | "sale">(""),
  loading = ref(true),
  error = ref(""),
  recordSheets = ref<{
    openPurchase: () => void;
    openSale: () => void;
    editPurchase: (record: PurchaseRecord) => void;
    editSale: (record: SaleRecord) => void;
  }>();
const activeImage = ref(0);

const assetImages = computed(() => {
  const urls = asset.value?.imageUrls?.length
    ? asset.value.imageUrls
    : [asset.value?.coverImageUrl || ""];
  return urls.filter(Boolean).map(resolveMediaUrl);
});

const heroInitials = computed(() => {
  const last = asset.value?.name.trim().split(/\s+/).pop() || "";
  const latin = last.replace(/[^A-Za-z]/g, "");
  return (latin || asset.value?.name || "--").slice(0, 2).toUpperCase();
});

const primaryPurchase = computed(() =>
    asset.value?.purchases?.find((record) => record.type === "PRIMARY"),
  ),
  purchaseRecords = computed(() =>
    [...(asset.value?.purchases || [])].sort(
      (a, b) =>
        new Date(b.purchaseDate || 0).getTime() -
        new Date(a.purchaseDate || 0).getTime(),
    ),
  ),
  saleRecords = computed(() =>
    [...(asset.value?.sales || [])].sort(
      (a, b) =>
        new Date(b.saleDate || 0).getTime() -
        new Date(a.saleDate || 0).getTime(),
    ),
  ),
  totalRecordCount = computed(
    () => purchaseRecords.value.length + saleRecords.value.length,
  ),
  primaryTotal = computed(() =>
    purchaseRecords.value
      .filter((r) => r.type === "PRIMARY")
      .reduce((sum, r) => sum + Number(r.price || 0) + Number(r.shippingCost || 0), 0),
  ),
  extraTotal = computed(() =>
    purchaseRecords.value
      .filter((r) => r.type !== "PRIMARY")
      .reduce((sum, r) => sum + Number(r.price || 0) + Number(r.shippingCost || 0), 0),
  ),
  relatedLinks = computed(() => [
    ...(primaryPurchase.value?.productLink
      ? [{ url: primaryPurchase.value.productLink, description: "购买链接" }]
      : []),
    ...(asset.value?.relatedLinks || []),
  ]),
  manualUseDuration = computed(() => {
    const total = Number(asset.value?.manualUseMonths || 0);
    if (!total) return "";
    const years = Math.floor(total / 12),
      months = total % 12;
    return `${years ? `${years} 年` : ""}${months ? `${months} 个月` : ""}`;
  }),
  dailyCostShort = computed(() => {
    const val = Number(asset.value?.avgCostPerDay ?? asset.value?.dailyCost ?? 0);
    return `¥${val.toLocaleString("zh-CN", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    })}`;
  }),
  headerSubtitle = computed(() => {
    if (!asset.value) return "";
    const date = asset.value.purchaseDate || primaryPurchase.value?.purchaseDate;
    return [
      asset.value.brandName || asset.value.brand?.name,
      asset.value.model || asset.value.categoryName,
      date ? `${formatDotDate(date)} 购入` : "",
    ]
      .filter(Boolean)
      .join(" · ");
  }),
  canStartSale = computed(() => {
    if (!asset.value) return false;
    if (asset.value.status !== "已出售") return true;
    const soldPurchaseIds = new Set(
      saleRecords.value
        .filter((record) => record.saleScope === "ACCESSORY")
        .map((record) => record.purchaseId),
    );
    return purchaseRecords.value.some(
      (record) =>
        record.type === "ACCESSORY" &&
        record.id != null &&
        !soldPurchaseIds.has(record.id),
    );
  });

const money = (n?: number) => `¥${Number(n || 0).toLocaleString("zh-CN")}`;
const formatDotDate = (d?: string) => (d ? d.slice(0, 10).replace(/-/g, ".") : "—");
const formatShortDate = (d?: string) => (d ? d.slice(5, 10).replace(/-/g, ".") : "—");
const purchaseTypeLabel = (type: PurchaseRecord["type"]) =>
  type === "PRIMARY" ? "主购" : type === "ACCESSORY" ? "配件" : "服务";
const totalSaleFee = (record: SaleRecord) =>
  Number(record.fee || 0) + Number(record.shippingCost || 0) + Number(record.otherCost || 0);

function previewAssetImages() {
  if (assetImages.value.length)
    uni.previewImage({ urls: assetImages.value, current: activeImage.value });
}
function copyLink(url: string) {
  uni.setClipboardData({ data: url });
}
function previewAttachments(attachments: string[]) {
  const resolved = resolveMediaUrls(attachments);
  if (!resolved.length) return;
  uni.showActionSheet({
    itemList: resolved.map(
      (url, index) =>
        `${index + 1}. ${/\.(png|jpe?g|gif|webp)(\?|$)/i.test(url) ? "查看图片" : "复制文件地址"}`,
    ),
    success: (result) => {
      const url = resolved[result.tapIndex];
      if (/\.(png|jpe?g|gif|webp)(\?|$)/i.test(url)) {
        uni.previewImage({ urls: [url], current: url });
      } else {
        copyLink(url);
      }
    },
  });
}
function openPredecessor() {
  if (asset.value?.predecessorAsset) {
    uni.navigateTo({ url: `/pages/assets/detail?id=${asset.value.predecessorAsset.id}` });
  }
}
function changeStatus() {
  const list = ["使用中", "已闲置", "待出售", "已出售", "已丢弃"];
  uni.showActionSheet({
    itemList: list,
    success: async (r) => {
      if (!asset.value) return;
      const nextStatus = list[r.tapIndex];
      await api.updateAssetStatus(id.value, nextStatus);
      asset.value.status = nextStatus;
    },
  });
}
function openMenu() {
  uni.showActionSheet({
    itemList: ["变更状态", "编辑物品", "出售向导", "删除物品"],
    success: (r) => {
      if (r.tapIndex === 0) return changeStatus();
      if (r.tapIndex === 1) return edit();
      if (r.tapIndex === 2) return openSale();
      if (r.tapIndex === 3) return remove();
    },
  });
}
const back = () => uni.navigateBack(),
  edit = () => uni.navigateTo({ url: `/pages/assets/editor?id=${id.value}` }),
  openPurchase = () => recordSheets.value?.openPurchase(),
  openSale = () => recordSheets.value?.openSale();

const deleteOpen = ref(false),
  deleting = ref(false);

function remove() {
  deleteOpen.value = true;
}

async function confirmRemove() {
  deleting.value = true;
  try {
    await api.deleteAsset(id.value);
    deleteOpen.value = false;
    back();
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "删除失败", icon: "none" });
  } finally {
    deleting.value = false;
  }
}

async function load() {
  try {
    const [detailData, categories] = await Promise.all([
      api.asset(id.value),
      api.categories().catch(() => []),
    ]);
    activeImage.value = 0;
    asset.value = {
      ...detailData,
      categoryName:
        categoryPathLabel(categories, detailData.categoryId) ||
        detailData.categoryName,
    };
    if (pendingOpen.value === "records") {
      subView.value = "records";
      pendingOpen.value = "";
    } else if (pendingOpen.value === "sale") {
      pendingOpen.value = "";
      setTimeout(() => recordSheets.value?.openSale(), 120);
    }
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

onLoad((q) => {
  id.value = Number(q?.id);
  if (q?.open === "records" || q?.open === "sale") pendingOpen.value = q.open;
  load();
});
onShow(() => {
  if (asset.value) load();
});
</script>
<style scoped>
.detail-page {
  background: var(--dl-white);
  padding-bottom: calc(108px + env(safe-area-inset-bottom));
}
.specs-page {
  background: var(--dl-bg);
  padding-bottom: calc(40px + env(safe-area-inset-bottom));
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.top-action {
  min-width: 44px;
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 600;
}
.top-action.disabled {
  opacity: 0.4;
}
.back-chevron {
  width: 9px;
  height: 9px;
  margin-left: 3px;
  border-bottom: 1.8px solid var(--dl-ink);
  border-left: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
.more-btn {
  width: 44px;
  min-width: 44px;
  height: 44px;
}
.more-dots {
  display: flex;
  align-items: center;
  gap: 4px;
}
.more-dots > view {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--dl-ink);
}
.dial-stage {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 6px 0 10px;
}
.hero-media {
  width: 176px;
  height: 176px;
  border-radius: 50%;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.hero-monogram {
  width: 164px;
  height: 164px;
  border-radius: 50%;
  background: var(--dl-accent-soft);
  color: var(--dl-ink);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 48px;
  font-weight: 700;
}
.photo-index {
  position: absolute;
  right: 8px;
  bottom: 22px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 12px;
  font-weight: 700;
}
.thumb-strip {
  width: 100%;
  margin-bottom: 8px;
}
.thumb-row {
  display: flex;
  justify-content: center;
  gap: 8px;
  padding: 2px;
}
.thumb-chip {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  overflow: hidden;
  border: 2px solid transparent;
  background: var(--dl-bg);
}
.thumb-chip.selected {
  border-color: var(--dl-lime);
}
.headline {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.item-name {
  flex: 1;
  min-width: 0;
  color: var(--dl-ink);
  font-size: 26px;
  font-weight: 700;
  line-height: 1.2;
}
.status-badge {
  flex: 0 0 auto;
  min-height: 30px;
  height: 30px;
  padding: 0 12px;
  border-radius: 10px;
  background: var(--dl-lime);
  color: var(--dl-ink);
  font-size: 12px;
  font-weight: 700;
}
.item-sub {
  display: block;
  margin-top: 6px;
  color: var(--dl-text-secondary);
  font-size: 14px;
}
.metrics-strip {
  margin: 26px 0 20px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}
.metric-col {
  min-width: 0;
}
.metric-label,
.metric-val {
  display: block;
}
.metric-label {
  color: var(--dl-muted);
  font-size: 12px;
}
.metric-val {
  margin-top: 6px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 22px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nav-rows {
  margin-top: 6px;
}
.row-right {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.kv-list {
  margin-top: 4px;
}
.note-row {
  align-items: flex-start;
  padding: 16px 0;
}
.note-val {
  white-space: normal;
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
  display: flex;
  gap: 12px;
  transform: translateX(-50%);
}
.bottom-bar.white-bg {
  background: var(--dl-white);
}
.left-btn {
  width: 114px;
  flex: 0 0 114px;
}
.right-btn {
  flex: 1;
}

/* 05.1 收支记录 */
.records-page {
  background: var(--dl-accent-soft);
}
.records-hero {
  background: var(--dl-accent-soft);
  padding: calc(max(var(--status-bar-height, 0px), 12px) + 12px) 20px 32px;
}
.records-summary {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}
.records-copy {
  flex: 1;
  min-width: 0;
}
.records-label,
.records-total,
.records-breakdown {
  display: block;
}
.records-label {
  color: var(--dl-ink);
  font-size: 13px;
  opacity: 0.78;
}
.records-total {
  margin-top: 6px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 38px;
  font-weight: 700;
  line-height: 1.08;
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}
.records-breakdown {
  margin-top: 10px;
  color: var(--dl-ink);
  font-size: 13px;
}
.records-thumb {
  width: 96px;
  height: 96px;
  flex: 0 0 96px;
  border-radius: 24px;
  background: rgba(255, 255, 255, 0.55);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26px;
  font-weight: 700;
}
.records-sheet {
  margin-top: -12px;
  padding-bottom: calc(108px + env(safe-area-inset-bottom));
}
.section-heading {
  display: block;
  margin-bottom: 14px;
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.sale-heading {
  margin-top: 24px;
}
.timeline {
  display: flex;
  flex-direction: column;
}
.tl-item {
  display: flex;
  gap: 14px;
}
.tl-rail {
  width: 14px;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding-top: 6px;
}
.tl-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--dl-ink);
  flex: 0 0 10px;
}
.tl-dot.sale {
  background: var(--dl-success);
}
.tl-line {
  width: 1.5px;
  flex: 1;
  min-height: 28px;
  background: var(--dl-border);
  margin: 4px 0;
}
.tl-item:last-child .tl-line {
  display: none;
}
.tl-body {
  flex: 1;
  min-width: 0;
  padding-bottom: 20px;
}
.tl-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}
.tl-name {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
}
.tl-amount {
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.sale-amount {
  color: var(--dl-success);
}
.tl-meta {
  display: block;
  margin-top: 5px;
  color: var(--dl-muted);
  font-size: 13px;
}
.tl-actions {
  margin-top: 8px;
  display: flex;
  gap: 14px;
  color: var(--dl-deep-accent);
  font-size: 12px;
  font-weight: 600;
}
.tl-note {
  display: block;
  margin-top: 6px;
  color: var(--dl-text-secondary);
  font-size: 12px;
}
.empty-inline {
  padding: 20px 0;
  color: var(--dl-muted);
  font-size: 13px;
}
</style>
