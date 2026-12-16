<template>
  <div class="md-editor">
    <div class="md-toolbar">
      <div class="md-tools">
        <button type="button" class="tool-btn" title="小标题" @click="insertPrefix('#### ', '小标题')">H</button>
        <button type="button" class="tool-btn" title="加粗" @click="wrapSelection('**', '**', '重点内容')"><strong>B</strong></button>
        <button type="button" class="tool-btn" title="斜体" @click="wrapSelection('*', '*', '斜体内容')"><em>I</em></button>
        <span class="tool-sep" />
        <button type="button" class="tool-btn" title="无序列表" @click="insertPrefix('- ', '列表项')">• 列表</button>
        <button type="button" class="tool-btn" title="待办清单" @click="insertPrefix('- [x] ', '已完成事项')">☑ 待办</button>
        <button type="button" class="tool-btn" title="引用块" @click="insertPrefix('> ', '净花费或补充说明')">❝ 引用</button>
        <button type="button" class="tool-btn" title="金额/代码高亮" @click="wrapSelection('`', '`', '¥0.00')">`高亮`</button>
        <button type="button" class="tool-btn" title="插入链接" @click="wrapSelection('[', '](https://)', '链接文字')">🔗 链接</button>
      </div>

      <div class="md-modes" role="tablist" aria-label="备注编辑模式">
        <button type="button" :class="{ active: mode === 'edit' }" @click="mode = 'edit'">编辑</button>
        <button type="button" :class="{ active: mode === 'split' }" @click="mode = 'split'">分栏</button>
        <button type="button" :class="{ active: mode === 'preview' }" @click="mode = 'preview'">预览</button>
      </div>
    </div>

    <div class="md-body-grid" :class="`mode-${mode}`">
      <textarea
        v-if="mode !== 'preview'"
        ref="textareaRef"
        :value="modelValue || ''"
        class="md-textarea"
        :rows="rows"
        :placeholder="placeholder"
        @input="onInput"
      />
      <div v-if="mode !== 'edit'" class="md-preview">
        <div v-if="renderedHtml" class="dl-markdown" v-html="renderedHtml" />
        <div v-else class="md-empty">暂无备注内容，支持标题、加粗、列表、引用、待办勾选与外链。</div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { renderSafeMarkdown } from '@/utils/markdown'

const props = withDefaults(defineProps<{
  modelValue?: string
  placeholder?: string
  rows?: number
}>(), {
  modelValue: '',
  placeholder: '支持 Markdown：可用 **加粗**、- 列表、> 引用块、- [x] 待办或 `¥金额` 高亮留存购入明细',
  rows: 6
})

const emit = defineEmits<{
  'update:modelValue': [value: string]
}>()

const mode = ref<'edit' | 'split' | 'preview'>('split')
const textareaRef = ref<HTMLTextAreaElement>()
const renderedHtml = computed(() => renderSafeMarkdown(props.modelValue))

function onInput(event: Event) {
  emit('update:modelValue', (event.target as HTMLTextAreaElement).value)
}

function wrapSelection(before: string, after: string, fallback: string) {
  if (mode.value === 'preview') mode.value = 'split'
  const current = props.modelValue || ''
  const el = textareaRef.value
  const start = el ? el.selectionStart : current.length
  const end = el ? el.selectionEnd : current.length
  const selected = current.slice(start, end) || fallback
  const next = current.slice(0, start) + before + selected + after + current.slice(end)
  emit('update:modelValue', next)
  nextTick(() => {
    const target = textareaRef.value
    if (!target) return
    target.focus()
    target.setSelectionRange(start + before.length, start + before.length + selected.length)
  })
}

function insertPrefix(prefix: string, fallback: string) {
  if (mode.value === 'preview') mode.value = 'split'
  const current = props.modelValue || ''
  const el = textareaRef.value
  const start = el ? el.selectionStart : current.length
  const end = el ? el.selectionEnd : current.length
  const lineStart = current.lastIndexOf('\n', Math.max(0, start - 1)) + 1
  const selected = current.slice(start, end)
  const insertion = selected ? `${prefix}${selected}` : `${prefix}${fallback}`
  const needsNewline = start > lineStart && current.slice(lineStart, start).trim().length > 0
  const prefixText = needsNewline ? `\n${insertion}` : insertion
  const next = current.slice(0, start) + prefixText + current.slice(end)
  emit('update:modelValue', next)
  nextTick(() => {
    const target = textareaRef.value
    if (!target) return
    target.focus()
    const pos = start + prefixText.length
    target.setSelectionRange(pos, pos)
  })
}
</script>

