<template>
  <div class="quick-select">
    <el-select :model-value="modelValue" clearable filterable placeholder="请选择品牌" @update:model-value="emit('update:modelValue', $event)">
      <template v-if="selectedBrand" #prefix>
        <DictIconBadge :icon="selectedBrand.icon" :name="selectedBrand.name" :initial="selectedBrand.initial" kind="brand" size="xs" />
      </template>
      <el-option v-for="brand in brands" :key="brand.id" :label="brand.name" :value="brand.id">
        <span class="dl-icon-option">
          <DictIconBadge :icon="brand.icon" :name="brand.name" :initial="brand.initial" kind="brand" size="xs" />
          <span>{{ brand.name }}</span>
        </span>
      </el-option>
    </el-select>
    <button class="quick-add" type="button" aria-label="新增品牌" title="新增品牌" @click="open = true">＋</button>
  </div>
  <el-dialog v-model="open" title="新增品牌" width="460px" class="dl-dialog" align-center append-to-body>
    <div class="dl-modal-card">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="品牌名称" required><el-input v-model="form.name" placeholder="例如：Bambu Lab" @keyup.enter="save" /></el-form-item>
        <el-form-item label="别名"><el-input v-model="form.alias" placeholder="可选，如中文简称" /></el-form-item>
        <el-form-item label="品牌图标" style="margin-bottom:0">
          <DictIconPicker
            v-model="form.icon"
            kind="brand"
            :name="form.name"
            :extra-text="form.alias"
            :session-key="open ? 'quick-brand-open' : 'quick-brand-closed'"
            compact
            @uploading-change="uploadingIcon = $event"
          />
        </el-form-item>
      </el-form>
    </div>
    <template #footer><div class="quick-dialog-actions"><button type="button" class="dl-btn-cancel" @click="open=false">取消</button><button type="button" class="dl-btn-save" :disabled="saving || uploadingIcon" @click="save">{{ saving ? '保存中…' : uploadingIcon ? '图标上传中…' : '创建并选择' }}</button></div></template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createBrand } from '@/api/settings'
import type { BrandItem } from '@/types'
import DictIconBadge from './DictIconBadge.vue'
import DictIconPicker from './DictIconPicker.vue'

const props = defineProps<{ modelValue?: number; brands: BrandItem[] }>()
const emit = defineEmits<{ 'update:modelValue': [value: number | undefined]; created: [brand: BrandItem] }>()
const open = ref(false)
const saving = ref(false)
const uploadingIcon = ref(false)
const form = reactive<{ name: string; alias: string; icon: string | null }>({ name: '', alias: '', icon: null })
const selectedBrand = computed(() => props.brands.find((item) => item.id === props.modelValue))

watch(open, (visible) => {
  if (!visible) {
    uploadingIcon.value = false
  }
})

async function save() {
  if (uploadingIcon.value) return ElMessage.warning('图标上传中，请稍候保存')
  if (!form.name.trim()) return ElMessage.warning('请输入品牌名称')
  saving.value = true
  // 冻结本次提交快照，避免请求期间用户交互或关闭弹窗污染本地回填数据。
  const snapshotName = form.name.trim()
  const snapshotAlias = form.alias.trim() || undefined
  const snapshotIcon = form.icon || null
  try {
    const id = await createBrand({ name: snapshotName, alias: snapshotAlias, icon: snapshotIcon ?? '' })
    const brand: BrandItem = {
      id,
      name: snapshotName,
      alias: snapshotAlias,
      icon: snapshotIcon,
    }
    emit('created', brand)
    emit('update:modelValue', brand.id)
    open.value = false
    form.name = ''
    form.alias = ''
    form.icon = null
    ElMessage.success('品牌已新增并选中')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.quick-select{width:100%;flex:1 1 100%;display:flex;align-items:center;min-width:0;gap:8px}.quick-select :deep(.el-select){display:block;flex:1 1 0;min-width:0;width:100%}.quick-select :deep(.el-select__wrapper){min-width:0}.quick-add{flex:none;width:40px;height:40px;padding:0;border:1px solid #d5e2c2;border-radius:12px;background:#f3fae7;color:#3f620c;font-size:19px;line-height:1;display:grid;place-items:center;cursor:pointer;transition:.16s ease}.quick-add:hover{border-color:#94d72d;background:var(--dl-accent-soft);transform:translateY(-1px)}.quick-dialog-actions{display:flex;justify-content:flex-end;gap:10px}
</style>
