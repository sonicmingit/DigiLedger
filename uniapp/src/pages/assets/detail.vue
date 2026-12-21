<template>
  <view class="page detail">
    <view v-if="loading" class="loading">加载物品详情…</view>
    <view v-else-if="error" class="error">{{ error }}</view>
    <template v-else-if="asset">
      <view class="top">
        <PageBackButton fallback="/pages/assets/home" />
        <text class="title">物品详情</text>
        <view
          class="more touch"
          role="button"
          tabindex="0"
          aria-label="更多操作"
          @click="openMenu"
          @keyup.enter="openMenu"
          @keyup.space="openMenu"
        >
          <view class="more-dots" aria-hidden="true">
            <view /><view /><view />
          </view>
        </view>
      </view>

      <view class="hero">
        <MediaImage
          v-if="assetImages[activeImage]"
          :src="assetImages[activeImage]"
          mode="aspectFill"
          role="button"
          aria-label="查看物品大图"
          @click="previewAssetImages"
        />
        <view v-else class="hero-monogram">{{ heroInitials }}</view>
        <view class="status">{{ asset.status }}</view>
      </view>

      <scroll-view v-if="assetImages.length > 1" scroll-x class="gallery-thumbnails">
        <view class="gallery-thumbnails-row">
          <view
            v-for="(url, index) in assetImages"
            :key="url"
            role="button"
            :aria-label="index === 0 ? '查看封面' : `查看第 ${index + 1} 张图片`"
            :aria-pressed="activeImage === index"
            :class="{ selected: activeImage === index }"
            @click="activeImage = index"
          >
            <MediaImage :src="url" mode="aspectFill" />
          </view>
        </view>
      </scroll-view>

      <view class="headline">
        <view>
          <text class="name">{{ asset.name }}</text>
          <text class="meta">
            {{ asset.categoryName || asset.categoryPath || "未分类" }}
            <template v-if="asset.model"> · {{ asset.model }}</template>
          </text>
        </view>
        <text class="price">{{ money(asset.totalInvest ?? asset.totalCost) }}</text>
      </view>

      <view v-if="asset.tags?.length" class="tags">
        <text
          v-for="tag in asset.tags"
          :key="tag.id"
          :style="{ background: tag.color || 'var(--dl-accent-soft)' }"
          >{{ tag.name }}</text
        >
      </view>

      <view class="card info primary-info">
        <view>
          <text>购买日期</text>
          <text>{{ asset.purchaseDate || primaryPurchase?.purchaseDate || "—" }}</text>
        </view>
        <view>
          <text>保修到期</text>
          <text>{{ asset.warrantyExpireDate || primaryPurchase?.warrantyExpireDate || "—" }}</text>
        </view>
        <view>
          <text>使用成本</text>
          <text>{{ dailyCostLabel }}</text>
        </view>
      </view>

      <view class="card note">
        <text class="label">备注</text>
        <text class="note-body">{{ asset.notes || "暂无备注" }}</text>
      </view>

      <view class="actions">
        <button class="primary action-button" @click="edit">编辑物品</button>
        <button class="primary lime action-button" @click="changeStatus">
          变更状态
        </button>
      </view>

      <text class="section-title">成本概览</text>
      <view class="metrics">
        <view class="card">
          <text>总投入</text>
          <text>{{ money(asset.totalInvest ?? asset.totalCost) }}</text>
        </view>
        <view class="card">
          <text>日均成本</text>
          <text>{{ dailyCostLabel }}</text>
        </view>
        <view class="card">
          <text>使用天数</text>
          <text>{{ asset.useDays || 0 }} 天</text>
        </view>
        <view class="card">
          <text>最近净收入</text>
          <text>{{ money(asset.lastNetIncome) }}</text>
        </view>
      </view>

      <view v-if="asset.predecessorAsset || asset.upgradeContext?.ambiguous" class="card previous-asset">
        <text class="previous-label">上代产品</text>
        <navigator
          v-if="asset.predecessorAsset"
          class="previous-link"
          :url="`/pages/assets/detail?id=${asset.predecessorAsset.id}`"
        >
          {{ asset.predecessorAsset.name }} ›
        </navigator>
        <text v-else class="previous-muted">升级路线中的前代关系不唯一</text>
      </view>

      <text class="section-title">基础资料</text>
      <view class="card info">
        <view>
          <text>品牌</text>
          <text>{{ asset.brandName || asset.brand?.name || "—" }}</text>
        </view>
        <view>
          <text>型号</text>
          <text>{{ asset.model || "—" }}</text>
        </view>
        <view>
          <text>序列号</text>
          <text>{{ asset.serialNo || "—" }}</text>
        </view>
        <view>
          <text>配置规格</text>
          <text>{{ asset.specifications || "—" }}</text>
        </view>
        <view>
          <text>购买平台</text>
          <text>{{ primaryPurchase?.platformName || primaryPurchase?.seller || "—" }}</text>
        </view>
        <view>
          <text>手动使用时间</text>
          <text>{{ manualUseDuration || "—" }}</text>
        </view>
      </view>

      <view v-if="relatedLinks.length" class="link-list card">
        <text class="label">相关链接</text>
        <view
          v-for="link in relatedLinks"
          :key="`${link.url}-${link.description || ''}`"
          class="link-row touch"
          @click="copyLink(link.url)"
        >
          <text>{{ link.description || "链接" }}</text>
          <text>复制</text>
        </view>
      </view>

      <view class="records-heading">
        <view class="records-heading-copy">
          <text class="section-title">购买记录</text>
          <text>{{ purchaseRecords.length }} 条</text>
        </view>
        <button class="record-add touch" @click="openPurchase">＋ 添加</button>
      </view>
      <view v-if="purchaseRecords.length" class="record-list">
        <view
          v-for="record in purchaseRecords"
          :key="record.id || `${record.type}-${record.purchaseDate}`"
          class="record card"
        >
          <view class="record-title">
            <text>{{ purchaseTypeLabel(record.type) }}</text>
            <text>{{ money(record.price) }}</text>
          </view>
          <text class="record-name">{{
            record.type === "PRIMARY" ? asset.name : record.name || "未命名记录"
          }}</text>
          <view class="record-grid">
            <text>{{ record.purchaseDate || "—" }}</text>
            <text>{{ record.platformName || record.seller || "—" }}</text>
            <text>数量 {{ record.quantity || 1 }}</text>
            <text>运费 {{ money(record.shippingCost) }}</text>
          </view>
          <view class="record-actions">
            <text class="touch" @click="recordSheets?.editPurchase(record)">编辑记录</text>
            <text v-if="record.productLink" @click="copyLink(record.productLink)">复制商品链接</text>
            <text v-if="record.attachments?.length" @click="previewAttachments(record.attachments)">
              查看附件 {{ record.attachments.length }}
            </text>
          </view>
          <text v-if="record.notes" class="record-note">{{ record.notes }}</text>
        </view>
      </view>
      <view v-else class="empty-inline card">暂无购买记录</view>

      <view class="records-heading">
        <view class="records-heading-copy">
          <text class="section-title">出售记录</text>
          <text>{{ saleRecords.length }} 条</text>
        </view>
        <button
          class="record-add touch"
          :disabled="!canStartSale"
          @click="openSale"
        >
          出售向导
        </button>
      </view>
      <view v-if="saleRecords.length" class="record-list">
        <view v-for="record in saleRecords" :key="record.id" class="record card">
          <view class="record-title sale-title">
            <text>{{ record.saleScope === "ASSET" ? "主商品" : "配件" }}</text>
            <text>{{ money(record.netIncome ?? record.salePrice) }}</text>
          </view>
          <text class="record-name">{{ record.saleDate || "—" }}</text>
          <view class="record-grid">
            <text>售价 {{ money(record.salePrice) }}</text>
            <text>{{ record.platformName || record.buyer || "—" }}</text>
            <text>费用 {{ money(totalSaleFee(record)) }}</text>
            <text>使用 {{ record.useDays || 0 }} 天</text>
          </view>
          <view class="cost-line">
            <text>日均 {{ money(record.dailyUsageCost) }}</text>
            <text>月均 {{ money(record.monthlyUsageCost) }}</text>
          </view>
          <view class="record-actions">
            <text class="touch" @click="recordSheets?.editSale(record)">编辑记录</text>
          </view>
          <text
            v-if="record.attachments?.length"
            class="attachment-link"
            @click="previewAttachments(record.attachments)"
          >
            查看附件 {{ record.attachments.length }}
          </text>
          <text v-if="record.notes" class="record-note">{{ record.notes }}</text>
        </view>
      </view>
      <view v-else class="empty-inline card">暂无出售记录</view>

      <AssetRecordSheets
        ref="recordSheets"
        :asset-id="asset.id"
        :asset-status="asset.status"
        :purchases="purchaseRecords"
        :sales="saleRecords"
        @saved="load"
      />
    </template>
  </view>
