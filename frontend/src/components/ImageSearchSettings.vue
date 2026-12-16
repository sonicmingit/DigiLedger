<template>
  <section class="search-settings">
    <header class="dark-banner">
      <div>
        <span class="eyebrow mono">IMAGE SOURCING</span>
        <h2>搜图配置</h2>
        <p>控制“新增物品 → 外接服务搜图”中可选的封面来源；服务需先在“外接 API”保存密钥并开启。</p>
      </div>
      <div class="selection-counter">
        <span>已启用来源</span>
        <strong class="mono">{{ selected.length }}</strong>
      </div>
    </header>

    <div v-if="loading" class="dark-loading">
      <div class="state-spinner" />
      <span>正在读取搜图服务配置…</span>
    </div>

    <template v-else>
      <div class="source-list">
        <label
          v-for="provider in providers"
          :key="provider.name"
          class="source-card"
          :class="{ unavailable: !provider.available, selected: selected.includes(provider.name) }"
        >
          <el-checkbox
            :model-value="selected.includes(provider.name)"
            :disabled="!provider.available"
            @change="(val: unknown) => toggleProvider(provider.name, Boolean(val))"
          />
          <div class="source-copy">
            <strong>{{ provider.displayName }}</strong>
            <p>{{ provider.description }}</p>
          </div>
          <span class="source-status" :class="{ active: selected.includes(provider.name), disabled: !provider.available }">
            {{ provider.available ? (selected.includes(provider.name) ? '用于搜图' : '可选择') : '请先配置' }}
          </span>
        </label>
      </div>

      <div v-if="!providers.some(item => item.available)" class="empty-dark-note">
        <strong>暂无可用搜图服务</strong>
        <p>请先切换到“外接 API”保存密钥并打开对应服务开关。</p>
      </div>

      <footer class="card save-bar">
        <p>MT Photos 在保存 API Key 并启用后也会同步出现在此处供勾选。</p>
        <PrimaryButton label="保存搜图配置" :loading="saving" @click="save" />
      </footer>
    </template>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchImageSearchProviders, saveImageSearchProviders } from '@/api/settings'
import type { ImageSearchProvider } from '@/types'
import PrimaryButton from './PrimaryButton.vue'

const providers = ref<ImageSearchProvider[]>([])
const selected = ref<string[]>([])
const loading = ref(true)
const saving = ref(false)

async function load() {
  loading.value = true
  try {
    const response = await fetchImageSearchProviders()
    providers.value = response.providers
    selected.value = response.enabledProviders
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    loading.value = false
  }
}

function toggleProvider(name: string, checked: boolean) {
  if (checked) {
    if (!selected.value.includes(name)) selected.value = [...selected.value, name]
  } else {
    selected.value = selected.value.filter(item => item !== name)
  }
}

async function save() {
  saving.value = true
  try {
    await saveImageSearchProviders(selected.value)
    ElMessage.success('搜图配置已保存')
    await load()
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.search-settings { display: grid; gap: 16px; }

.dark-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  padding: 22px 26px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
}
.eyebrow { display: block; color: var(--dl-lime); font-size: 10.5px; font-weight: 800; letter-spacing: .14em; }
.dark-banner h2 { margin: 6px 0 6px; font-size: 22px; font-weight: 800; }
.dark-banner p { margin: 0; max-width: 620px; color: #a7aea1; font-size: 12.5px; line-height: 1.6; }

.selection-counter {
  flex: none;
  min-width: 112px;
  padding: 12px 18px;
  border-radius: 16px;
  background: #171b14;
  border: 1px solid #2d3328;
  text-align: center;
}
.selection-counter span { display: block; font-size: 10.5px; color: #9ea598; }
.selection-counter strong { display: block; margin-top: 4px; font-size: 26px; line-height: 1.1; color: var(--dl-lime); }

.dark-loading,
.empty-dark-note {
  padding: 36px 24px;
  border-radius: 20px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  text-align: center;
}
.dark-loading span,
.empty-dark-note p { margin: 0; font-size: 12px; color: #9ea598; }

.source-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
.source-card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: start;
  gap: 14px;
  min-height: 102px;
  padding: 18px 20px;
  border-radius: 20px;
  border: 1.5px solid #e3e6de;
  background: #fff;
  cursor: pointer;
  transition: border-color .15s, box-shadow .15s, transform .15s, background .15s;
}
.source-card:hover:not(.unavailable) { border-color: #aeb6a8; transform: translateY(-1px); }
.source-card.selected {
  border-color: var(--dl-black);
  background: #f6ffdf;
  box-shadow: 0 0 0 2px var(--dl-lime);
}
.source-card.unavailable { background: #f3f5f0; cursor: not-allowed; opacity: .68; }
.source-copy strong { font-size: 14px; font-weight: 800; color: var(--dl-text); }
.source-copy p { margin: 5px 0 0; font-size: 12px; color: var(--dl-text-secondary); line-height: 1.55; }

.source-status {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.source-status.active { background: var(--dl-black); color: var(--dl-lime); }
.source-status.disabled { background: #e8ebe4; color: #8c9386; }

.save-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 22px;
  border: 1px solid #e3e6de;
}
.save-bar p { margin: 0; font-size: 12px; color: var(--dl-text-secondary); }

@media (max-width: 860px) {
  .source-list { grid-template-columns: 1fr; }
  .dark-banner, .save-bar { flex-direction: column; align-items: flex-start; }
  .selection-counter { width: 100%; }
}
</style>
