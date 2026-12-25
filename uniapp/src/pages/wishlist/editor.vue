<template>
  <view class="page editor-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/wishlist/index" />
      <text class="top-title">{{ id ? "编辑心愿" : "添加心愿" }}</text>
      <text v-if="id" class="top-delete touch" role="button" tabindex="0" @click="remove">删除</text>
      <view v-else class="top-spacer" />
    </view>

    <view class="kv-row">
      <text class="kv-label">心愿名称 *</text>
      <input v-model="form.name" class="kv-input" placeholder="输入心愿名称" />
    </view>

    <view class="kv-row-block">
      <text class="kv-label">分类</text>
      <TreeSelect
        :model-value="form.categoryId"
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
      <input v-model="form.model" class="kv-input" placeholder="选填" />
    </view>

    <view class="kv-row touch" role="button" tabindex="0" @click="chooseImage">
      <text class="kv-label">封面</text>
      <view class="row-right">
        <view v-if="form.imageUrl" class="mini-cover">
          <MediaImage :src="resolveMediaUrl(form.imageUrl)" mode="aspectFill" />
        </view>
        <text class="kv-value">{{ form.imageUrl ? "更换图片" : "拍照或从相册选择" }}</text>
        <view class="chevron-right" />
      </view>
    </view>

    <view class="kv-row touch" role="button" tabindex="0" @click="pickPriority">
      <text class="kv-label">优先级</text>
      <view class="row-right">
        <text class="kv-value">{{ priorityText }}</text>
        <view class="chevron-right" />
      </view>
    </view>

    <view class="kv-row">
      <text class="kv-label">目标价</text>
      <input
        :value="expectedPrice"
        class="kv-input"
        type="text"
        inputmode="decimal"
        maxlength="12"
        placeholder="¥0.00"
        @input="onPriceInput('expectedPrice', $event)"
      />
    </view>

    <view class="kv-row">
      <text class="kv-label">关注价</text>
      <input
        :value="currentPrice"
        class="kv-input"
        type="text"
        inputmode="decimal"
        maxlength="12"
        placeholder="¥0.00"
        @input="onPriceInput('currentPrice', $event)"
      />
    </view>

    <view class="kv-row">
      <text class="kv-label">来源</text>
      <input v-model="form.source" class="kv-input" placeholder="例如京东、朋友推荐" />
    </view>

    <view class="kv-row">
      <text class="kv-label">商品链接</text>
      <input v-model="form.link" class="kv-input" placeholder="https://" />
    </view>

    <view class="kv-row-block">
      <text class="kv-label">标签</text>
      <TreeSelect
        :model-value="form.tagIds"
        :nodes="tagTree"
        multiple
        placeholder="请选择标签"
        clear-label="清除标签"
        search-placeholder="搜索标签"
        @update:model-value="setTags"
      />
    </view>

    <view class="kv-row-block">
      <text class="kv-label">备注</text>
      <textarea v-model="form.notes" class="note-area" placeholder="到目标价再入手" />
    </view>

    <view class="save-bar">
      <button class="primary submit" :loading="saving" :disabled="saving" @click="submit">
        保存心愿
      </button>
    </view>

    <DlConfirmModal
      :visible="deleteOpen"
      title="删除心愿"
      message="确认删除这条心愿？删除后无法恢复。"
      tone="danger"
      confirm-text="确认删除"
      :loading="deleting"
      @cancel="deleteOpen = false"
      @confirm="confirmRemove"
    />
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import TreeSelect from "@/components/TreeSelect.vue";
import MediaImage from "@/components/MediaImage.vue";
import DlConfirmModal from "@/components/DlConfirmModal.vue";
import {
  api,
  type CategoryNode,
  type DictionaryBrand,
  type DictionaryTag,
} from "@/services/api";
import { checkUploadSize, uploadFile } from "@/services/http";
import { resolveMediaUrl } from "@/services/media";

const id = ref(0),
  saving = ref(false),
  categoryTree = ref<CategoryNode[]>([]),
  brands = ref<DictionaryBrand[]>([]),
  tagTree = ref<DictionaryTag[]>([]),
  expectedPrice = ref(""),
  currentPrice = ref(""),
  form = reactive({
    name: "",
    categoryId: undefined as number | undefined,
    brandId: undefined as number | undefined,
    model: "",
    priority: 2,
    source: "",
    link: "",
    notes: "",
    imageUrl: "",
    tagIds: [] as number[],
  });

const brandName = computed(
    () => brands.value.find((item) => item.id === form.brandId)?.name || "",
  ),
  priorityText = computed(() =>
    form.priority === 3 ? "高" : form.priority === 1 ? "低" : "中",
  );

