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

    <!-- 常用登录信息预设维护（账号 / 邮箱 / 手机，新增会员可直接点选） -->
    <section
      v-if="section === 'all' || section === 'remind'"
      class="card panel-card"
      style="margin-top: 20px"
    >
      <div class="panel-head">
        <div>
          <h2>常用登录信息（{{ loginPresets.length }} 项）</h2>
          <p>提前维护常用账号、邮箱与手机号，新增或编辑数字会员时可直接下拉选中，禁止填写密码。</p>
        </div>
        <PrimaryButton label="新增登录信息" :icon="plusIcon" @click="openPresetCreate" />
      </div>

      <div class="preset-filter-tabs" role="tablist">
        <button
          v-for="tab in presetFilterTabs"
          :key="tab.value"
          type="button"
          :class="{ active: presetFilter === tab.value }"
          @click="presetFilter = tab.value"
        >
          {{ tab.label }}
        </button>
      </div>

      <div v-if="filteredPresets.length" class="cat-grid">
        <div v-for="p in filteredPresets" :key="p.id" class="cat-item">
          <div class="cat-main">
            <span class="preset-type-pill" :class="`tp-${p.presetType.toLowerCase()}`">
              {{ LOGIN_PRESET_TYPE_LABEL[p.presetType] }}
            </span>
            <div class="preset-copy">
              <strong>{{ p.value }}</strong>
              <span class="mono">{{ p.label || '无备注' }} · 排序 #{{ p.sort }}</span>
            </div>
          </div>
          <div class="cat-ops">
            <button type="button" class="text-button" @click="openPresetEdit(p)">编辑</button>
            <button type="button" class="text-button danger" @click="removePreset(p)">删除</button>
          </div>
        </div>
      </div>
      <div v-else class="empty-presets">暂无常用登录信息，点击右上角添加。</div>
    </section>

    <!-- 快捷登录渠道字典维护（微信 / 支付宝 / Google / GitHub / Telegram / 其他） -->
    <section
      v-if="section === 'all' || section === 'remind'"
      class="card panel-card"
      style="margin-top: 20px"
    >
      <div class="panel-head">
        <div>
          <h2>快捷登录渠道（{{ quickLogins.length }} 项）</h2>
          <p>维护会员可选的快捷登录方式与图标，新增或编辑数字会员时直接勾选（系统保留项「其他」不可删除）。</p>
        </div>
        <PrimaryButton label="新增快捷登录" :icon="plusIcon" @click="openQuickLoginCreate" />
      </div>

      <div class="cat-grid">
        <div v-for="ql in quickLogins" :key="ql.id" class="cat-item">
          <div class="cat-main">
            <DictIconBadge :icon="ql.icon" :name="ql.name" kind="quick-login" size="md" />
            <div class="preset-copy">
              <strong>{{ ql.name }}</strong>
              <span class="mono">{{ ql.code }} · 排序 #{{ ql.sort }}</span>
            </div>
          </div>
          <div class="cat-ops">
            <button type="button" class="text-button" @click="openQuickLoginEdit(ql)">编辑</button>
            <button type="button" class="text-button danger" :disabled="ql.code === 'OTHER'" @click="removeQuickLogin(ql)">删除</button>
          </div>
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

    <section
      v-if="section === 'all' || section === 'usePlatforms'"
      class="card panel-card"
      :style="section === 'all' ? 'margin-top: 20px' : ''"
    >
      <div class="panel-head">
        <div>
          <h2>使用平台字典（{{ usePlatforms.length }} 项）</h2>
          <p>维护会员软件的运行平台与图标（如 全平台 / Windows / macOS / Linux / Android / iOS），编辑会员时支持多选。</p>
        </div>
        <PrimaryButton label="新增使用平台" :icon="plusIcon" @click="openUsePlatformCreate" />
      </div>

      <div class="cat-grid">
        <div v-for="up in usePlatforms" :key="up.id" class="cat-item">
          <div class="cat-main">
            <DictIconBadge :icon="up.icon" :name="up.name" kind="use-platform" size="md" />
            <div class="preset-copy">
              <strong>{{ up.name }}</strong>
              <span class="mono">{{ up.code }} · 排序 #{{ up.sort }}</span>
            </div>
          </div>
          <div class="cat-ops">
            <button type="button" class="text-button" @click="openUsePlatformEdit(up)">编辑</button>
            <button type="button" class="text-button danger" @click="removeUsePlatform(up)">删除</button>
          </div>
        </div>
      </div>
    </section>

    <!-- 会员分类编辑弹窗 -->
    <el-dialog v-model="dialogOpen" :title="editing ? '编辑会员分类' : '新增会员分类'" width="440px" class="dl-dialog">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="编码" required>
          <el-input v-model.trim="form.code" :disabled="editing?.code === 'other'" maxlength="64" placeholder="如 game" />
        </el-form-item>
        <el-form-item label="名称" required>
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
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="dialogOpen = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="savingCat" @click="saveCat">保存</button>
      </template>
    </el-dialog>

    <!-- 常用登录信息编辑弹窗 -->
    <el-dialog v-model="presetDialogOpen" :title="editingPreset ? '编辑常用登录信息' : '新增常用登录信息'" width="440px" class="dl-dialog">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="类型" required>
          <el-select v-model="presetForm.presetType" style="width: 100%">
            <el-option label="账号" value="ACCOUNT" />
            <el-option label="邮箱" value="EMAIL" />
            <el-option label="手机" value="PHONE" />
          </el-select>
        </el-form-item>
        <el-form-item :label="presetValueLabel" required>
          <el-input v-model.trim="presetForm.value" maxlength="200" :placeholder="presetValuePlaceholder" />
        </el-form-item>
        <el-form-item label="备注标签">
          <el-input v-model.trim="presetForm.label" maxlength="100" placeholder="如 主邮箱 / 工作手机" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="presetForm.sort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="presetDialogOpen = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="savingPreset" @click="savePreset">保存</button>
      </template>
    </el-dialog>

    <!-- 使用平台编辑弹窗 -->
    <el-dialog v-model="upDialogOpen" :title="editingUp ? '编辑使用平台' : '新增使用平台'" width="520px" class="dl-dialog">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="编码" required>
          <el-input v-model.trim="upForm.code" maxlength="64" placeholder="如 windows / macos / linux" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model.trim="upForm.name" maxlength="100" placeholder="如 Windows / macOS / Linux" />
        </el-form-item>
        <el-form-item label="平台图标">
          <DictIconPicker
            v-model="upForm.icon"
            kind="use-platform"
            :name="upForm.name"
            :session-key="`use-platform-${editingUp?.id || 'new'}-${upDialogOpen}`"
            compact
          />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="upForm.sort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="upDialogOpen = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="savingUp" @click="saveUsePlatform">保存</button>
      </template>
    </el-dialog>

    <!-- 快捷登录渠道编辑弹窗 -->
    <el-dialog v-model="qlDialogOpen" :title="editingQl ? '编辑快捷登录渠道' : '新增快捷登录渠道'" width="520px" class="dl-dialog">
      <el-form label-position="top" class="dialog-form">
        <el-form-item label="编码" required>
          <el-input v-model.trim="qlForm.code" :disabled="editingQl?.code === 'OTHER'" maxlength="64" placeholder="如 TELEGRAM / APPLE" />
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model.trim="qlForm.name" maxlength="100" placeholder="如 Telegram / Apple ID" />
        </el-form-item>
        <el-form-item label="渠道图标">
          <DictIconPicker
            v-model="qlForm.icon"
            kind="quick-login"
            :name="qlForm.name"
            :session-key="`quick-login-${editingQl?.id || 'new'}-${qlDialogOpen}`"
            compact
          />
        </el-form-item>
        <el-form-item label="标识色">
          <div class="color-picker-row">
            <el-color-picker v-model="qlForm.color" />
            <el-input v-model.trim="qlForm.color" placeholder="#26A5E4" style="width: 120px" />
          </div>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="qlForm.sort" :min="0" :max="9999" controls-position="right" style="width: 160px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="qlDialogOpen = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="savingQl" @click="saveQuickLogin">保存</button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import PrimaryButton from './PrimaryButton.vue'
