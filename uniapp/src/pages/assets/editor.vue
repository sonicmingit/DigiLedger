<template>
  <view class="page editor">
    <view class="top">
      <PageBackButton fallback="/pages/assets/home" />
      <text class="title">{{ id ? "编辑物品" : "新增物品" }}</text>
    </view>
    <view
      class="cover touch"
      role="button"
      tabindex="0"
      aria-label="添加封面图"
      @click="chooseImage"
      @keyup.enter="chooseImage"
      @keyup.space="chooseImage"
    >
      <MediaImage
        v-if="form.coverImageUrl"
        :src="resolveMediaUrl(form.coverImageUrl)"
        mode="aspectFill"
      />
      <template v-else>
        <image
          class="image-icon"
          src="/static/icons/image.svg"
          aria-hidden="true"
        />
        <text class="cover-title">添加封面图</text>
        <text class="hint">支持 JPG / PNG，建议 1:1</text>
      </template>
      <text v-if="form.coverImageUrl" class="cover-action">添加图片</text>
    </view>
    <view v-if="form.imageUrls?.length" class="gallery-editor">
      <view v-for="(url, index) in form.imageUrls" :key="url" class="gallery-card">
        <MediaImage :src="resolveMediaUrl(url)" mode="aspectFill" @click="previewGallery(index)" />
        <view class="gallery-actions">
          <text v-if="url === form.coverImageUrl" class="cover-flag">封面</text>
          <text v-else role="button" @click="form.coverImageUrl = url">设为封面</text>
          <text role="button" class="remove-flag" @click="removeGalleryImage(url)">移除</text>
        </view>
      </view>
    </view>

    <view class="field">
      <text>物品名称 *</text>
      <input v-model="form.name" placeholder="请输入物品名称" />
    </view>
    <view class="field">
      <text>分类 *</text>
      <TreeSelect
        :model-value="form.categoryId || undefined"
        :nodes="categoryTree"
        placeholder="请选择分类"
        clear-label="清除分类"
        search-placeholder="搜索分类"
        @update:model-value="setCategory"
      />
    </view>
    <view class="field">
      <text>购买日期</text>
      <input
        :value="form.purchaseDate"
        type="date"
        aria-label="购买日期"
        @input="form.purchaseDate = $event.detail.value"
      />
    </view>
    <view class="field">
      <text>购买金额</text>
      <input
        :value="cost"
        type="text"
        inputmode="decimal"
        maxlength="12"
        placeholder="¥ 0.00"
        @input="onCostInput"
        @blur="normalizeCost"
      />
    </view>
    <view class="field">
      <text>当前状态</text>
      <view class="states" :class="{ compact: states.length === 3 }">
        <view
          v-for="s in states"
          :key="s"
          class="pill"
          :class="{ active: form.status === s }"
          role="button"
          tabindex="0"
          :aria-pressed="form.status === s"
          @click="form.status = s"
          @keyup.enter="form.status = s"
          @keyup.space="form.status = s"
          >{{ s }}</view
        >
      </view>
    </view>

    <text class="section-title">更多资料</text>
    <view class="field">
      <text>品牌</text>
      <picker :range="brands" range-key="name" @change="pickBrand">
        <view class="picker">{{ brandName || "请选择品牌" }}</view>
      </picker>
    </view>
    <view class="field">
      <text>型号</text>
      <input v-model="form.model" placeholder="例如 WH-1000XM5" />
    </view>
    <view class="field">
      <text>序列号</text>
      <input v-model="form.serialNo" placeholder="选填" />
    </view>
    <view class="field">
      <text>配置规格</text>
      <textarea v-model="form.specifications" placeholder="CPU、内存、存储等，可自由填写" />
    </view>
    <view class="field">
      <text>标签</text>
      <TreeSelect
        :model-value="form.tagIds || []"
        :nodes="tagTree"
        multiple
        placeholder="请选择标签"
        clear-label="清除标签"
        search-placeholder="搜索标签"
        @update:model-value="setTags"
      />
    </view>

    <text class="section-title">购买补充</text>
    <view class="field">
      <text>购买平台</text>
      <picker
        :range="platformOptions"
        range-key="name"
        @change="pickPurchasePlatform"
      >
        <view class="picker">{{ purchasePlatformName }}</view>
      </picker>
    </view>
    <view class="field">
      <text>卖家 / 店铺</text>
      <input v-model="primarySeller" placeholder="选填" />
    </view>
    <view class="warranty-grid">
      <view class="field">
        <text>运费</text>
        <input :value="primaryShipping" type="text" inputmode="decimal" placeholder="0.00" @input="onShippingInput" />
      </view>
      <view class="field">
        <text>数量</text>
        <input v-model="primaryQuantity" type="number" inputmode="numeric" placeholder="1" />
      </view>
    </view>
    <view class="warranty-grid">
      <view class="field">
        <text>质保时间</text>
        <view class="unit-input">
          <input
            :value="warrantyMonths"
            type="text"
            inputmode="numeric"
            maxlength="3"
            placeholder="0"
            aria-label="质保时间（月）"
            @input="onWarrantyInput"
          />
          <text>个月</text>
        </view>
      </view>
      <view class="field">
        <text>质保到期</text>
        <view class="computed-date" aria-live="polite">{{
          warrantyExpireDate || "—"
        }}</view>
      </view>
    </view>
    <view class="field">
      <text>购买链接</text>
      <input
        v-model="purchaseLink"
        type="text"
        inputmode="url"
        maxlength="1000"
        placeholder="粘贴商品页面链接"
      />
    </view>
    <view class="field">
      <text>购买备注</text>
      <textarea v-model="primaryNotes" placeholder="订单或购买说明" />
    </view>
    <view class="field">
      <text>购买附件</text>
      <button class="attachment-add" type="button" @click="addPrimaryAttachments">
        添加图片或文件（单个不超过 5 MB）
      </button>
      <view v-for="(url, index) in primaryAttachments" :key="`${url}-${index}`" class="attachment-item">
        <text>附件 {{ index + 1 }}</text>
        <text class="touch" @click="primaryAttachments.splice(index, 1)">移除</text>
      </view>
    </view>

    <text class="section-title">使用与备注</text>
    <view class="warranty-grid">
      <view class="field">
        <text>停用日期</text>
        <input v-model="form.retiredDate" type="date" />
      </view>
      <view class="field">
        <text>已使用月数</text>
        <input :value="form.manualUseMonths == null ? '' : String(form.manualUseMonths)" type="number" inputmode="numeric" placeholder="选填" @input="onUseMonthsInput" />
      </view>
    </view>
    <view class="field">
      <text>其他相关链接</text>
      <view v-for="(link, index) in form.relatedLinks" :key="index" class="related-link">
        <input v-model="link.url" inputmode="url" placeholder="https://" />
        <input v-model="link.description" placeholder="说明（选填）" />
        <text class="touch" @click="form.relatedLinks?.splice(index, 1)">移除</text>
      </view>
      <button class="attachment-add" type="button" @click="form.relatedLinks?.push({ url: '', description: '' })">
        ＋ 添加链接
      </button>
    </view>
    <view class="field">
      <text>备注</text>
      <textarea v-model="form.notes" placeholder="记录保管位置或使用情况" />
    </view>

    <view class="save-bar">
      <button
        class="primary submit"
        :loading="saving"
        :disabled="saving || uploadingImages"
        @click="submit"
      >
        保存物品
      </button>
      <text class="save-hint">必填字段用于统计与筛选，其余信息可稍后补充</text>
    </view>
  </view>
