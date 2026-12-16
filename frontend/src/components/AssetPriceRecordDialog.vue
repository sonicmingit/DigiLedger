<template>
  <el-dialog
    :model-value="modelValue"
    :title="isEdit ? '编辑历史价格' : '记录历史价格'"
    width="min(620px, calc(100vw - 24px))"
    class="dl-dialog price-record-dialog"
    align-center
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="price-modal-stack">
      <!-- Obsidian Baseline Banner -->
      <div class="dl-modal-banner">
        <div class="banner-left">
          <span class="banner-eyebrow">{{ assetName }}</span>
          <div class="banner-main">
            <template v-if="hasBaseline">
              <span>购入基准价</span>
              <strong>{{ formatMoney(baselinePrice!) }}</strong>
              <small v-if="baselineDate">{{ baselineDate }}</small>
            </template>
            <span v-else>尚未录入主商品购入价</span>
          </div>
        </div>
        <span v-if="isNewLowest" class="lowest-pill">刷新史低</span>
      </div>

      <el-form label-position="top" class="dialog-form price-dialog-form">
        <div class="dl-modal-card">
          <el-form-item label="观测价格（元）" required>
            <div class="dl-unit-input price-hero-input">
              <span class="unit-affix">¥</span>
              <el-input-number
                v-model="form.price"
                :min="0"
                :precision="2"
                :controls="false"
                placeholder="请输入最新看到的价格"
              />
            </div>
            <div v-if="diffInfo" class="live-diff-banner" :class="diffInfo.tone">
              <span>{{ diffInfo.text }}</span>
              <span v-if="isNewLowest" class="lowest-badge">历史最低</span>
            </div>
          </el-form-item>

          <div class="dialog-grid">
            <el-form-item label="发现日期" required>
              <el-date-picker
                v-model="form.observedDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="请选择发现日期"
                :shortcuts="dateShortcuts"
              />
              <small v-if="isEarlierThanPurchase" class="early-date-hint">
                早于购入日（{{ baselineDate }}），将作为购入前行情保存
              </small>
            </el-form-item>

            <el-form-item label="发现平台">
              <el-select
                v-model="platformValue"
                clearable
                filterable
                allow-create
                default-first-option
                placeholder="选择平台或直接输入"
              >
                <template v-if="selectedPlatform" #prefix>
                  <DictIconBadge :icon="selectedPlatform.icon" :name="selectedPlatform.name" kind="platform" size="xs" />
                </template>
                <el-option
                  v-for="item in platforms"
                  :key="item.id"
                  :label="item.name"
                  :value="item.id"
                >
                  <span class="dl-icon-option">
                    <DictIconBadge :icon="item.icon" :name="item.name" kind="platform" size="xs" />
                    <span>{{ item.name }}</span>
                  </span>
                </el-option>
              </el-select>
            </el-form-item>
          </div>

          <el-form-item label="相关链接地址" style="margin-bottom: 0">
            <el-input
              v-model.trim="form.productLink"
              clearable
              placeholder="商品页、大促活动页或比价帖链接（选填）"
            />
          </el-form-item>
        </div>

        <div class="dl-modal-card">
          <el-form-item label="相关截图">
            <div class="screenshot-editor">
              <AttachmentDropzone
                compact
                accept="image/*"
                label="上传降价截图"
                hint="拖拽图片、点击选择，或直接 Ctrl+V 粘贴截屏"
                :disabled="uploading"
                @files="uploadScreenshots"
              />
              <div v-if="form.attachments.length" class="screenshot-thumbs">
                <div
                  v-for="(url, index) in form.attachments"
                  :key="`${url}-${index}`"
                  class="screenshot-chip"
                >
                  <img :src="url" :alt="`截图 ${index + 1}`" />
                  <span>截图 {{ index + 1 }}</span>
                  <button type="button" aria-label="移除截图" @click="removeScreenshot(index)">×</button>
                </div>
              </div>
            </div>
          </el-form-item>

          <el-form-item label="备注" style="margin-bottom: 0">
            <el-input
              v-model="form.notes"
              type="textarea"
              :rows="2"
              placeholder="例如：百亿补贴叠满减券、国补 85 折、闲鱼 99 新行情…"
            />
          </el-form-item>
        </div>
      </el-form>
    </div>

    <template #footer>
      <div class="dialog-footer-actions">
        <button type="button" class="dl-btn-cancel" @click="close">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="submit">
          {{ saving ? '保存中…' : isEdit ? '保存修改' : '保存记录' }}
        </button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createAssetPriceHistory, updateAssetPriceHistory } from '@/api/assets'
