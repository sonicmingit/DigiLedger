<template>
  <div
    class="attachment-dropzone"
    :class="{ compact, panel, disabled, dragging }"
    tabindex="0"
    role="button"
    :aria-label="label"
    @click="chooseFiles"
    @keydown.enter.prevent="chooseFiles"
    @keydown.space.prevent="chooseFiles"
    @dragenter.prevent="dragging = true"
    @dragover.prevent="dragging = true"
    @dragleave.prevent="dragging = false"
    @drop.prevent="handleDrop"
    @paste="handlePaste"
  >
    <input ref="fileInput" class="file-input" type="file" :accept="accept" :multiple="multiple" @change="handleChange" />
    <span class="dropzone-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" />
        <polyline points="17 8 12 3 7 8" />
        <line x1="12" y1="3" x2="12" y2="15" />
      </svg>
    </span>
    <span class="dropzone-copy">
      <strong>{{ label }}</strong>
      <small>{{ hint }}</small>
    </span>
    <span v-if="!panel" class="dropzone-cta">
      {{ disabled ? '上传中…' : '选择文件' }}
    </span>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const props = withDefaults(defineProps<{
  label?: string
  hint?: string
  accept?: string
  multiple?: boolean
  compact?: boolean
  panel?: boolean
  disabled?: boolean
}>(), {
  label: '上传附件',
  hint: '拖拽文件、点击选择，或直接 Ctrl+V 粘贴截图',
  accept: '',
  multiple: true,
  compact: false,
  panel: false,
  disabled: false
})
const emit = defineEmits<{ files: [files: File[]] }>()
const fileInput = ref<HTMLInputElement>()
const dragging = ref(false)

function emitFiles(files: File[]) {
  const selected = props.multiple ? files : files.slice(0, 1)
  if (selected.length && !props.disabled) emit('files', selected)
}
function chooseFiles() { if (!props.disabled) fileInput.value?.click() }
function handleChange(event: Event) {
  emitFiles(Array.from((event.target as HTMLInputElement).files || []))
  ;(event.target as HTMLInputElement).value = ''
}
function handleDrop(event: DragEvent) {
  dragging.value = false
  emitFiles(Array.from(event.dataTransfer?.files || []))
}
function handlePaste(event: ClipboardEvent) {
  const files = Array.from(event.clipboardData?.files || [])
  if (files.length) {
    event.preventDefault()
    emitFiles(files)
  }
}
</script>

<style scoped>
.attachment-dropzone {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  min-height: 68px;
  box-sizing: border-box;
  padding: 11px 14px;
  border: 1.5px dashed #d2dacb;
  border-radius: 14px;
  background: linear-gradient(180deg, #fbfcf9 0%, #f5f7f2 100%);
  color: var(--dl-text);
  line-height: 1.35;
  cursor: pointer;
  outline: none;
  transition: border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}
.attachment-dropzone:hover,
.attachment-dropzone:focus-visible,
.attachment-dropzone.dragging {
  border-color: #84c51e;
  background: linear-gradient(180deg, #f8ffec 0%, #effed6 100%);
  box-shadow: 0 4px 14px rgba(132, 197, 30, 0.12);
}
.attachment-dropzone:hover .dropzone-icon,
.attachment-dropzone:focus-visible .dropzone-icon,
.attachment-dropzone.dragging .dropzone-icon {
  background: var(--dl-black);
  color: var(--dl-lime);
  transform: translateY(-1px);
}
.attachment-dropzone:hover .dropzone-cta {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: var(--dl-lime);
}
.attachment-dropzone.disabled {
  pointer-events: none;
  opacity: 0.55;
}
.attachment-dropzone.compact {
  min-height: 62px;
  padding: 10px 13px;
}

.attachment-dropzone.panel {
  min-height: 152px;
  flex-direction: column;
  justify-content: center;
  text-align: center;
  padding: 22px 20px;
  gap: 10px;
}
.attachment-dropzone.panel .dropzone-icon {
  width: 44px;
  height: 44px;
  border-radius: 14px;
}
.attachment-dropzone.panel .dropzone-icon svg {
  width: 20px;
  height: 20px;
}
.attachment-dropzone.panel .dropzone-copy {
  align-items: center;
}
.attachment-dropzone.panel .dropzone-copy strong {
  font-size: 13.5px;
}
.attachment-dropzone.panel .dropzone-copy small {
  white-space: normal;
  font-size: 11.5px;
}

.file-input {
  display: none;
}

.dropzone-icon {
  width: 36px;
  height: 36px;
  border-radius: 11px;
  background: #eaf4d8;
  color: #3d5f0b;
  display: inline-grid;
  place-items: center;
  flex: none;
  transition: background 0.16s ease, color 0.16s ease, transform 0.16s ease;
}
.dropzone-icon svg {
  width: 17px;
  height: 17px;
  display: block;
}

.dropzone-copy {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1;
  min-width: 0;
  line-height: 1.35;
}
.dropzone-copy strong {
  font-size: 12.5px;
  font-weight: 700;
  color: var(--dl-text);
  line-height: 1.35;
}
.dropzone-copy small {
  color: var(--dl-muted);
  font-size: 11px;
  line-height: 1.35;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dropzone-cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 28px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid #d5dcd0;
  background: #ffffff;
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
  flex: none;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

@media (max-width: 520px) {
  .dropzone-cta {
    display: none;
  }
}
</style>
