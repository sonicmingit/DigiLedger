<template>
  <div class="quick-select">
    <el-cascader :model-value="modelValue" :options="categories" :props="{ checkStrictly: true, emitPath: false, label: 'name', value: 'id', children: 'children' }" clearable placeholder="请选择分类" @update:model-value="emit('update:modelValue', $event)" />
    <button class="quick-add" type="button" aria-label="新增分类" title="新增分类" @click="open = true">＋</button>
  </div>
  <el-dialog v-model="open" title="新增分类" width="440px" class="dl-dialog" align-center append-to-body>
    <div class="dl-modal-card">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="分类名称" required><el-input v-model="form.name" placeholder="例如：投影仪" @keyup.enter="save" /></el-form-item>
        <el-form-item label="上级分类" style="margin-bottom:0"><el-tree-select v-model="form.parentId" :data="categories" check-strictly clearable :props="{ label: 'name', value: 'id', children: 'children' }" placeholder="无（根分类）" /></el-form-item>
      </el-form>
    </div>
    <template #footer><div class="quick-dialog-actions"><button type="button" class="dl-btn-cancel" @click="open=false">取消</button><button type="button" class="dl-btn-save" :disabled="saving" @click="save">{{ saving ? '保存中…' : '创建并选择' }}</button></div></template>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createCategory } from '@/api/settings'
import type { CategoryNode } from '@/types'

defineProps<{ modelValue?: number; categories: CategoryNode[] }>()
const emit = defineEmits<{ 'update:modelValue': [value: number | undefined]; created: [category: CategoryNode] }>()
const open = ref(false); const saving = ref(false); const form = reactive<{ name: string; parentId?: number }>({ name: '' })
async function save() {
  if (!form.name.trim()) return ElMessage.warning('请输入分类名称')
  saving.value = true
  try {
    // 省略 sort，由服务端追加到同级末尾，避免新分类插到同级最前。
    const id = await createCategory({ name: form.name.trim(), parentId: form.parentId })
    const category = { id, name: form.name.trim(), parentId: form.parentId || null, level: 1, sort: 0, children: [] }
    emit('created', category); emit('update:modelValue', category.id); open.value = false; form.name = ''; form.parentId = undefined
    ElMessage.success('分类已新增并选中')
  } catch (error) { ElMessage.error((error as Error).message) } finally { saving.value = false }
}
</script>

<style scoped>
.quick-select{width:100%;flex:1 1 100%;display:flex;align-items:center;min-width:0;gap:8px}.quick-select :deep(.el-cascader){display:block;flex:1 1 0;min-width:0;width:100%}.quick-select :deep(.el-cascader .el-input){width:100%}.quick-add{flex:none;width:40px;height:40px;padding:0;border:1px solid #d5e2c2;border-radius:12px;background:#f3fae7;color:#3f620c;font-size:19px;line-height:1;display:grid;place-items:center;cursor:pointer;transition:.16s ease}.quick-add:hover{border-color:#94d72d;background:var(--dl-accent-soft);transform:translateY(-1px)}.quick-dialog-actions{display:flex;justify-content:flex-end;gap:10px}
</style>
