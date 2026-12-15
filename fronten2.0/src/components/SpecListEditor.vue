<template>
  <div class="spec-editor">
    <div class="spec-editor-top">
      <div class="preset-bar">
        <span class="preset-label">常用参数快填：</span>
        <button
          v-for="label in availablePresets"
          :key="label"
          type="button"
          class="preset-chip"
          @click="addPreset(label)"
        >
          ＋ {{ label }}
        </button>
      </div>
      <button type="button" class="mode-toggle-btn" @click="togglePasteMode">
        {{ pasteMode ? '返回列表模式' : '文本批量粘贴' }}
      </button>
    </div>

    <div v-if="showLegacyHint && !pasteMode" class="legacy-banner">
      <span>检测到旧版段落格式规格，保留原文不影响展示；也可一键按分号拆分为参数列表。</span>
      <button type="button" class="legacy-split-btn" @click="splitLegacy">一键智能拆分</button>
    </div>

    <div v-if="pasteMode" class="paste-box">
      <el-input
        v-model="pasteText"
        type="textarea"
        :rows="6"
        placeholder="每行一条「参数名：参数值」，或粘贴旧版分号分隔文本，例如：&#10;机身材质：46mm TC4 钛合金表体&#10;屏幕规格：1.54 英寸 LTPO AMOLED 圆屏"
      />
      <div class="paste-actions">
        <span class="paste-hint">支持「参数名：参数值」逐行解析，或点击右侧按分号拆分旧文本。</span>
        <div class="paste-btns">
          <button type="button" class="mini-btn" @click="applyPaste(true)">按换行与分号拆分</button>
          <button type="button" class="mini-btn primary" @click="applyPaste(false)">应用到参数列表</button>
        </div>
      </div>
    </div>

    <div v-else class="spec-list-box">
      <div v-if="!rows.length" class="empty-rows">
        <span>暂未填写配置规格，点击下方「添加一项参数」或上方常用参数快速录入。</span>
      </div>

      <div
        v-for="(row, index) in rows"
        :key="row._key"
        class="spec-edit-row"
        :class="{ dragging: dragIndex === index }"
        draggable="true"
        @dragstart="onDragStart(index)"
        @dragover.prevent="onDragOver(index)"
        @dragend="dragIndex = -1"
      >
        <span class="drag-handle" title="拖拽排序">⋮⋮</span>
        <el-input
          v-model="row.label"
          class="spec-key-input"
          placeholder="参数名（如屏幕）"
          maxlength="100"
          @input="emitChange"
        />
        <el-input
          v-model="row.value"
          class="spec-val-input"
          placeholder="参数具体内容（必填）"
          maxlength="1000"
          @input="emitChange"
        />
        <div class="row-tools">
          <button type="button" class="icon-btn" :disabled="index === 0" title="上移" @click="moveRow(index, -1)">↑</button>
          <button type="button" class="icon-btn" :disabled="index === rows.length - 1" title="下移" @click="moveRow(index, 1)">↓</button>
          <button type="button" class="icon-btn danger" title="删除" @click="removeRow(index)">×</button>
        </div>
      </div>

      <div class="spec-list-footer">
        <button type="button" class="add-row-btn" @click="addRow()">＋ 添加一项参数</button>
        <span class="footer-tip">共 {{ nonEmptyCount }} 项有效参数 · 兼容旧版纯文本格式</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { AssetSpecItem } from '@/types'
import {
  SPEC_PRESET_LABELS,
  formatSpecItems,
  isLegacyUnstructuredSpecs,
  parseSpecItems,
  splitLegacySpecifications
} from '@/utils/specifications'

interface EditableSpecRow {
  _key: number
  label: string
  value: string
}

const props = defineProps<{
  modelValue: AssetSpecItem[]
}>()

const emit = defineEmits<{
  'update:modelValue': [items: AssetSpecItem[]]
}>()

let keySeed = 1
const rows = ref<EditableSpecRow[]>([])
const pasteMode = ref(false)
const pasteText = ref('')
const dragIndex = ref(-1)
let syncingFromInternal = false

function hydrateRows(items: AssetSpecItem[] = []) {
  rows.value = items.map(item => ({
    _key: keySeed++,
    label: item.label || '',
    value: item.value || ''
  }))
}

watch(
  () => props.modelValue,
  next => {
    if (syncingFromInternal) {
      syncingFromInternal = false
      return
    }
    hydrateRows(next || [])
    if (pasteMode.value) {
      pasteText.value = formatSpecItems(next || [])
    }
  },
  { immediate: true, deep: true }
)

const availablePresets = computed(() => {
  const used = new Set(rows.value.map(row => row.label.trim()).filter(Boolean))
  return SPEC_PRESET_LABELS.filter(label => !used.has(label))
})

const nonEmptyCount = computed(() => rows.value.filter(row => row.value.trim().length > 0).length)

const showLegacyHint = computed(() =>
  isLegacyUnstructuredSpecs(rows.value.map(({ label, value }) => ({ label, value })))
)

