<template>
  <div class="dict-icon-picker" :class="{ 'is-compact': compact }">
    <div class="picker-preview">
      <DictIconBadge
        :icon="modelValue"
        :name="name"
        :initial="initial"
        :kind="kind"
        size="lg"
      />
      <div class="preview-meta">
        <div class="preview-title">
          <strong>{{ sourceSummary }}</strong>
          <span class="source-pill" :class="sourceBadgeClass">{{ sourceBadgeText }}</span>
        </div>
        <p class="preview-hint">
          {{ modelValue ? '已套用统一圆角底座，列表与选择器风格一致。' : '未配置图标时将自动展示默认首字徽章。' }}
        </p>
        <div class="preview-actions">
          <button
            v-if="suggestedPreset && suggestedPreset.key !== normalizedValue"
            type="button"
            class="action-chip suggest"
            @click="selectPreset(suggestedPreset.key)"
          >
            智能匹配：{{ suggestedPreset.label }}
          </button>
          <button
            v-if="modelValue"
            type="button"
            class="action-chip clear"
            @click="clearIcon"
          >
            恢复默认
          </button>
        </div>
      </div>
    </div>

    <div class="picker-modes">
      <button
        type="button"
        :class="{ active: mode === 'preset' }"
        @click="mode = 'preset'"
      >
        内置图标库（{{ presets.length }}）
      </button>
      <button
        type="button"
        :class="{ active: mode === 'custom' }"
        @click="mode = 'custom'"
      >
        自定义上传（OSS）
      </button>
    </div>

    <div v-if="mode === 'preset'" class="preset-panel">
      <input
        v-model="keyword"
        type="search"
        class="preset-search"
        :placeholder="kind === 'brand' ? '搜索品牌名或英文，如 Apple / 索尼 / 拓竹' : kind === 'membership' ? '搜索常用软件，如 GPT / DeepSeek / Quicker / 印象笔记' : kind === 'use-platform' ? '搜索使用平台，如 Windows / macOS / Android / Linux' : kind === 'quick-login' ? '搜索快捷登录，如 微信 / 支付宝 / Google / Telegram' : '搜索平台，如 京东 / 淘宝 / 闲鱼 / 天猫'"
      />
      <div v-if="filteredPresets.length" class="preset-grid">
        <button
          v-for="preset in filteredPresets"
          :key="preset.key"
          type="button"
          class="preset-tile"
          :class="{ selected: normalizedValue === preset.key }"
          :title="preset.label"
          @click="selectPreset(preset.key)"
        >
          <DictIconBadge :icon="preset.key" :name="preset.label" :kind="kind" size="md" />
          <span>{{ shortLabel(preset.label) }}</span>
        </button>
      </div>
      <div v-else class="preset-empty">未找到匹配的内置图标，可切换至“自定义上传（OSS）”。</div>
    </div>

    <div v-else class="custom-panel">
      <label
        class="upload-box"
        :class="{ dragging, disabled: uploading }"
        @dragover.prevent="dragging = true"
        @dragleave.prevent="dragging = false"
        @drop.prevent="onDrop"
      >
        <input
          ref="fileInput"
          type="file"
          accept="image/png,image/webp,image/jpeg"
          hidden
          :disabled="uploading"
          @change="onFileChange"
        />
        <strong>{{ uploading ? '正在上传至 OSS…' : '点击或拖拽上传自定义图标' }}</strong>
        <span>支持 PNG / WebP / JPG，≤ 2MB；建议 1:1 透明底或白底原标，系统将自动套用统一圆角底座。</span>
      </label>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadDictIcon } from '@/api/files'
import {
  findDictIconPreset,
  getDictIconPresets,
  isPresetIcon,
  suggestDictIconPreset,
  type DictIconKind,
} from '@/constants/dictIcons'
import DictIconBadge from './DictIconBadge.vue'

const ALLOWED_TYPES = new Set(['image/png', 'image/webp', 'image/jpeg'])
const MAX_ICON_BYTES = 2 * 1024 * 1024