import DictIconBadge from './DictIconBadge.vue'
import DictIconPicker from './DictIconPicker.vue'
import plusIcon from '@/assets/icons/plus.svg'
import {
  createMembershipCategory,
  createMembershipLoginPreset,
  createMembershipQuickLogin,
  createMembershipUsePlatform,
  deleteMembershipCategory,
  deleteMembershipLoginPreset,
  deleteMembershipQuickLogin,
  deleteMembershipUsePlatform,
  fetchMembershipCategories,
  fetchMembershipLoginPresets,
  fetchMembershipQuickLogins,
  fetchMembershipSettings,
  fetchMembershipUsePlatforms,
  saveMembershipSettings,
  updateMembershipCategory,
  updateMembershipLoginPreset,
  updateMembershipQuickLogin,
  updateMembershipUsePlatform,
} from '@/api/memberships'
import {
  LOGIN_PRESET_TYPE_LABEL,
  type MembershipCategory,
  type MembershipLoginPreset,
  type MembershipLoginPresetType,
  type MembershipQuickLogin,
  type MembershipUsePlatform,
} from '@/types/membership'

withDefaults(defineProps<{
  section?: 'all' | 'categories' | 'remind' | 'usePlatforms'
}>(), {
  section: 'all',
})

const emit = defineEmits<{
  'categories-change': [count: number]
  'use-platforms-change': [count: number]
  'open-categories': []
}>()

