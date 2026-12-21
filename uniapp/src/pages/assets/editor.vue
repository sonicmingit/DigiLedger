<template>
  <view class="page editor-page">
    <view class="top-bar">
      <view
        v-if="step === 2"
        class="icon-circle touch"
        role="button"
        tabindex="0"
        aria-label="返回第一步"
        @click="step = 1"
      >
        <view class="back-chevron" />
      </view>
      <PageBackButton v-else fallback="/pages/assets/home" />
      <text class="top-title">{{ step === 2 ? "主购信息" : id ? "编辑物品" : "新增物品" }}</text>
      <view class="top-spacer" />
    </view>

    <!-- 第 1 步：物品基础资料 (04.1) -->
    <template v-if="step === 1">
      <view class="step-banner touch" role="button" tabindex="0" @click="chooseImage">
        <view class="banner-thumb">
          <MediaImage v-if="form.coverImageUrl" :src="resolveMediaUrl(form.coverImageUrl)" mode="aspectFill" />
          <image v-else class="banner-icon" src="/static/icons/image.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view class="banner-copy">
          <text class="banner-name">{{ form.name.trim() || "点击添加封面图" }}</text>
          <text class="banner-step">第 1 步 / 共 2 步</text>
        </view>
      </view>

      <view v-if="form.imageUrls?.length" class="gallery-strip">
        <view v-for="(url, index) in form.imageUrls" :key="url" class="gallery-card">
          <view class="gallery-thumb" @click="previewGallery(index)">
            <MediaImage :src="resolveMediaUrl(url)" mode="aspectFill" />
          </view>
          <view class="gallery-actions">
            <text v-if="url === form.coverImageUrl" class="cover-flag">封面</text>
            <text v-else @click="form.coverImageUrl = url">设封面</text>
            <text class="remove-flag" @click="removeGalleryImage(url)">移除</text>
          </view>
        </view>
      </view>

      <view class="kv-row">
        <text class="kv-label">物品名称 *</text>
        <input v-model="form.name" class="kv-input" placeholder="输入名称" />
      </view>

      <view class="kv-row-block">
        <text class="kv-label">分类 *</text>
        <TreeSelect
          :model-value="form.categoryId || undefined"
          :nodes="categoryTree"
          placeholder="请选择分类"
          clear-label="清除分类"
          search-placeholder="搜索分类"
          @update:model-value="setCategory"
        />
      </view>

      <picker :range="brands" range-key="name" @change="pickBrand">
        <view class="kv-row touch">
          <text class="kv-label">品牌</text>
          <view class="row-right">
            <text class="kv-value" :class="{ placeholder: !brandName }">{{ brandName || "请选择品牌" }}</text>
            <view class="chevron-right" />
          </view>
        </view>
      </picker>

      <view class="kv-row">
        <text class="kv-label">型号</text>
        <input v-model="form.model" class="kv-input" placeholder="例如 A3184" />
      </view>

      <view class="kv-row touch" role="button" tabindex="0" @click="pickStatus">
        <text class="kv-label">使用状态</text>
        <view class="row-right">
          <text class="kv-value">{{ form.status }}</text>
          <view class="chevron-right" />
        </view>
      </view>

      <view class="kv-row touch" role="button" tabindex="0" @click="chooseImage">
        <text class="kv-label">相册与封面</text>
        <view class="row-right">
          <text class="kv-value">{{ form.imageUrls?.length ? `${form.imageUrls.length} 张` : "拍照或相册" }}</text>
          <view class="chevron-right" />
        </view>
      </view>

      <view class="kv-row touch" role="button" tabindex="0" @click="showExtra = !showExtra">
        <text class="kv-label">补充资料</text>
        <view class="row-right">
          <text class="kv-value">{{ showExtra ? "收起" : "规格、标签与备注" }}</text>
          <view class="chevron-right" :class="{ down: showExtra }" />
        </view>
      </view>

      <view v-if="showExtra" class="extra-panel">
        <view class="kv-row">
          <text class="kv-label">序列号</text>
          <input v-model="form.serialNo" class="kv-input" placeholder="选填" />
        </view>
        <view class="kv-row">
          <text class="kv-label">配置规格</text>
          <input v-model="form.specifications" class="kv-input" placeholder="颜色、容量等" />
        </view>
        <view class="kv-row-block">
          <text class="kv-label">标签</text>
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
        <view class="kv-row">
          <text class="kv-label">停用日期</text>
          <input v-model="form.retiredDate" class="kv-input" type="date" />
        </view>
        <view class="kv-row">
          <text class="kv-label">已使用月数</text>
          <input
            :value="form.manualUseMonths == null ? '' : String(form.manualUseMonths)"
            class="kv-input"
            type="number"
            inputmode="numeric"
            placeholder="选填"
            @input="onUseMonthsInput"
          />
        </view>
        <view class="kv-row-block">
          <text class="kv-label">其他相关链接</text>
          <view v-for="(link, index) in form.relatedLinks" :key="index" class="related-link">
            <input v-model="link.url" inputmode="url" placeholder="https://" />
            <input v-model="link.description" placeholder="说明（选填）" />
            <text class="remove-flag" @click="form.relatedLinks?.splice(index, 1)">移除</text>
          </view>
          <button class="dashed-btn" type="button" @click="form.relatedLinks?.push({ url: '', description: '' })">
            ＋ 添加链接
          </button>
        </view>
        <view class="kv-row-block">
          <text class="kv-label">备注</text>
          <textarea v-model="form.notes" class="note-area" placeholder="记录保管位置或使用情况" />
        </view>
      </view>

      <view class="kv-row touch" role="button" tabindex="0" @click="goStep2">
        <text class="kv-label">主购信息</text>
        <view class="row-right">
          <text class="kv-value">{{ cost ? `¥${cost}` : "下一步填写" }}</text>
          <view class="chevron-right" />
        </view>
      </view>

      <view class="save-bar">
        <button v-if="id" class="primary white left-save" :disabled="saving || uploadingImages" @click="submit">
          直接保存
        </button>
        <button class="primary right-save" @click="goStep2">
          下一步，填写主购
        </button>
      </view>
    </template>

    <!-- 第 2 步：主购信息 (04.2) -->
    <template v-else>
      <view class="step-pill-banner">
        <text class="banner-step-strong">第 2 步 / 共 2 步</text>
        <text class="banner-step-sub">主商品</text>
      </view>

      <view class="kv-row">
        <text class="kv-label">实付金额 *</text>
        <input
          :value="cost"
          class="kv-input"
          type="text"
          inputmode="decimal"
          maxlength="12"
          placeholder="¥0.00"
          @input="onCostInput"
          @blur="normalizeCost"
        />
      </view>

      <view class="kv-row">
        <text class="kv-label">购买日期 *</text>
        <input
          :value="form.purchaseDate"
          class="kv-input"
          type="date"
          aria-label="购买日期"
          @input="form.purchaseDate = $event.detail.value"
        />
      </view>

      <picker :range="platformOptions" range-key="name" @change="pickPurchasePlatform">
        <view class="kv-row touch">
          <text class="kv-label">购买平台</text>
          <view class="row-right">
            <text class="kv-value">{{ purchasePlatformName }}</text>
            <view class="chevron-right" />
          </view>
        </view>
      </picker>

      <view class="kv-row">
        <text class="kv-label">卖家</text>
        <input v-model="primarySeller" class="kv-input" placeholder="店铺或个人" />
      </view>

      <view class="kv-row">
        <text class="kv-label">运费</text>
        <input :value="primaryShipping" class="kv-input" type="text" inputmode="decimal" placeholder="0.00" @input="onShippingInput" />
      </view>

      <view class="kv-row">
        <text class="kv-label">数量</text>
        <input v-model="primaryQuantity" class="kv-input" type="number" inputmode="numeric" placeholder="1" />
      </view>

      <view class="kv-row">
        <text class="kv-label">质保（个月）</text>
        <view class="row-right">
          <input
            :value="warrantyMonths"
            class="kv-input compact-input"
            type="text"
            inputmode="numeric"
            maxlength="3"
            placeholder="0"
            @input="onWarrantyInput"
          />
          <text v-if="warrantyExpireDate" class="expire-hint">至 {{ warrantyExpireDate }}</text>
        </view>
      </view>

      <view class="kv-row">
        <text class="kv-label">商品链接</text>
        <input
          v-model="purchaseLink"
          class="kv-input"
          type="text"
          inputmode="url"
          maxlength="1000"
          placeholder="粘贴链接"
        />
      </view>

      <view class="kv-row touch" role="button" tabindex="0" @click="addPrimaryAttachments">
        <text class="kv-label">交易附件</text>
        <view class="row-right">
          <text class="kv-value">
            {{ primaryAttachments.length ? `${primaryAttachments.length} 份` : "添加凭证" }}
          </text>
          <view class="chevron-right" />
        </view>
      </view>
      <view v-for="(url, index) in primaryAttachments" :key="`${url}-${index}`" class="attachment-row">
        <text>附件 {{ index + 1 }}</text>
        <text class="remove-flag" @click="primaryAttachments.splice(index, 1)">移除</text>
      </view>

      <view class="kv-row">
        <text class="kv-label">购买备注</text>
        <input v-model="primaryNotes" class="kv-input" placeholder="选填" />
      </view>

      <view class="save-bar">
        <button
          class="primary right-save"
          :loading="saving"
          :disabled="saving || uploadingImages"
          @click="submit"
        >
          保存物品
        </button>
      </view>
    </template>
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
  step = ref<1 | 2>(1),
  showExtra = ref(false),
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
function pickStatus() {
  const list = states.value;
  uni.showActionSheet({
    itemList: list,
    success: (res) => {
      if (list[res.tapIndex]) form.status = list[res.tapIndex];
    },
  });
}
function pickPurchasePlatform(e: any) {
  purchasePlatformId.value =
    platformOptions.value[Number(e.detail.value)]?.id || undefined;
}
function setTags(value: number | number[] | undefined) {
  form.tagIds = Array.isArray(value) ? value : [];
}
function goStep2() {
  if (!form.name.trim() || !form.categoryId) {
    return uni.showToast({ title: "请填写名称并选择分类", icon: "none" });
  }
  step.value = 2;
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
  await chooseAndUploadAttachments(10 - primaryAttachments.value.length, (url) =>
    primaryAttachments.value.push(url),
  );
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
  const lastDay = new Date(Date.UTC(targetYear, targetMonth + 1, 0)).getUTCDate();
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
const back = () => uni.navigateBack();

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
  const r = await uni
    .chooseImage({
      count: source === "camera" ? 1 : Math.min(remaining, 9),
      sizeType: ["compressed"],
      sourceType: [source],
    })
    .catch(() => null);
  if (!r) return;
  uploadingImages.value = true;
  uni.showLoading({ title: "上传中" });
  const results = await Promise.allSettled(
    r.tempFilePaths.map(async (path, index) => {
      const size = r.tempFiles[index]?.size;
      checkUploadSize(size);
      return uploadFile(path, undefined, size);
    }),
  );
  uni.hideLoading();
  uploadingImages.value = false;
  const added = results.flatMap((result) =>
    result.status === "fulfilled" ? [result.value.url] : [],
  );
  form.imageUrls = [...new Set([...(form.imageUrls || []), ...added])];
  if (!form.coverImageUrl) form.coverImageUrl = form.imageUrls[0];
  const failure = results.find((result) => result.status === "rejected");
  if (failure) {
    uni.showToast({
      title: failure.reason.message || "部分图片上传失败",
      icon: "none",
    });
  }
}
function previewGallery(index: number) {
  const urls = (form.imageUrls || []).map(resolveMediaUrl);
  uni.previewImage({ urls, current: index });
}
function removeGalleryImage(url: string) {
  form.imageUrls = (form.imageUrls || []).filter((image) => image !== url);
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
    relatedLinks: (form.relatedLinks || [])
      .filter((link) => link.url.trim())
      .map((link) => ({
        url: link.url.trim(),
        description: link.description?.trim() || undefined,
      })),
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
    uni.showToast({ title: "已保存", icon: "success" });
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
.editor-page {
  background: var(--dl-bg);
  padding-bottom: calc(116px + env(safe-area-inset-bottom));
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.back-chevron {
  width: 9px;
  height: 9px;
  margin-left: 3px;
  border-bottom: 1.8px solid var(--dl-ink);
  border-left: 1.8px solid var(--dl-ink);
  transform: rotate(45deg);
}
.step-banner {
  min-height: 112px;
  padding: 16px 20px;
  margin-bottom: 12px;
  border-radius: 24px;
  background: var(--dl-accent-soft);
  justify-content: flex-start;
  gap: 16px;
}
.banner-thumb {
  width: 72px;
  height: 72px;
  flex: 0 0 72px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.55);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.banner-icon {
  width: 28px;
  height: 28px;
}
.banner-copy {
  flex: 1;
  min-width: 0;
}
.banner-name,
.banner-step {
  display: block;
}
.banner-name {
  color: var(--dl-ink);
  font-size: 19px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.banner-step {
  margin-top: 6px;
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.step-pill-banner {
  min-height: 68px;
  padding: 0 20px;
  margin-bottom: 14px;
  border-radius: 22px;
  background: var(--dl-accent-soft);
  display: flex;
  align-items: center;
  gap: 14px;
}
.banner-step-strong {
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 700;
}
.banner-step-sub {
  color: var(--dl-text-secondary);
  font-size: 14px;
  font-weight: 600;
}
.gallery-strip {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(88px, 1fr));
  gap: 8px;
  margin-bottom: 12px;
}
.gallery-card {
  overflow: hidden;
  border-radius: 14px;
  background: var(--dl-white);
}
.gallery-thumb {
  width: 100%;
  height: 76px;
  overflow: hidden;
  background: var(--dl-bg);
}
.gallery-actions {
  display: flex;
  justify-content: space-between;
  padding: 6px 8px;
  font-size: 11px;
  color: var(--dl-text-secondary);
}
.cover-flag {
  color: var(--dl-deep-accent);
  font-weight: 700;
}
.remove-flag {
  color: var(--dl-danger);
  font-weight: 600;
}
.kv-input {
  flex: 1;
  min-width: 0;
  height: 48px;
  text-align: right;
  font-size: 15px;
  font-weight: 600;
  color: var(--dl-ink);
}
.compact-input {
  width: 64px;
  flex: 0 0 64px;
}
.expire-hint {
  color: var(--dl-muted);
  font-size: 12px;
  white-space: nowrap;
}
.row-right {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.placeholder {
  color: var(--dl-muted);
  font-weight: 400;
}
.chevron-right.down {
  transform: rotate(135deg);
}
.kv-row-block {
  padding: 14px 0;
  border-bottom: 1px solid var(--dl-border);
}
.kv-row-block > .kv-label {
  display: block;
  margin-bottom: 8px;
}
.extra-panel {
  padding-left: 8px;
}
.related-link {
  display: grid;
  gap: 8px;
  margin-bottom: 10px;
}
.related-link input {
  height: 44px;
  padding: 0 14px;
  border-radius: 12px;
  background: var(--dl-white);
  font-size: 14px;
}
.dashed-btn {
  width: 100%;
  height: 44px;
  border: 1px dashed var(--dl-border);
  border-radius: 14px;
  background: var(--dl-white);
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.note-area {
  width: 100%;
  min-height: 84px;
  padding: 12px 14px;
  border-radius: 14px;
  background: var(--dl-white);
  font-size: 14px;
  line-height: 1.5;
}
.attachment-row {
  display: flex;
  justify-content: space-between;
  padding: 10px 4px;
  border-bottom: 1px solid var(--dl-border);
  font-size: 13px;
}
.save-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  padding: 14px 20px calc(18px + env(safe-area-inset-bottom));
  background: var(--dl-bg);
  display: flex;
  gap: 12px;
  transform: translateX(-50%);
}
.left-save {
  width: 114px;
  flex: 0 0 114px;
}
.right-save {
  flex: 1;
}
</style>