const props = withDefaults(defineProps<{
  modelValue?: string | null
  kind: DictIconKind
  name?: string | null
  extraText?: string | null
  initial?: string | null
  compact?: boolean
  /** 标识当前编辑会话（如 tab+记录ID），变化时自动作废旧的异步上传结果 */
  sessionKey?: string
}>(), {
  compact: false,
})

const emit = defineEmits<{
  'update:modelValue': [value: string | null]
  'uploading-change': [uploading: boolean]
}>()

const mode = ref<'preset' | 'custom'>('preset')
const keyword = ref('')
const uploading = ref(false)
const dragging = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)
let uploadSeq = 0

function setUploading(next: boolean) {
  uploading.value = next
  emit('uploading-change', next)
}

function invalidatePendingUpload() {
  uploadSeq += 1
  if (uploading.value) {
    setUploading(false)
  }
}

const normalizedValue = computed(() => (props.modelValue || '').trim())
const presets = computed(() => getDictIconPresets(props.kind))
const activePreset = computed(() => findDictIconPreset(normalizedValue.value))
const isCustomOss = computed(() => Boolean(normalizedValue.value) && !isPresetIcon(normalizedValue.value))

const suggestedPreset = computed(() => suggestDictIconPreset(props.kind, props.name, props.extraText))

const filteredPresets = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return presets.value
  return presets.value.filter((preset) =>
    preset.label.toLowerCase().includes(q)
    || preset.slug.includes(q)
    || preset.keywords.some((kw) => kw.toLowerCase().includes(q)),
  )
})

const sourceSummary = computed(() => {
  if (activePreset.value) return activePreset.value.label
  if (isCustomOss.value) return '自定义上传图标'
  return props.name?.trim() || (props.kind === 'brand' ? '未选择品牌图标' : props.kind === 'membership' ? '未选择软件图标' : '未选择平台图标')
})

const sourceBadgeText = computed(() => {
  if (activePreset.value) return '内置图标'
  if (isCustomOss.value) return 'OSS 自定义'
  return '默认首字'
})

const sourceBadgeClass = computed(() => {
  if (activePreset.value) return 'is-preset'
  if (isCustomOss.value) return 'is-oss'
  return 'is-empty'
})

watch(() => [props.kind, props.sessionKey], () => {
  invalidatePendingUpload()
  keyword.value = ''
  mode.value = isCustomOss.value ? 'custom' : 'preset'
})

watch(normalizedValue, (value) => {
  if (value && !isPresetIcon(value)) {
    mode.value = 'custom'
  }
})

onBeforeUnmount(() => {
  invalidatePendingUpload()
})

function shortLabel(label: string) {
  const parts = label.split(/\s+/)
  return parts.length > 1 && /[\u4e00-\u9fa5]/.test(parts[parts.length - 1])
    ? parts[parts.length - 1]
    : label
}

function selectPreset(key: string) {
  invalidatePendingUpload()
  emit('update:modelValue', key)
}

function clearIcon() {
  invalidatePendingUpload()
  emit('update:modelValue', null)
}

async function handleFile(file: File) {
  if (!ALLOWED_TYPES.has(file.type)) {
    ElMessage.warning('图标仅支持 PNG、WebP 或 JPG 图片格式')
    return
  }
  if (file.size > MAX_ICON_BYTES) {
    ElMessage.warning('图标文件大小不能超过 2MB')
    return
  }
  const currentSeq = ++uploadSeq
  setUploading(true)
  try {
    const uploaded = await uploadDictIcon(file)
    if (currentSeq !== uploadSeq) return
    emit('update:modelValue', uploaded.objectKey || uploaded.url)
    ElMessage.success('自定义图标已上传至 OSS')
  } catch (error) {
    if (currentSeq !== uploadSeq) return
    ElMessage.error((error as Error).message || '图标上传失败')
  } finally {
    if (currentSeq === uploadSeq) {
      setUploading(false)
    }
    if (fileInput.value) fileInput.value.value = ''
  }
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) {
    void handleFile(file)
  }
}