import { uploadFile } from '@/api/files'
import AttachmentDropzone from '@/components/AttachmentDropzone.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import type {
  AssetPriceHistoryPayload,
  AssetPriceHistoryRecord,
  PlatformItem
} from '@/types'

const props = defineProps<{
  modelValue: boolean
  assetId: number
  assetName: string
  baselinePrice?: number | null
  baselineDate?: string | null
  currentLowestPrice?: number | null
  platforms: PlatformItem[]
  record?: AssetPriceHistoryRecord | null
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  saved: [record: AssetPriceHistoryRecord]
}>()

const today = () => {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

const dateShortcuts = [{ text: '今天', value: () => new Date() }]
const saving = ref(false)
const uploading = ref(false)
const platformValue = ref<number | string | undefined>(undefined)
const selectedPlatform = computed(() =>
  typeof platformValue.value === 'number'
    ? props.platforms.find((item) => item.id === platformValue.value)
    : props.platforms.find((item) => item.name === platformValue.value),
)

const form = reactive<{
  price: number | undefined
  observedDate: string
  productLink: string
  attachments: string[]
  notes: string
}>({
  price: undefined,
  observedDate: today(),
  productLink: '',
  attachments: [],
  notes: ''
})

const isEdit = computed(() => Boolean(props.record?.id))
const hasBaseline = computed(() => props.baselinePrice !== null && props.baselinePrice !== undefined && Number.isFinite(Number(props.baselinePrice)))

const formatMoney = (value: number) =>
  `¥ ${Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

const diffInfo = computed(() => {
  if (!hasBaseline.value || form.price === undefined || form.price === null) return null
  const base = Number(props.baselinePrice)
  const price = Number(form.price)
  if (!Number.isFinite(price) || price < 0) return null
  const diff = price - base
  const rate = base > 0 ? (diff / base) * 100 : null
  const rateText = rate === null ? '' : `（${diff > 0 ? '+' : ''}${rate.toFixed(1)}%）`
  if (diff < 0) {
    return { tone: 'drop', text: `较购入价下降 ${formatMoney(Math.abs(diff))}${rateText}` }
  }
  if (diff > 0) {
    return { tone: 'rise', text: `较购入价上涨 ${formatMoney(diff)}${rateText}` }
  }
  return { tone: 'flat', text: `与主商品购入价持平` }
})

const isNewLowest = computed(() => {
  if (form.price === undefined || form.price === null) return false
  const price = Number(form.price)
  if (!Number.isFinite(price) || price < 0) return false
  const candidates = [props.baselinePrice, props.currentLowestPrice]
    .filter((v): v is number => v !== null && v !== undefined && Number.isFinite(Number(v)))
    .map(Number)
  if (!candidates.length) return false
  const lowest = Math.min(...candidates)
  return price < lowest
})

const isEarlierThanPurchase = computed(() =>
  Boolean(props.baselineDate && form.observedDate && form.observedDate < props.baselineDate)
)

function resetForm() {
  if (props.record) {
    form.price = Number(props.record.price)
    form.observedDate = props.record.observedDate || today()
    form.productLink = props.record.productLink || ''
    form.attachments = [...(props.record.attachments || [])]
    form.notes = props.record.notes || ''
    platformValue.value = props.record.platformId ?? props.record.platformName ?? undefined
  } else {
    form.price = undefined
    form.observedDate = today()
    form.productLink = ''
    form.attachments = []
    form.notes = ''
    platformValue.value = undefined
  }
}

watch(
  () => [props.modelValue, props.record?.id, props.assetId],
  ([open]) => {
    if (open) resetForm()
  },
  { immediate: true }
)

async function uploadScreenshots(files: File[]) {
  uploading.value = true
  try {
    const results = await Promise.all(files.map(uploadFile))
    form.attachments.push(...results.map(item => item.url))
    ElMessage.success(`已上传 ${results.length} 张截图`)
  } catch (e) {
    ElMessage.error((e as Error).message || '截图上传失败')
  } finally {
    uploading.value = false
  }
}

function removeScreenshot(index: number) {
  form.attachments.splice(index, 1)
}

function resolvePlatformPayload(): { platformId?: number | null; platformName?: string | null } {
  const raw = platformValue.value
  if (raw === undefined || raw === null || raw === '') {
    return { platformId: null, platformName: null }
  }
  if (typeof raw === 'number') {
    const matched = props.platforms.find(item => item.id === raw)
    return { platformId: raw, platformName: matched?.name ?? null }
  }
  const trimmed = String(raw).trim()
  if (!trimmed) return { platformId: null, platformName: null }
  const matched = props.platforms.find(item => item.name === trimmed)
  if (matched) return { platformId: matched.id, platformName: matched.name }
  return { platformId: null, platformName: trimmed }
}

function close() {
  emit('update:modelValue', false)
}

async function submit() {
  if (form.price === undefined || form.price === null || !Number.isFinite(Number(form.price)) || Number(form.price) < 0) {
    ElMessage.warning('请填写有效的观测价格')
    return
  }
  if (!form.observedDate) {
    ElMessage.warning('请选择发现日期')
    return
  }
  const { platformId, platformName } = resolvePlatformPayload()
  const payload: AssetPriceHistoryPayload = {
    price: Number(form.price),
    observedDate: form.observedDate,
    platformId,
    platformName,
    productLink: form.productLink.trim() || null,
    attachments: [...form.attachments],
    notes: form.notes.trim() || null
  }
  saving.value = true
  try {
    const saved = props.record?.id
      ? await updateAssetPriceHistory(props.assetId, props.record.id, payload)
      : await createAssetPriceHistory(props.assetId, payload)
    ElMessage.success(props.record?.id ? '价格记录已更新' : '历史价格已记录')
    emit('saved', saved)
    close()
  } catch (e) {
    ElMessage.error((e as Error).message || '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.price-modal-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.banner-left {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.banner-eyebrow {
  font-size: 11px;
  color: #9ba196;
}
.banner-main {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 12px;
  color: #d6dbd1;
}
.banner-main strong {
  font-size: 18px;
  letter-spacing: -0.02em;
}
.banner-main small {
  color: #8b9286;
  font-size: 11px;
}
.lowest-pill {
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 11px;
  font-weight: 800;
}

.price-dialog-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.price-dialog-form :deep(.el-form-item) {
  margin-bottom: 14px;
}
.price-dialog-form :deep(.el-date-editor),
.price-dialog-form :deep(.el-select) {
  width: 100%;
}
.price-hero-input {
  height: 46px;
}
.price-hero-input :deep(.el-input__inner) {
  font-size: 19px;
  font-weight: 800;
}
.dialog-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 14px;
}

.live-diff-banner {
  width: 100%;
  margin-top: 8px;
  padding: 8px 12px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.live-diff-banner.drop { background: #e7f7ee; color: #1b7a50; }
.live-diff-banner.rise { background: #fdeee9; color: #b9442e; }
.live-diff-banner.flat { background: #eff1ec; color: #555c52; }
.lowest-badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10px;
  font-weight: 700;
}
.early-date-hint {
  display: block;
  margin-top: 5px;
  color: #9e6b14;
  font-size: 11px;
  line-height: 1.4;
}

.screenshot-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.screenshot-thumbs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.screenshot-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 4px 8px 4px 5px;
  border-radius: 10px;
  background: #f4f6f1;
  border: 1px solid #e1e6db;
  font-size: 11px;
  font-weight: 600;
  color: var(--dl-text-secondary);
}
.screenshot-chip img {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  object-fit: cover;
}
.screenshot-chip button {
  width: 18px;
  height: 18px;
  border: 0;
  border-radius: 50%;
  background: #fff;
  color: var(--dl-danger);
  cursor: pointer;
  line-height: 1;
}

.dialog-footer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

@media (max-width: 640px) {
  .dialog-grid {
    grid-template-columns: 1fr;
  }
}
</style>