</template>
<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import TreeSelect from "@/components/TreeSelect.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  api,
  type AssetPayload,
  type CategoryNode,
  type DictionaryBrand,
  type DictionaryPlatform,
  type DictionaryTag,
  type PurchaseRecord,
} from "@/services/api";
import { checkUploadSize, uploadFile } from "@/services/http";
import { chooseAndUploadAttachments } from "@/services/attachments";
import { resolveMediaUrl } from "@/services/media";

const id = ref(0),
  saving = ref(false),
  cost = ref(""),
  warrantyMonths = ref(""),
  purchaseLink = ref(""),
  primarySeller = ref(""),
  primaryShipping = ref(""),
  primaryQuantity = ref("1"),
  primaryNotes = ref(""),
  primaryAttachments = ref<string[]>([]),
  purchasePlatformId = ref<number>(),
  categoryTree = ref<CategoryNode[]>([]),
  brands = ref<DictionaryBrand[]>([]),
  platforms = ref<DictionaryPlatform[]>([]),
  tagTree = ref<DictionaryTag[]>([]);
const existingPurchases = ref<PurchaseRecord[]>([]);
const uploadingImages = ref(false);
const MAX_ASSET_IMAGES = 30;
const today = new Date().toISOString().slice(0, 10);
const form = reactive<AssetPayload>({
  name: "",
  categoryId: 0,
  status: "使用中",
  purchaseDate: today,
  coverImageUrl: "",
  imageUrls: [],
  model: "",
  serialNo: "",
  specifications: "",
  relatedLinks: [],
  notes: "",
  tagIds: [],
});
const states = computed(() =>
  id.value
    ? ["使用中", "已闲置", "待出售", "已出售", "已丢弃"]
    : ["使用中", "已闲置", "待出售"],
);
const brandName = computed(
    () => brands.value.find((x) => x.id === form.brandId)?.name || "",
  ),
  platformOptions = computed(() => [
    { id: 0, name: "未选择" },
    ...platforms.value,
  ]),
  purchasePlatformName = computed(
    () =>
      platforms.value.find((item) => item.id === purchasePlatformId.value)
        ?.name || "请选择平台",
  ),
  warrantyExpireDate = computed(() =>
    calculateWarrantyExpireDate(form.purchaseDate || "", warrantyMonths.value),
  );