const colorPresets = ['#b7ff3c', '#29c477', '#38bdf8', '#f5a623', '#f472b6', '#8b5cf6', '#ef4444', '#171915']
const presetFilterTabs: ReadonlyArray<{ value: 'ALL' | MembershipLoginPresetType; label: string }> = [
  { value: 'ALL', label: '全部' },
  { value: 'ACCOUNT', label: '账号' },
  { value: 'EMAIL', label: '邮箱' },
  { value: 'PHONE', label: '手机' },
]

const defaultRemindDays = ref(30)
const savingSetting = ref(false)
const categories = ref<MembershipCategory[]>([])
const usePlatforms = ref<MembershipUsePlatform[]>([])
const quickLogins = ref<MembershipQuickLogin[]>([])
const loginPresets = ref<MembershipLoginPreset[]>([])
const presetFilter = ref<'ALL' | MembershipLoginPresetType>('ALL')

const qlDialogOpen = ref(false)
const editingQl = ref<MembershipQuickLogin | null>(null)
const savingQl = ref(false)
const qlForm = reactive<{ code: string; name: string; icon: string | null; color: string; sort: number }>({
  code: '',
  name: '',
  icon: null,
  color: '#26A5E4',
  sort: 100,
})

const upDialogOpen = ref(false)
const editingUp = ref<MembershipUsePlatform | null>(null)
const savingUp = ref(false)
const upForm = reactive<{ code: string; name: string; icon: string | null; sort: number }>({
  code: '',
  name: '',
  icon: null,
  sort: 100,
})

const dialogOpen = ref(false)
const editing = ref<MembershipCategory | null>(null)
const savingCat = ref(false)
const form = reactive({ code: '', name: '', color: '#B7FF3C', sort: 100 })

const presetDialogOpen = ref(false)
const editingPreset = ref<MembershipLoginPreset | null>(null)
const savingPreset = ref(false)
const presetForm = reactive<{ presetType: MembershipLoginPresetType; label: string; value: string; sort: number }>({
  presetType: 'EMAIL',
  label: '',
  value: '',
  sort: 10,
})

