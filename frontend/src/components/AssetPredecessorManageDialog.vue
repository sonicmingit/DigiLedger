<template>
  <el-dialog
    :model-value="modelValue"
    :title="asset.predecessorAssetId ? '更换上代产品' : '关联上代产品'"
    width="min(700px, calc(100vw - 32px))"
    class="dl-dialog"
    align-center
    destroy-on-close
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <div class="manage-stack">
      <div class="dl-modal-banner">
        <div class="manage-banner-copy">
          <span class="manage-category">{{ categoryLabel }}</span>
          <strong>{{ asset.name }}</strong>
          <small v-if="asset.upgradeContext?.routeIds.length">保存后会更新升级路线。选中的物品如果还未加入路线，将自动加入。</small>
          <small v-else>可以选择同类别物品进行对比。</small>
        </div>
      </div>

      <div class="dl-modal-card">
        <el-form label-position="top" class="dialog-form">
          <el-form-item label="选择上代产品" style="margin-bottom: 0">
            <AssetPredecessorPicker
              v-model="selectedId"
              :category-id="asset.categoryId"
              :exclude-asset-id="asset.id"
              :selected="asset.predecessorAsset"
              :current-purchase="currentPurchase"
              @preview="preview"
            />
          </el-form-item>
        </el-form>
      </div>
    </div>

    <template #footer>
      <div class="manage-footer">
        <button type="button" class="dl-btn-cancel" :disabled="saving" @click="$emit('update:modelValue', false)">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving || !changed" @click="save">
          {{ saving ? '保存中…' : '保存关联' }}
        </button>
      </div>
    </template>
  </el-dialog>

  <AssetPreviewDialog v-model="previewOpen" :asset-id="previewId" :category-label="categoryLabel" new-tab />
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { updateAssetPredecessor } from '@/api/assets'
import type { AssetDetail } from '@/types'
import { primaryPurchaseRecord } from '@/utils/predecessor'
import AssetPredecessorPicker from './AssetPredecessorPicker.vue'
import AssetPreviewDialog from './AssetPreviewDialog.vue'

const props = defineProps<{ modelValue: boolean; asset: AssetDetail; categoryLabel: string }>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; saved: [] }>()
const selectedId = ref<number | null>(null)
const saving = ref(false)
const previewOpen = ref(false)
const previewId = ref<number>()
const currentPurchase = computed(() => primaryPurchaseRecord(props.asset.purchases))
const changed = computed(() => selectedId.value !== (props.asset.predecessorAssetId ?? null))

watch(() => [props.modelValue, props.asset.id] as const, ([open]) => {
  if (open) selectedId.value = props.asset.predecessorAssetId ?? null
  else previewOpen.value = false
})

function preview(id: number) {
  previewId.value = id
  previewOpen.value = true
}

async function save() {
  if (!changed.value || saving.value || props.asset.upgradeContext?.editable === false) return
  saving.value = true
  try {
    await updateAssetPredecessor(props.asset.id, selectedId.value)
    ElMessage.success('上代产品关联已保存')
    emit('update:modelValue', false)
    emit('saved')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.manage-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.manage-banner-copy {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 5px;
}
.manage-category {
  padding: 2px 9px;
  border-radius: 999px;
  background: rgba(183, 255, 60, 0.18);
  color: var(--dl-lime);
  font-size: 10.5px;
  font-weight: 700;
}
.manage-banner-copy > strong {
  color: #fff;
  font-size: 16px;
  overflow-wrap: anywhere;
}
.manage-banner-copy > small {
  color: #9ba196;
  font-size: 11.5px;
  line-height: 1.5;
}
.manage-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
</style>
