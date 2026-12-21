<template>
  <div class="membership-settings-panel">
    <section v-if="section === 'all' || section === 'remind'" class="card panel-card">
      <div class="panel-head">
        <div>
          <h2>数字会员提醒设置</h2>
          <p>默认提醒天数对未单独配置阈值的周期会员生效（范围 1–365 天，含逾期）。</p>
        </div>
        <div class="remind-inline">
          <el-input-number v-model="defaultRemindDays" :min="1" :max="365" controls-position="right" style="width: 130px" />
          <span class="unit">天</span>
          <button type="button" class="dl-btn-save" :disabled="savingSetting" @click="saveSetting">
            {{ savingSetting ? '保存中…' : '保存' }}
          </button>
          <button v-if="section === 'remind'" type="button" class="secondary-button" @click="emit('open-categories')">
            管理会员分类
          </button>
        </div>
      </div>
    </section>

    <section
      v-if="section === 'all' || section === 'categories'"
      class="card panel-card"
      :style="section === 'all' ? 'margin-top: 20px' : ''"
    >
      <div class="panel-head">
        <div>
          <h2>会员独立分类（{{ categories.length }} 项）</h2>
          <p>与硬件物品分类隔离；支持新增、编辑名称/颜色/排序。被会员引用或编码为 other 的分类不可删除。</p>
        </div>
        <PrimaryButton label="新增分类" :icon="plusIcon" @click="openCreate" />
      </div>

      <div class="cat-grid">
        <div v-for="c in categories" :key="c.id" class="cat-item">
          <div class="cat-main">
            <i class="cat-dot" :style="{ background: c.color || '#6b7280' }" />
            <div>
              <strong>{{ c.name }}</strong>
              <span class="mono">{{ c.code }} · 排序 #{{ c.sort }}</span>
            </div>
          </div>
          <div class="cat-ops">
            <button type="button" class="text-button" @click="openEdit(c)">编辑</button>
            <button type="button" class="text-button danger" :disabled="c.code === 'other'" @click="remove(c)">删除</button>
          </div>
        </div>
      </div>
    </section>

    <el-dialog v-model="dialogOpen" :title="editing ? '编辑会员分类' : '新增会员分类'" width="440px" class="dl-dialog">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="编码（小写字母/数字/_/-）*">
          <el-input v-model.trim="form.code" :disabled="editing?.code === 'other'" maxlength="64" placeholder="如 game" />
        </el-form-item>
        <el-form-item label="名称 *">
          <el-input v-model.trim="form.name" maxlength="100" placeholder="如 游戏订阅" />
        </el-form-item>
        <el-form-item label="分类颜色">
          <div class="color-picker-row">
            <el-color-picker v-model="form.color" />
            <el-input v-model.trim="form.color" placeholder="#B7FF3C" style="width: 120px" />
            <div class="color-presets">
              <button
                v-for="hex in colorPresets"
                :key="hex"
                type="button"
                class="preset-dot"
                :style="{ background: hex }"
                :aria-label="`选择颜色 ${hex}`"
                @click="form.color = hex"
              />
            </div>
          </div>
        </el-form-item>
        <el-form-item label="排序（数字越小越靠前）">
          <el-input-number v-model="form.sort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="dialogOpen = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="savingCat" @click="saveCat">保存</button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import PrimaryButton from './PrimaryButton.vue'
import plusIcon from '@/assets/icons/plus.svg'
import {
  createMembershipCategory,
  deleteMembershipCategory,
  fetchMembershipCategories,
  fetchMembershipSettings,
  saveMembershipSettings,
  updateMembershipCategory,
} from '@/api/memberships'
import type { MembershipCategory } from '@/types/membership'

withDefaults(defineProps<{
  section?: 'all' | 'categories' | 'remind'
}>(), {
  section: 'all',
})

const emit = defineEmits<{
  'categories-change': [count: number]
  'open-categories': []
}>()

const colorPresets = ['#b7ff3c', '#29c477', '#38bdf8', '#f5a623', '#f472b6', '#8b5cf6', '#ef4444', '#171915']

const defaultRemindDays = ref(30)
const savingSetting = ref(false)
const categories = ref<MembershipCategory[]>([])
const dialogOpen = ref(false)
const editing = ref<MembershipCategory | null>(null)
const savingCat = ref(false)
const form = reactive({ code: '', name: '', color: '#B7FF3C', sort: 100 })

async function load() {
  try {
    const [s, list] = await Promise.all([fetchMembershipSettings(), fetchMembershipCategories()])
    defaultRemindDays.value = s.defaultRemindDays || 30
    categories.value = list
    emit('categories-change', list.length)
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

async function saveSetting() {
  savingSetting.value = true
  try {
    await saveMembershipSettings({ defaultRemindDays: defaultRemindDays.value })
    ElMessage.success('默认提醒天数已保存')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingSetting.value = false
  }
}

function openCreate() {
  editing.value = null
  Object.assign(form, { code: '', name: '', color: '#B7FF3C', sort: (categories.value.length + 1) * 10 })
  dialogOpen.value = true
}

function openEdit(cat: MembershipCategory) {
  editing.value = cat
  Object.assign(form, { code: cat.code, name: cat.name, color: cat.color || '#6B7280', sort: cat.sort })
  dialogOpen.value = true
}

async function saveCat() {
  if (!form.name || (!editing.value && !form.code)) {
    ElMessage.warning('请填写分类编码与名称')
    return
  }
  savingCat.value = true
  try {
    if (editing.value) {
      await updateMembershipCategory(editing.value.id, {
        code: editing.value.code === 'other' ? undefined : form.code,
        name: form.name,
        color: form.color || null,
        sort: form.sort,
      })
    } else {
      await createMembershipCategory({ code: form.code, name: form.name, color: form.color || null, sort: form.sort })
    }
    dialogOpen.value = false
    ElMessage.success('分类已保存')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingCat.value = false
  }
}

async function remove(cat: MembershipCategory) {
  try {
    await ElMessageBox.confirm(`确认删除分类「${cat.name}」？`, '删除确认', { type: 'warning' })
    await deleteMembershipCategory(cat.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

onMounted(load)
</script>

<style scoped>
.panel-card { padding: 22px 24px; }
.panel-head { display: flex; justify-content: space-between; align-items: center; gap: 16px; flex-wrap: wrap; }
.panel-head h2 { margin: 0; font-size: 16px; }
.panel-head p { margin: 4px 0 0; font-size: 12px; color: var(--dl-muted); }
.remind-inline { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.unit { font-size: 13px; color: var(--dl-text-secondary); }
.cat-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 12px; margin-top: 18px; }
.cat-item { display: flex; justify-content: space-between; align-items: center; padding: 12px 16px; border-radius: 14px; background: var(--dl-bg); border: 1px solid #e6e9e1; }
.cat-main { display: flex; align-items: center; gap: 10px; }
.cat-main strong { display: block; font-size: 13.5px; }
.cat-main span { font-size: 11px; color: var(--dl-muted); }
.cat-dot { width: 10px; height: 10px; border-radius: 999px; flex: none; }
.cat-ops { display: flex; gap: 4px; }
.color-picker-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.color-presets { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.preset-dot { width: 20px; height: 20px; border-radius: 999px; border: 1px solid rgba(15, 16, 14, 0.14); cursor: pointer; padding: 0; }
</style>