function setCategory(value: number | number[] | undefined) {
  form.categoryId = typeof value === "number" ? value : 0;
}
function pickBrand(e: any) {
  form.brandId = brands.value[Number(e.detail.value)]?.id;
}
function pickPurchasePlatform(e: any) {
  purchasePlatformId.value =
    platformOptions.value[Number(e.detail.value)]?.id || undefined;
}
function setTags(value: number | number[] | undefined) {
  form.tagIds = Array.isArray(value) ? value : [];
}
function cleanMoney(value: string) {
  const cleaned = value.replace(/[^\d.]/g, "");
  const point = cleaned.indexOf(".");
  const integer = (point === -1 ? cleaned : cleaned.slice(0, point))
    .replace(/^0+(?=\d)/, "")
    .slice(0, 9);
  if (point === -1) return integer;
  const decimal = cleaned.slice(point + 1).replace(/\./g, "").slice(0, 2);
  return `${integer || "0"}.${decimal}`;
}
function onCostInput(event: any) {
  cost.value = cleanMoney(String(event.detail?.value ?? ""));
  return cost.value;
}
function onShippingInput(event: any) {
  primaryShipping.value = cleanMoney(String(event.detail?.value ?? ""));
  return primaryShipping.value;
}
function onUseMonthsInput(event: any) {
  const value = String(event.detail?.value ?? "").replace(/\D/g, "");
  form.manualUseMonths = value ? Number(value) : undefined;
  return value;
}
async function addPrimaryAttachments() {
  await chooseAndUploadAttachments(10 - primaryAttachments.value.length, (url) => primaryAttachments.value.push(url));
}
function normalizeCost() {
  cost.value = cleanMoney(cost.value);
}
function onWarrantyInput(event: any) {
  warrantyMonths.value = String(event.detail?.value ?? "")
    .replace(/\D/g, "")
    .slice(0, 3);
  return warrantyMonths.value;
}
function calculateWarrantyExpireDate(date: string, monthsValue: string) {
  const months = Number(monthsValue);
  const matched = /^(\d{4})-(\d{2})-(\d{2})$/.exec(date);
  if (!matched || !Number.isInteger(months) || months <= 0) return "";
  const year = Number(matched[1]);
  const monthIndex = Number(matched[2]) - 1;
  const day = Number(matched[3]);
  const targetStart = new Date(Date.UTC(year, monthIndex + months, 1));
  const targetYear = targetStart.getUTCFullYear();
  const targetMonth = targetStart.getUTCMonth();
  const lastDay = new Date(
    Date.UTC(targetYear, targetMonth + 1, 0),
  ).getUTCDate();
  return `${targetYear}-${String(targetMonth + 1).padStart(2, "0")}-${String(
    Math.min(day, lastDay),
  ).padStart(2, "0")}`;
}
function inferWarrantyMonths(startDate: string, expireDate: string) {
  const start = /^(\d{4})-(\d{2})-(\d{2})$/.exec(startDate);
  const expire = /^(\d{4})-(\d{2})-(\d{2})$/.exec(expireDate);
  if (!start || !expire) return "";
  const months =
    (Number(expire[1]) - Number(start[1])) * 12 +
    Number(expire[2]) -
    Number(start[2]);
  return months > 0 ? String(months) : "";
}
function back() {
  uni.navigateBack();
}
async function chooseImage() {
  if (uploadingImages.value) return;
  const remaining = MAX_ASSET_IMAGES - (form.imageUrls?.length || 0);
  if (!remaining) {
    uni.showToast({ title: `最多添加 ${MAX_ASSET_IMAGES} 张图片`, icon: "none" });
    return;
  }
  const source = await new Promise<"camera" | "album" | null>((resolve) => {
    uni.showActionSheet({
      itemList: ["拍照", "从相册选择"],
      success: (result) => resolve(result.tapIndex === 0 ? "camera" : "album"),
      fail: () => resolve(null),
    });
  });
  if (!source) return;
  const r = await uni.chooseImage({
    count: source === "camera" ? 1 : Math.min(remaining, 9),
    sizeType: ["compressed"],
    sourceType: [source],
  }).catch(() => null);
  if (!r) return;
  uploadingImages.value = true;
  uni.showLoading({ title: "上传中" });
  const results = await Promise.allSettled(r.tempFilePaths.map(async (path, index) => {
    const size = r.tempFiles[index]?.size;
    checkUploadSize(size);
    return uploadFile(path, undefined, size);
  }));
  uni.hideLoading();
  uploadingImages.value = false;
  const added = results.flatMap(result => result.status === "fulfilled" ? [result.value.url] : []);
  form.imageUrls = [...new Set([...(form.imageUrls || []), ...added])];
  if (!form.coverImageUrl) form.coverImageUrl = form.imageUrls[0];
  const failure = results.find(result => result.status === "rejected");
  if (failure) {
    uni.showToast({ title: failure.reason.message || "部分图片上传失败", icon: "none" });
  }
}
function previewGallery(index: number) {
  const urls = (form.imageUrls || []).map(resolveMediaUrl);
  uni.previewImage({ urls, current: index });
}
function removeGalleryImage(url: string) {
  form.imageUrls = (form.imageUrls || []).filter(image => image !== url);
  if (form.coverImageUrl === url) form.coverImageUrl = form.imageUrls[0];
}
async function submit() {
  if (!form.name.trim() || !form.categoryId)
    return uni.showToast({ title: "请填写名称并选择分类", icon: "none" });
  saving.value = true;
  const amount = Number(cost.value || 0);
  const originalPrimary = existingPurchases.value.find(
    (purchase) => purchase.type === "PRIMARY",
  );
  const serializePurchase = (
    purchase: PurchaseRecord,
  ): NonNullable<AssetPayload["purchases"]>[number] => ({
    id: purchase.id,
    type: purchase.type,
    name: purchase.name || undefined,
    platformId: purchase.platformId,
    seller: purchase.seller || undefined,
    price: Number(purchase.price || 0),
    shippingCost: purchase.shippingCost,
    purchaseDate: purchase.purchaseDate,
    quantity: purchase.quantity || 1,
    warrantyMonths: purchase.warrantyMonths,
    warrantyExpireDate: purchase.warrantyExpireDate || undefined,
    productLink: purchase.productLink || undefined,
    attachments: purchase.attachments,
    notes: purchase.notes || undefined,
  });
  const primaryPurchase: NonNullable<AssetPayload["purchases"]>[number] = {
    ...(originalPrimary
      ? serializePurchase(originalPrimary)
      : {
          type: "PRIMARY",
          price: 0,
          purchaseDate: form.purchaseDate || today,
          quantity: 1,
        }),
    platformId: purchasePlatformId.value,
    seller: primarySeller.value.trim() || undefined,
    price: amount,
    shippingCost: Number(primaryShipping.value || 0),
    quantity: Math.max(1, Number(primaryQuantity.value || 1)),
    purchaseDate: form.purchaseDate || today,
    warrantyMonths: warrantyMonths.value
      ? Number(warrantyMonths.value)
      : undefined,
    warrantyExpireDate: warrantyExpireDate.value || undefined,
    productLink: purchaseLink.value.trim() || undefined,
    attachments: [...primaryAttachments.value],
    notes: primaryNotes.value.trim() || undefined,
  };
  const payload: AssetPayload = {
    name: form.name.trim(),
    categoryId: form.categoryId,
    brandId: form.brandId || undefined,
    model: form.model?.trim() || undefined,
    serialNo: form.serialNo?.trim() || undefined,
    specifications: form.specifications?.trim() || "",
    status: form.status,
    purchaseDate: form.purchaseDate || undefined,
    retiredDate: form.retiredDate || undefined,
    coverImageUrl: form.coverImageUrl || undefined,
    imageUrls: form.imageUrls,
    relatedLinks: (form.relatedLinks || []).filter(link => link.url.trim()).map(link => ({ url: link.url.trim(), description: link.description?.trim() || undefined })),
    manualUseMonths: form.manualUseMonths,
    notes: form.notes?.trim() || undefined,
    tagIds: [...(form.tagIds || [])],
    purchases: [
      primaryPurchase,
      ...existingPurchases.value
        .filter((purchase) => purchase.type !== "PRIMARY")
        .map(serializePurchase),
    ],
  };
  try {
    id.value
      ? await api.updateAsset(id.value, payload)
      : await api.createAsset(payload);
    uni.showToast({ title: "保存成功", icon: "success" });
    setTimeout(back, 500);
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  } finally {
    saving.value = false;
  }
}
onLoad(async (q) => {
  id.value = Number(q?.id || 0);
  const [categoryRows, brandRows, tagRows, platformRows] = await Promise.all([
    api.categories().catch(() => []),
    api.brands().catch(() => []),
    api.tags().catch(() => []),
    api.platforms().catch(() => []),
  ]);
  categoryTree.value = categoryRows;
  brands.value = brandRows;
  tagTree.value = tagRows;
  platforms.value = platformRows;
  if (id.value) {
    const a = await api.asset(id.value);
    existingPurchases.value = a.purchases || [];
    const primaryPurchase = existingPurchases.value.find(
      (purchase) => purchase.type === "PRIMARY",
    );
    Object.assign(form, a, {
      categoryId: a.categoryId || 0,
      brandId: a.brandId || a.brand?.id,
      serialNo: a.serialNo || "",
      imageUrls: [...(a.imageUrls || (a.coverImageUrl ? [a.coverImageUrl] : []))],
      specifications: a.specifications || "",
      relatedLinks: [...(a.relatedLinks || [])],
      purchaseDate: primaryPurchase?.purchaseDate || a.purchaseDate || today,
      tagIds: a.tags?.map((tag) => tag.id) || [],
    });
    cost.value = String(
      primaryPurchase?.price ?? a.totalInvest ?? a.totalCost ?? "",
    );
    purchasePlatformId.value = primaryPurchase?.platformId;
    primarySeller.value = primaryPurchase?.seller || "";
    primaryShipping.value = String(primaryPurchase?.shippingCost ?? "");
    primaryQuantity.value = String(primaryPurchase?.quantity || 1);
    primaryNotes.value = primaryPurchase?.notes || "";
    primaryAttachments.value = [...(primaryPurchase?.attachments || [])];
    warrantyMonths.value = String(
      primaryPurchase?.warrantyMonths ||
        inferWarrantyMonths(
          primaryPurchase?.purchaseDate || a.purchaseDate || today,
          primaryPurchase?.warrantyExpireDate || a.warrantyExpireDate || "",
        ),
    );
    purchaseLink.value = primaryPurchase?.productLink || "";
  }
});
</script>
<style scoped>
.editor {
  padding-bottom: calc(128px + env(safe-area-inset-bottom));
  background: var(--dl-bg);
}
.top {
  height: 44px;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 14px;
}
.title {
  min-width: 0;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.cover {
  height: 152px;
  position: relative;
  border: 0;
  border-radius: 28px;
  background: var(--dl-accent-soft);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}
.image-icon {
  width: 28px;
  height: 28px;
}
.cover-title {
  color: var(--dl-text);
  font-size: 15px;
  font-weight: 700;
  margin-top: 10px;
}
.hint {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 12px;
}
.gallery-editor {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(96px, 1fr));
  gap: 8px;
  margin-top: 10px;
}
.gallery-card {
  overflow: hidden;
  border-radius: 16px;
  background: var(--dl-card);
  box-shadow: var(--shadow-soft);
}
.gallery-card :deep(image),
.gallery-card :deep(.media-image) {
  height: 76px;
}
.gallery-actions {
  display: flex;
  justify-content: space-between;
  gap: 4px;
  padding: 6px 8px;
  font-size: 11px;
  color: var(--dl-text-secondary);
}
.cover-flag {
  color: var(--dl-deep-accent);
  font-weight: 600;
}
.remove-flag {
  color: var(--dl-danger);
}
.cover-action {
  position: absolute;
  right: 12px;
  bottom: 12px;
  min-height: 32px;
  padding: 0 14px;
  border-radius: 999px;
  background: rgba(15, 16, 14, 0.72);
  color: #ffffff;
  display: flex;
  align-items: center;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.section-title {
  display: block;
  margin-top: 26px;
  color: var(--dl-text);
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 700;
}
.field {
  margin-top: 14px;
}
.field > text {
  display: block;
  margin-bottom: 8px;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 500;
}
.field input,
.picker,
.field textarea {
  width: 100%;
  min-height: 50px;
  padding: 0 18px;
  border: 0;
  border-radius: 16px;
  background: var(--dl-card);
  box-shadow: 0 2px 10px rgba(15, 16, 14, 0.03);
  font-size: 15px;
  color: var(--dl-text);
}
.picker {
  display: flex;
  align-items: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.field textarea {
  min-height: 96px;
  padding: 14px 18px;
  line-height: 1.55;
  resize: vertical;
}
.editor :deep(.uni-input-input:focus-visible) {
  outline: none;
}
.attachment-add {
  width: 100%;
  min-height: 48px;
  margin: 0;
  padding: 0 16px;
  border: 1px dashed var(--dl-border);
  border-radius: 16px;
  background: var(--dl-card);
  color: var(--dl-text-secondary);
  text-align: left;
  font-size: 13px;
}
.attachment-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 4px;
  border-bottom: 1px solid var(--dl-border);
  font-size: 13px;
}
.attachment-item text:last-child,
.related-link text {
  color: var(--dl-deep-accent);
  font-weight: 600;
}
.related-link {
  display: grid;
  gap: 8px;
  margin-bottom: 10px;
}
.warranty-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.warranty-grid .field {
  min-width: 0;
}
.unit-input {
  min-height: 50px;
  border: 0;
  border-radius: 16px;
  background: var(--dl-card);
  box-shadow: 0 2px 10px rgba(15, 16, 14, 0.03);
  display: flex;
  align-items: center;
  overflow: hidden;
}
.unit-input input {
  min-width: 0;
  min-height: 48px;
  flex: 1;
  padding: 0 0 0 18px;
  border: 0;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}
.unit-input > text {
  flex: 0 0 auto;
  padding: 0 14px;
  color: var(--dl-muted);
  font-size: 13px;
  white-space: nowrap;
}
.computed-date {
  min-height: 50px;
  padding: 0 16px;
  border: 0;
  border-radius: 16px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  display: flex;
  align-items: center;
  overflow: hidden;
  font-size: 14px;
  font-variant-numeric: tabular-nums;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.states {
  display: flex;
  gap: 10px;
  overflow-x: auto;
}
.states .pill {
  flex: 0 0 auto;
  min-width: 82px;
  min-height: 40px;
  font-size: 13px;
}
.states.compact .pill {
  flex: 1 1 0;
  min-width: 0;
}
.save-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  right: auto;
  width: 100%;
  max-width: var(--app-max);
  bottom: 0;
  padding: 18px 20px calc(14px + env(safe-area-inset-bottom));
  border: 0;
  background: linear-gradient(180deg, rgba(245, 246, 243, 0) 0%, #f5f6f3 34%);
  transform: translateX(-50%);
}
.submit {
  width: 100%;
  min-height: 54px;
  height: 54px;
  margin: 0;
  padding: 0 24px;
  background: var(--dl-black);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  font-weight: 600;
  line-height: 1;
  text-align: center;
}
.save-hint {
  display: block;
  margin-top: 8px;
  color: var(--dl-muted);
  font-size: 11px;
  text-align: center;
}
</style>