const filteredPresets = computed(() =>
  presetFilter.value === 'ALL'
    ? loginPresets.value
    : loginPresets.value.filter(p => p.presetType === presetFilter.value),
)
const presetValueLabel = computed(() =>
  presetForm.presetType === 'EMAIL' ? '邮箱地址' : presetForm.presetType === 'PHONE' ? '手机号码' : '登录账号',
)
const presetValuePlaceholder = computed(() =>
  presetForm.presetType === 'EMAIL' ? '如 name@gmail.com' : presetForm.presetType === 'PHONE' ? '如 13800000000' : '如用户名 / ID',
)

async function load() {
  try {
    const [s, list, presets, platforms, qls] = await Promise.all([
      fetchMembershipSettings(),
      fetchMembershipCategories(),
      fetchMembershipLoginPresets().catch(() => []),
      fetchMembershipUsePlatforms().catch(() => []),
      fetchMembershipQuickLogins().catch(() => []),
    ])
    defaultRemindDays.value = s.defaultRemindDays || 30
    categories.value = list
    loginPresets.value = presets
    usePlatforms.value = platforms
    quickLogins.value = qls
    emit('categories-change', list.length)
    emit('use-platforms-change', platforms.length)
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
    await dlConfirm({
      title: '删除会员分类',
      message: `确认删除分类「${cat.name}」？`,
      detail: '删除后该分类将从分类字典中移除，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    await deleteMembershipCategory(cat.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

function openPresetCreate() {
  editingPreset.value = null
  Object.assign(presetForm, {
    presetType: presetFilter.value === 'ALL' ? 'EMAIL' : presetFilter.value,
    label: '',
    value: '',
    sort: (loginPresets.value.length + 1) * 10,
  })
  presetDialogOpen.value = true
}

function openPresetEdit(p: MembershipLoginPreset) {
  editingPreset.value = p
  Object.assign(presetForm, {
    presetType: p.presetType,
    label: p.label || '',
    value: p.value,
    sort: p.sort,
  })
  presetDialogOpen.value = true
}

async function savePreset() {
  if (!presetForm.value.trim()) {
    ElMessage.warning('请填写登录信息内容')
    return
  }
  savingPreset.value = true
  try {
    const payload = {
      presetType: presetForm.presetType,
      label: presetForm.label || null,
      value: presetForm.value.trim(),
      sort: presetForm.sort,
    }
    if (editingPreset.value) {
      await updateMembershipLoginPreset(editingPreset.value.id, payload)
    } else {
      await createMembershipLoginPreset(payload)
    }
    presetDialogOpen.value = false
    ElMessage.success('常用登录信息已保存')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingPreset.value = false
  }
}

async function removePreset(p: MembershipLoginPreset) {
  try {
    await dlConfirm({
      title: '删除常用登录信息',
      message: `确认删除常用${LOGIN_PRESET_TYPE_LABEL[p.presetType]}「${p.value}」？`,
      detail: '仅从快捷预设列表移除，不影响已保存会员档案中的登录信息。',
      badge: '二次确认',
      confirmText: '确认删除',
    })
    await deleteMembershipLoginPreset(p.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

function openUsePlatformCreate() {
  editingUp.value = null
  Object.assign(upForm, { code: '', name: '', icon: null, sort: (usePlatforms.value.length + 1) * 10 })
  upDialogOpen.value = true
}

function openUsePlatformEdit(up: MembershipUsePlatform) {
  editingUp.value = up
  Object.assign(upForm, { code: up.code, name: up.name, icon: up.icon ?? null, sort: up.sort })
  upDialogOpen.value = true
}

async function saveUsePlatform() {
  if (!upForm.code.trim() || !upForm.name.trim()) {
    ElMessage.warning('请填写平台编码与名称')
    return
  }
  savingUp.value = true
  try {
    const payload = {
      code: upForm.code.trim().toLowerCase(),
      name: upForm.name.trim(),
      icon: upForm.icon || null,
      sort: upForm.sort,
    }
    if (editingUp.value) {
      await updateMembershipUsePlatform(editingUp.value.id, payload)
    } else {
      await createMembershipUsePlatform(payload)
    }
    upDialogOpen.value = false
    ElMessage.success('使用平台已保存')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingUp.value = false
  }
}

async function removeUsePlatform(up: MembershipUsePlatform) {
  try {
    await dlConfirm({
      title: '删除使用平台',
      message: `确认删除使用平台「${up.name}」？`,
      detail: '删除后该选项不再出现在新增/编辑使用平台字典中。',
      badge: '二次确认',
      confirmText: '确认删除',
    })
    await deleteMembershipUsePlatform(up.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

function openQuickLoginCreate() {
  editingQl.value = null
  Object.assign(qlForm, { code: '', name: '', icon: null, color: '#26A5E4', sort: (quickLogins.value.length + 1) * 10 })
  qlDialogOpen.value = true
}

function openQuickLoginEdit(ql: MembershipQuickLogin) {
  editingQl.value = ql
  Object.assign(qlForm, { code: ql.code, name: ql.name, icon: ql.icon ?? null, color: ql.color || '#6B7280', sort: ql.sort })
  qlDialogOpen.value = true
}

async function saveQuickLogin() {
  if (!qlForm.name.trim() || (!editingQl.value && !qlForm.code.trim())) {
    ElMessage.warning('请填写渠道编码与名称')
    return
  }
  savingQl.value = true
  try {
    const payload = {
      code: (editingQl.value?.code === 'OTHER' ? 'OTHER' : qlForm.code.trim().toUpperCase()),
      name: qlForm.name.trim(),
      icon: qlForm.icon || null,
      color: qlForm.color || null,
      sort: qlForm.sort,
    }
    if (editingQl.value) {
      await updateMembershipQuickLogin(editingQl.value.id, payload)
    } else {
      await createMembershipQuickLogin(payload)
    }
    qlDialogOpen.value = false
    ElMessage.success('快捷登录渠道已保存')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingQl.value = false
  }
}

async function removeQuickLogin(ql: MembershipQuickLogin) {
  try {
    await dlConfirm({
      title: '删除快捷登录渠道',
      message: `确认删除快捷登录渠道「${ql.name}」？`,
      detail: '删除后该渠道将不再出现在新增/编辑快捷登录选项中。',
      badge: '二次确认',
      confirmText: '确认删除',
    })
    await deleteMembershipQuickLogin(ql.id)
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
.preset-filter-tabs { display: inline-flex; gap: 6px; padding: 4px; margin-top: 16px; border-radius: 999px; background: var(--dl-bg-alt); }
.preset-filter-tabs button { border: 0; background: transparent; padding: 5px 14px; border-radius: 999px; font-size: 12px; font-weight: 700; color: var(--dl-text-secondary); cursor: pointer; }
.preset-filter-tabs button.active { background: var(--dl-black); color: var(--dl-lime); }
.cat-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(290px, 1fr)); gap: 12px; margin-top: 16px; }
.cat-item { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 12px 16px; border-radius: 14px; background: var(--dl-bg); border: 1px solid #e6e9e1; }
.cat-main { display: flex; align-items: center; gap: 10px; min-width: 0; }
.preset-copy { min-width: 0; }
.cat-main strong { display: block; font-size: 13.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cat-main span { font-size: 11px; color: var(--dl-muted); }
.preset-type-pill { flex: none; padding: 3px 9px; border-radius: 999px; font-size: 11px; font-weight: 700; }
.preset-type-pill.tp-account { background: #eef2ff; color: #3730a3; }
.preset-type-pill.tp-email { background: #ecfdf5; color: #047857; }
.preset-type-pill.tp-phone { background: #fff7ed; color: #c2410c; }
.empty-presets { padding: 28px 0; text-align: center; font-size: 12.5px; color: var(--dl-muted); }
.cat-dot { width: 10px; height: 10px; border-radius: 999px; flex: none; }
.cat-ops { display: flex; gap: 4px; flex: none; }
.color-picker-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.color-presets { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.preset-dot { width: 20px; height: 20px; border-radius: 999px; border: 1px solid rgba(15, 16, 14, 0.14); cursor: pointer; padding: 0; }
</style>