<style scoped>
.md-editor {
  width: 100%;
  border: 1px solid #dfe2db;
  border-radius: 14px;
  overflow: hidden;
  background: #fff;
}
.md-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  flex-wrap: wrap;
  padding: 7px 10px;
  background: #f6f7f4;
  border-bottom: 1px solid #e6e9e1;
}
.md-tools {
  display: flex;
  align-items: center;
  gap: 3px;
  flex-wrap: wrap;
}
.tool-btn {
  height: 26px;
  min-width: 28px;
  padding: 0 7px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
}
.tool-btn:hover {
  background: #e8ece2;
  color: var(--dl-text);
}
.tool-sep {
  width: 1px;
  height: 14px;
  background: #d8ddd2;
  margin: 0 3px;
}
.md-modes {
  display: inline-flex;
  padding: 2px;
  border-radius: 8px;
  background: #e8ebe4;
  gap: 2px;
}
.md-modes button {
  height: 23px;
  padding: 0 9px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.md-modes button.active {
  background: #fff;
  color: var(--dl-text);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.07);
}

.md-body-grid {
  display: grid;
  min-height: 156px;
}
.md-body-grid.mode-split {
  grid-template-columns: 1fr 1fr;
}
.md-body-grid.mode-edit,
.md-body-grid.mode-preview {
  grid-template-columns: 1fr;
}
.md-textarea {
  width: 100%;
  min-height: 156px;
  padding: 12px 13px;
  border: 0;
  outline: 0;
  resize: vertical;
  background: #fcfdf9;
  color: var(--dl-text);
  font-family: var(--dl-font-mono);
  font-size: 12px;
  line-height: 1.65;
}
.mode-split .md-textarea {
  border-right: 1px solid #e6e9e1;
}
.md-preview {
  padding: 12px 14px;
  background: #fff;
  overflow: auto;
  max-height: 280px;
}
.md-empty {
  color: var(--dl-muted);
  font-size: 12px;
  line-height: 1.6;
}

.dl-markdown {
  font-size: 12.5px;
  line-height: 1.68;
  color: var(--dl-text-secondary);
  word-break: break-word;
}
.dl-markdown :deep(h1),
.dl-markdown :deep(h2),
.dl-markdown :deep(h3),
.dl-markdown :deep(h4) {
  margin: 0 0 8px;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--dl-text);
}
.dl-markdown :deep(p) {
  margin: 0 0 8px;
}
.dl-markdown :deep(p:last-child) {
  margin-bottom: 0;
}
.dl-markdown :deep(ul),
.dl-markdown :deep(ol) {
  margin: 0 0 8px;
  padding-left: 18px;
}
.dl-markdown :deep(li) {
  margin-bottom: 4px;
}
.dl-markdown :deep(strong) {
  color: var(--dl-text);
}
.dl-markdown :deep(code) {
  padding: 1px 6px;
  border-radius: 6px;
  background: #eef3e5;
  color: #2f4d08;
  font-family: var(--dl-font-mono);
  font-size: 11.5px;
  font-weight: 700;
}
.dl-markdown :deep(blockquote) {
  margin: 6px 0 8px;
  padding: 8px 12px;
  border-radius: 10px;
  background: #fafcf7;
  border: 1px solid #e3ecd3;
  border-left: 3px solid var(--dl-lime);
  color: var(--dl-text);
}
.dl-markdown :deep(a) {
  color: #3d5f0b;
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 2px;
}
.dl-markdown :deep(input[type='checkbox']) {
  accent-color: #0f100e;
  margin-right: 6px;
}

@media (max-width: 700px) {
  .md-body-grid.mode-split {
    grid-template-columns: 1fr;
  }
  .mode-split .md-textarea {
    border-right: 0;
    border-bottom: 1px solid #e6e9e1;
  }
}
</style>