function emitChange() {
  syncingFromInternal = true
  emit(
    'update:modelValue',
    rows.value.map(row => ({ label: row.label, value: row.value }))
  )
}

function addRow(label = '', value = '') {
  rows.value.push({ _key: keySeed++, label, value })
  emitChange()
}

function addPreset(label: string) {
  pasteMode.value = false
  addRow(label, '')
}

function removeRow(index: number) {
  rows.value.splice(index, 1)
  emitChange()
}

function moveRow(index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= rows.value.length) return
  const [moved] = rows.value.splice(index, 1)
  rows.value.splice(target, 0, moved)
  emitChange()
}

function onDragStart(index: number) {
  dragIndex.value = index
}

function onDragOver(targetIndex: number) {
  if (dragIndex.value < 0 || dragIndex.value === targetIndex) return
  const [moved] = rows.value.splice(dragIndex.value, 1)
  rows.value.splice(targetIndex, 0, moved)
  dragIndex.value = targetIndex
  emitChange()
}

function togglePasteMode() {
  if (!pasteMode.value) {
    pasteText.value = formatSpecItems(rows.value.map(({ label, value }) => ({ label, value })))
    pasteMode.value = true
  } else {
    pasteMode.value = false
  }
}

function applyPaste(bySemicolon: boolean) {
  const parsed = bySemicolon
    ? splitLegacySpecifications(pasteText.value)
    : parseSpecItems(pasteText.value)
  hydrateRows(parsed)
  pasteMode.value = false
  emitChange()
}

function splitLegacy() {
  const raw = rows.value[0]?.value || ''
  const parsed = splitLegacySpecifications(raw)
  if (parsed.length) {
    hydrateRows(parsed)
    emitChange()
  }
}
</script>

<style scoped>
.spec-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.spec-editor-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.preset-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  flex: 1;
  min-width: 0;
}
.preset-label {
  font-size: 11px;
  color: var(--dl-muted);
}
.preset-chip {
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  border: 1px solid #dfe7d4;
  background: #f4f7ef;
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  transition: background .15s, border-color .15s;
}
.preset-chip:hover {
  background: #e8ffc0;
  border-color: #c2e880;
}
.mode-toggle-btn {
  height: 28px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid #dfe2db;
  background: #fff;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
}
.mode-toggle-btn:hover {
  background: #f1f3ee;
  color: var(--dl-text);
}

.legacy-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 12px;
  border-radius: 12px;
  background: #fafcf5;
  border: 1px solid #e1ecd0;
  font-size: 11.5px;
  color: #465831;
}
.legacy-split-btn {
  height: 26px;
  padding: 0 10px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}

.spec-list-box {
  border: 1px solid #e3e6de;
  border-radius: 16px;
  padding: 12px;
  background: #f7f8f5;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.empty-rows {
  padding: 12px 6px;
  text-align: center;
  color: var(--dl-muted);
  font-size: 12px;
}
.spec-edit-row {
  display: grid;
  grid-template-columns: 20px 150px minmax(0, 1fr) auto;
  gap: 8px;
  align-items: center;
}
.spec-edit-row.dragging {
  opacity: 0.45;
}
.drag-handle {
  text-align: center;
  color: #9ba196;
  font-size: 13px;
  letter-spacing: -1px;
  cursor: grab;
  user-select: none;
}
.spec-key-input :deep(.el-input__wrapper) {
  background: #fbfcf9;
}
.row-tools {
  display: flex;
  align-items: center;
  gap: 3px;
}
.icon-btn {
  width: 26px;
  height: 26px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  display: grid;
  place-items: center;
}
.icon-btn:hover:not(:disabled) {
  background: #eaece6;
  color: var(--dl-text);
}
.icon-btn.danger:hover {
  background: #fdecec;
  color: var(--dl-danger);
}
.icon-btn:disabled {
  opacity: 0.3;
  cursor: not-allowed;
}

.spec-list-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 4px;
  padding-top: 9px;
  border-top: 1px dashed #dce0d6;
  flex-wrap: wrap;
}
.add-row-btn {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #d5dcd0;
  background: #fff;
  color: var(--dl-text);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.add-row-btn:hover {
  background: #eef6e2;
  border-color: #bdd98a;
}
.footer-tip {
  font-size: 11px;
  color: var(--dl-muted);
}

.paste-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.paste-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.paste-hint {
  font-size: 11px;
  color: var(--dl-muted);
}
.paste-btns {
  display: flex;
  gap: 8px;
}
.mini-btn {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #d6dcd0;
  background: #fff;
  color: var(--dl-text);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
}
.mini-btn.primary {
  border-color: transparent;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-weight: 700;
}

@media (max-width: 640px) {
  .spec-edit-row {
    grid-template-columns: 1fr;
    padding: 8px;
    border-radius: 12px;
    background: #fff;
    border: 1px solid #ecefe8;
  }
  .drag-handle {
    display: none;
  }
  .row-tools {
    justify-content: flex-end;
  }
}
</style>