function onDrop(event: DragEvent) {
  dragging.value = false
  if (uploading.value) return
  const file = event.dataTransfer?.files?.[0]
  if (file) {
    void handleFile(file)
  }
}
</script>

<style scoped>
.dict-icon-picker {
  width: 100%;
  display: grid;
  gap: 10px;
}

.picker-preview {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 12px;
  border-radius: 14px;
  background: var(--dl-bg-alt);
  border: 1px solid #e1e4dd;
}

.preview-meta {
  min-width: 0;
  flex: 1;
  display: grid;
  gap: 4px;
}

.preview-title {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.preview-title strong {
  font-size: 13px;
  color: var(--dl-text);
}

.source-pill {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
}

.source-pill.is-preset {
  background: var(--dl-accent-soft);
  color: #365707;
}

.source-pill.is-oss {
  background: #e6f2ff;
  color: #16599d;
}

.source-pill.is-empty {
  background: #e2e5de;
  color: var(--dl-text-secondary);
}

.preview-hint {
  margin: 0;
  font-size: 11px;
  line-height: 1.45;
  color: var(--dl-muted);
}

.preview-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 2px;
}

.action-chip {
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #d5dacd;
  background: #ffffff;
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}

.action-chip.suggest {
  border-color: #a6e33a;
  background: #f4ffe0;
  color: #325106;
}

.action-chip.suggest:hover {
  background: var(--dl-accent-soft);
}

.action-chip.clear:hover {
  background: #f5f6f3;
}

.picker-modes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  padding: 4px;
  border-radius: 12px;
  background: var(--dl-bg-alt);
}

.picker-modes button {
  height: 32px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s, color 0.15s, box-shadow 0.15s;
}

.picker-modes button.active {
  background: #ffffff;
  color: var(--dl-text);
  box-shadow: 0 1px 4px rgba(15, 16, 14, 0.08);
}

.preset-panel {
  display: grid;
  gap: 8px;
}

.preset-search {
  width: 100%;
  height: 34px;
  padding: 0 12px;
  border: 1px solid #dce0d6;
  border-radius: 10px;
  background: #ffffff;
  color: var(--dl-text);
  font-size: 12px;
  outline: none;
}

.preset-search:focus {
  border-color: #171915;
  box-shadow: 0 0 0 2px rgba(183, 255, 60, 0.45);
}

.preset-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 7px;
  max-height: 212px;
  overflow-y: auto;
  padding: 2px;
}

.dict-icon-picker.is-compact .preset-grid {
  max-height: 152px;
}

.preset-tile {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 8px 4px;
  border: 1px solid #e4e7e0;
  border-radius: 11px;
  background: #ffffff;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s, transform 0.12s;
}

.preset-tile:hover {
  border-color: #b7c0ae;
  background: #fafbf8;
  transform: translateY(-1px);
}

.preset-tile.selected {
  border-color: #171915;
  background: #f4ffe0;
  box-shadow: 0 0 0 2px rgba(183, 255, 60, 0.65);
}

.preset-tile span {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 10.5px;
  font-weight: 600;
  color: var(--dl-text-secondary);
}

.preset-tile.selected span {
  color: var(--dl-text);
}

.preset-empty {
  padding: 22px 12px;
  border-radius: 12px;
  background: var(--dl-bg-alt);
  text-align: center;
  font-size: 11.5px;
  color: var(--dl-muted);
}

.upload-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 20px 14px;
  border: 1.5px dashed #cfd5c7;
  border-radius: 14px;
  background: #fafbf8;
  text-align: center;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}

.upload-box:hover,
.upload-box.dragging {
  border-color: #171915;
  background: #f4ffe0;
}

.upload-box.disabled {
  opacity: 0.6;
  pointer-events: none;
}

.upload-box strong {
  font-size: 12.5px;
  color: var(--dl-text);
}

.upload-box span {
  font-size: 11px;
  line-height: 1.5;
  color: var(--dl-muted);
}
</style>