</template>
<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import AssetRecordSheets from "@/components/AssetRecordSheets.vue";
import MediaImage from "@/components/MediaImage.vue";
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
  const urls = asset.value?.imageUrls?.length ? asset.value.imageUrls : [asset.value?.coverImageUrl || ""];
  return urls.filter(Boolean).map(resolveMediaUrl);
});
function previewAssetImages() {
  if (assetImages.value.length) uni.previewImage({ urls: assetImages.value, current: activeImage.value });
}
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
        new Date(a.purchaseDate || 0).getTime() -
        new Date(b.purchaseDate || 0).getTime(),
    ),
  ),
  saleRecords = computed(() =>
    [...(asset.value?.sales || [])].sort(
      (a, b) =>
        new Date(a.saleDate || 0).getTime() -
        new Date(b.saleDate || 0).getTime(),
    ),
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
  dailyCostLabel = computed(() => {
    const val = Number(asset.value?.avgCostPerDay ?? asset.value?.dailyCost ?? 0);
    return `¥ ${val.toLocaleString("zh-CN", {
      minimumFractionDigits: val % 1 ? 2 : 0,
      maximumFractionDigits: 2,
    })} / 天`;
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

const money = (n?: number) => `¥ ${Number(n || 0).toLocaleString("zh-CN")}`;
const back = () => uni.navigateBack(),
  edit = () => uni.navigateTo({ url: `/pages/assets/editor?id=${id.value}` });

async function load() {
  try {
    const [detail, categories] = await Promise.all([
      api.asset(id.value),
      api.categories().catch(() => []),
    ]);
    activeImage.value = 0;
    asset.value = {
      ...detail,
      categoryName:
        categoryPathLabel(categories, detail.categoryId) ||
        detail.categoryName,
    };
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}
const purchaseTypeLabel = (type: PurchaseRecord["type"]) =>
    type === "PRIMARY" ? "主商品" : type === "ACCESSORY" ? "配件" : "服务",
  totalSaleFee = (record: SaleRecord) =>
    Number(record.fee || 0) +
    Number(record.shippingCost || 0) +
    Number(record.otherCost || 0);
function copyLink(url: string) {
  uni.setClipboardData({ data: url });
}
function previewAttachments(attachments: string[]) {
  const resolved = resolveMediaUrls(attachments);
  if (!resolved.length) return;
  uni.showActionSheet({
    itemList: resolved.map((url, index) =>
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
function changeStatus() {
  uni.showActionSheet({
    itemList: ["使用中", "已闲置", "待出售", "已出售", "已丢弃"],
    success: async (r) => {
      if (!asset.value) return;
      const nextStatus = [
        "使用中",
        "已闲置",
        "待出售",
        "已出售",
        "已丢弃",
      ][r.tapIndex];
      await api.updateAssetStatus(id.value, nextStatus);
      asset.value.status = nextStatus;
    },
  });
}
function openMenu() {
  uni.showActionSheet({
    itemList: ["出售向导", "删除物品"],
    success: (r) => {
      if (r.tapIndex === 0) return openSale();
      if (r.tapIndex === 1) remove();
    },
  });
}
function openPurchase() {
  recordSheets.value?.openPurchase();
}
function openSale() {
  recordSheets.value?.openSale();
}
function remove() {
  uni.showModal({
    title: "删除物品",
    content: "删除后无法恢复，确认继续？",
    confirmColor: "#d33",
    success: async (r) => {
      if (r.confirm) {
        await api.deleteAsset(id.value);
        back();
      }
    },
  });
}
onLoad((q) => {
  id.value = Number(q?.id);
  load();
});
onShow(() => {
  if (asset.value) load();
});
</script>
<style scoped>
.detail {
  background: var(--dl-bg);
  padding-bottom: calc(40px + env(safe-area-inset-bottom));
}
.top {
  height: 44px;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.title {
  min-width: 0;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 24px;
  font-weight: 700;
}
.more {
  margin-left: auto;
  width: 38px;
  min-width: 38px;
  min-height: 38px;
  height: 38px;
  border-radius: 999px;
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
  background: var(--dl-text);
}
.hero {
  height: 248px;
  position: relative;
  border-radius: 28px;
  background: var(--dl-accent-soft);
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}
.hero-monogram {
  width: 184px;
  height: 184px;
  border-radius: 50%;
  background: var(--dl-accent-circle);
  color: var(--dl-text);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--font-display);
  font-size: 56px;
  font-weight: 700;
}
.gallery-thumbnails {
  margin-top: 10px;
  width: 100%;
}
.gallery-thumbnails-row {
  display: flex;
  gap: 8px;
  padding: 2px;
}
.gallery-thumbnails-row > view {
  flex: 0 0 52px;
  height: 48px;
  padding: 2px;
  border: 1px solid var(--dl-border);
  border-radius: 10px;
  background: var(--dl-card);
  overflow: hidden;
}
.gallery-thumbnails-row .selected {
  border-color: var(--dl-lime);
  border-width: 2px;
}
.status {
  position: absolute;
  right: 16px;
  top: 16px;
  min-width: 78px;
  height: 36px;
  padding: 0 18px;
  border-radius: 999px;
  background: var(--dl-black);
  color: #ffffff;
  font-size: 13px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}
.headline {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin: 22px 0 18px;
}
.headline > view {
  min-width: 0;
  flex: 1;
}
.name,
.meta {
  display: block;
}
.name {
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 24px;
  font-weight: 700;
  line-height: 1.25;
}
.meta {
  font-size: 13px;
  color: var(--dl-muted);
  margin-top: 6px;
}
.price {
  flex: 0 0 auto;
  color: var(--dl-text);
  font-family: var(--font-label);
  font-size: 18px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: -6px 0 14px;
}
.tags text {
  min-height: 28px;
  padding: 0 12px;
  border-radius: 999px;
  color: var(--dl-text);
  display: flex;
  align-items: center;
  font-size: 11px;
  font-weight: 600;
}
.info {
  padding: 16px 22px;
}
.info view {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  font-size: 14px;
}
.info view text:first-child {
  color: var(--dl-muted);
  flex: 0 0 auto;
}
.info view text:last-child {
  color: var(--dl-text);
  font-weight: 500;
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.note {
  margin-top: 14px;
  padding: 18px 22px;
  font-size: 14px;
  line-height: 1.55;
}
.label {
  display: block;
  color: var(--dl-muted);
  font-size: 13px;
  margin-bottom: 6px;
}
.note-body {
  color: var(--dl-text);
}
.actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-top: 18px;
}
.action-button {
  width: 100%;
  min-height: 52px;
  height: 52px;
  margin: 0;
  padding: 0 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 600;
  line-height: 1;
  text-align: center;
}
.section-title {
  display: block;
  margin: 26px 0 12px;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 16px;
  font-weight: 700;
}
.metrics {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.metrics .card {
  padding: 16px 18px;
  border-radius: 22px;
}
.metrics text {
  display: block;
}
.metrics text:first-child {
  color: var(--dl-muted);
  font-size: 12px;
}
.metrics text:last-child {
  margin-top: 6px;
  color: var(--dl-text);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.previous-asset {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  margin-top: 14px;
  font-size: 13px;
}
.previous-label {
  color: var(--dl-muted);
}
.previous-link {
  color: var(--dl-text);
  font-weight: 600;
}
.previous-muted {
  color: var(--dl-text-secondary);
}
.link-list {
  margin-top: 14px;
  padding: 16px 22px;
}
.link-row {
  min-height: 44px;
  justify-content: space-between;
  border-top: 1px solid var(--dl-bg);
  font-size: 13px;
}
.link-row text:last-child {
  color: var(--dl-deep-accent);
  font-weight: 600;
}
.records-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin: 24px 0 12px;
}
.records-heading-copy {
  min-width: 0;
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.records-heading .section-title {
  margin: 0;
}
.records-heading-copy > text:last-child {
  color: var(--dl-muted);
  font-size: 12px;
}
.record-add {
  min-height: 36px;
  margin: 0;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-card);
  color: var(--dl-text);
  box-shadow: var(--shadow-soft);
  font-size: 12px;
  font-weight: 600;
  line-height: 1;
}
.record-add[disabled] {
  opacity: 0.4;
}
.record {
  margin-bottom: 12px;
  padding: 18px 20px;
}
.record-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.record-title text:first-child {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--dl-accent-soft);
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 600;
}
.record-title text:last-child {
  font-size: 15px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.sale-title text:first-child {
  background: var(--dl-black);
  color: #ffffff;
}
.record-name {
  display: block;
  margin-top: 10px;
  font-size: 14px;
  font-weight: 700;
}
.record-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 7px 12px;
  margin-top: 9px;
  color: var(--dl-text-secondary);
  font-size: 12px;
}
.record-actions,
.cost-line {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 12px;
  color: var(--dl-deep-accent);
  font-size: 12px;
  font-weight: 600;
}
.cost-line {
  color: var(--dl-text-secondary);
}
.attachment-link {
  display: block;
  margin-top: 11px;
  color: var(--dl-deep-accent);
  font-size: 12px;
  font-weight: 600;
}
.record-note {
  display: block;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--dl-bg);
  color: var(--dl-text-secondary);
  font-size: 12px;
  line-height: 1.55;
}
.empty-inline {
  padding: 24px;
  color: var(--dl-muted);
  text-align: center;
  font-size: 13px;
}
</style>