const back = () => uni.navigateBack();
function cleanMoney(value: string) {
  const cleaned = value.replace(/[^\d.]/g, "");
  const point = cleaned.indexOf(".");
  const integer = (point === -1 ? cleaned : cleaned.slice(0, point))
    .replace(/^0+(?=\d)/, "")
    .slice(0, 9);
  if (point === -1) return integer;
  return `${integer || "0"}.${cleaned
    .slice(point + 1)
    .replace(/\./g, "")
    .slice(0, 2)}`;
}
function onPriceInput(field: "expectedPrice" | "currentPrice", event: any) {
  const value = cleanMoney(String(event.detail?.value ?? ""));
  if (field === "expectedPrice") expectedPrice.value = value;
  else currentPrice.value = value;
  return value;
}
function setCategory(value: number | number[] | undefined) {
  form.categoryId = typeof value === "number" ? value : undefined;
}
function pickBrand(event: any) {
  form.brandId = brands.value[Number(event.detail.value)]?.id;
}
function pickPriority() {
  const options = [
    { label: "高", value: 3 },
    { label: "中", value: 2 },
    { label: "低", value: 1 },
  ];
  uni.showActionSheet({
    itemList: options.map((o) => o.label),
    success: (res) => {
      if (options[res.tapIndex]) form.priority = options[res.tapIndex].value;
    },
  });
}
function setTags(value: number | number[] | undefined) {
  form.tagIds = Array.isArray(value) ? value : [];
}
async function chooseImage() {
  const source = await new Promise<"camera" | "album" | null>((resolve) => {
    uni.showActionSheet({
      itemList: ["拍照", "从相册选择"],
      success: (result) => resolve(result.tapIndex === 0 ? "camera" : "album"),
      fail: () => resolve(null),
    });
  });
  if (!source) return;
  const result = await uni.chooseImage({
    count: 1,
    sizeType: ["compressed"],
    sourceType: [source],
  });
  uni.showLoading({ title: "上传中" });
  try {
    checkUploadSize(result.tempFiles[0]?.size);
    const uploaded = await uploadFile(
      result.tempFilePaths[0],
      undefined,
      result.tempFiles[0]?.size,
    );
    form.imageUrl = uploaded.url;
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  } finally {
    uni.hideLoading();
  }
}
async function submit() {
  if (!form.name.trim())
    return uni.showToast({ title: "请输入心愿名称", icon: "none" });
  saving.value = true;
  const payload = {
    ...form,
    name: form.name.trim(),
    expectedPrice: Number(expectedPrice.value || 0),
    currentPrice: Number(currentPrice.value || 0),
  };
  try {
    id.value
      ? await api.updateWishlist(id.value, payload)
      : await api.createWishlist(payload);
    uni.showToast({ title: "已保存", icon: "success" });
    setTimeout(back, 450);
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  } finally {
    saving.value = false;
  }
}
const deleteOpen = ref(false),
  deleting = ref(false);

function remove() {
  deleteOpen.value = true;
}

async function confirmRemove() {
  deleting.value = true;
  try {
    await api.deleteWishlist(id.value);
    deleteOpen.value = false;
    uni.reLaunch({ url: "/pages/wishlist/index" });
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "删除失败", icon: "none" });
  } finally {
    deleting.value = false;
  }
}

onLoad(async (query) => {
  id.value = Number(query?.id || 0);
  const [categoryRows, brandRows, tagRows] = await Promise.all([
    api.categories().catch(() => []),
    api.brands().catch(() => []),
    api.tags().catch(() => []),
  ]);
  categoryTree.value = categoryRows;
  brands.value = brandRows;
  tagTree.value = tagRows;
  if (!id.value) return;
  const item = await api.wishlistDetail(id.value);
  Object.assign(form, {
    name: item.name,
    categoryId: item.categoryId,
    brandId: item.brandId,
    model: item.model || "",
    priority: item.priority || 2,
    source: item.source || "",
    link: item.link || "",
    notes: item.notes || "",
    imageUrl: item.imageUrl || "",
    tagIds: item.tags?.map((tag) => tag.id) || [],
  });
  expectedPrice.value = String(item.expectedPrice || "");
  currentPrice.value = String(item.currentPrice || "");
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
  margin-bottom: 14px;
}
.top-title {
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
}
.top-spacer {
  width: 44px;
}
.top-delete {
  min-width: 44px;
  color: var(--dl-danger);
  font-size: 15px;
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
.row-right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.placeholder {
  color: var(--dl-muted);
  font-weight: 400;
}
.mini-cover {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  overflow: hidden;
}
.kv-row-block {
  padding: 14px 0;
  border-bottom: 1px solid var(--dl-border);
}
.kv-row-block > .kv-label {
  display: block;
  margin-bottom: 8px;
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
.save-bar {
  position: fixed;
  z-index: var(--z-sticky);
  left: 50%;
  bottom: 0;
  width: 100%;
  max-width: var(--app-max);
  padding: 14px 20px calc(18px + env(safe-area-inset-bottom));
  background: var(--dl-bg);
  transform: translateX(-50%);
}
.submit {
  width: 100%;
}
</style>
