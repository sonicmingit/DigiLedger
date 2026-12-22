<template>
  <span
    class="dict-icon-badge"
    :class="[`is-${size}`, { 'is-fallback': !showImage, 'is-platform': kind === 'platform' }]"
    :title="badgeTitle"
    aria-hidden="true"
  >
    <img
      v-if="showImage"
      :src="resolvedUrl"
      :alt="name || ''"
      loading="lazy"
      decoding="async"
      @error="imageFailed = true"
    />
    <span v-else class="fallback-text">{{ fallbackText }}</span>
  </span>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { findDictIconPreset, resolveDictIconUrl, type DictIconKind } from '@/constants/dictIcons'

const props = withDefaults(defineProps<{
  icon?: string | null
  name?: string | null
  initial?: string | null
  kind?: DictIconKind
  size?: 'xs' | 'sm' | 'md' | 'lg'
}>(), {
  kind: 'brand',
  size: 'md',
})

const imageFailed = ref(false)
const resolvedUrl = computed(() => resolveDictIconUrl(props.icon))
const showImage = computed(() => Boolean(resolvedUrl.value) && !imageFailed.value)

watch(resolvedUrl, () => {
  imageFailed.value = false
})

const fallbackText = computed(() => {
  const init = (props.initial || '').trim()
  if (props.kind === 'brand' && init) {
    return init.slice(0, 2).toUpperCase()
  }
  const cleanName = (props.name || '').trim()
  if (!cleanName) return props.kind === 'platform' ? '平' : props.kind === 'membership' ? '会' : props.kind === 'use-platform' ? '端' : props.kind === 'quick-login' ? '登' : '品'
  const firstChar = Array.from(cleanName)[0] || ''
  return /[a-z]/i.test(firstChar) ? firstChar.toUpperCase() : firstChar
})

const badgeTitle = computed(() => {
  const preset = findDictIconPreset(props.icon)
  return preset?.label || props.name || ''
})
</script>

<style scoped>
.dict-icon-badge {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  border: 1px solid rgba(23, 25, 21, 0.09);
  box-shadow: 0 1px 2px rgba(15, 16, 14, 0.04);
  overflow: hidden;
  user-select: none;
  vertical-align: middle;
}

.dict-icon-badge img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: contain;
}

.dict-icon-badge.is-fallback {
  background: #f1f3ee;
  border-color: rgba(23, 25, 21, 0.08);
  color: #2f332c;
}

.dict-icon-badge.is-fallback.is-platform {
  background: #eef2f6;
  color: #283546;
}

.fallback-text {
  font-weight: 800;
  line-height: 1;
  letter-spacing: -0.02em;
}

.dict-icon-badge.is-xs {
  width: 20px;
  height: 20px;
  padding: 1.5px;
  border-radius: 5px;
}

.dict-icon-badge.is-xs .fallback-text {
  font-size: 10px;
}

.dict-icon-badge.is-sm {
  width: 22px;
  height: 22px;
  padding: 2.5px;
  border-radius: 6px;
}

.dict-icon-badge.is-sm .fallback-text {
  font-size: 10.5px;
}

.dict-icon-badge.is-md {
  width: 28px;
  height: 28px;
  padding: 3px;
  border-radius: 8px;
}

.dict-icon-badge.is-md .fallback-text {
  font-size: 12px;
}

.dict-icon-badge.is-lg {
  width: 48px;
  height: 48px;
  padding: 5px;
  border-radius: 13px;
}

.dict-icon-badge.is-lg .fallback-text {
  font-size: 18px;
}
</style>
