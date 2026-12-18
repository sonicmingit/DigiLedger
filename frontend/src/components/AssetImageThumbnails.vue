<template>
  <div v-if="images.length > 1" class="image-thumbnails" role="group" aria-label="切换物品图片">
    <button
      v-for="(url, index) in images"
      :key="url"
      type="button"
      :aria-pressed="modelValue === index"
      :aria-label="index === 0 ? '查看封面' : `查看第 ${index + 1} 张图片`"
      @click="$emit('update:modelValue', index)"
    >
      <img :src="url" alt="" loading="lazy" />
    </button>
  </div>
</template>

<script setup lang="ts">
defineProps<{ images: string[]; modelValue: number }>()
defineEmits<{ 'update:modelValue': [index: number] }>()
</script>

<style scoped>
.image-thumbnails {
  display: flex;
  gap: 8px;
  min-width: 0;
  overflow-x: auto;
  padding: 3px;
}
.image-thumbnails button {
  flex: 0 0 48px;
  height: 44px;
  padding: 2px;
  border: 1px solid #d9ded4;
  border-radius: 9px;
  background: var(--dl-surface, #fff);
  cursor: pointer;
}
.image-thumbnails button[aria-pressed="true"] { border-color: #648e24; box-shadow: 0 0 0 1px #648e24; }
.image-thumbnails button:focus-visible { outline: 2px solid #648e24; outline-offset: 2px; }
.image-thumbnails img { display: block; width: 100%; height: 100%; border-radius: 6px; object-fit: cover; }
</style>
