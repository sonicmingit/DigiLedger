<template>
  <div class="page settings-page">
    <PageHeader title="系统设置" subtitle="统一维护基础字典、外接服务、搜图来源、对象存储与 Agent 开放接入。" />

    <!-- 独立暗黑设置导航条（与升级路线暗黑控制条保持同一视觉体系） -->
    <nav class="settings-dark-nav" role="tablist" aria-label="系统设置模块">
      <div class="nav-cluster">
        <button
          v-for="tab in dictTabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.key"
          :class="{ active: activeTab === tab.key }"
          @click="activeTab = tab.key"
        >
          <span>{{ tab.label }}</span>
          <b class="tab-count mono">{{ tabCount(tab.key) }}</b>
        </button>
      </div>
      <i class="nav-divider" aria-hidden="true" />
      <div class="nav-cluster">
        <button
          v-for="tab in serviceTabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.key"
          :class="{ active: activeTab === tab.key }"
          @click="activeTab = tab.key"
        >
          <span>{{ tab.label }}</span>
        </button>
      </div>
    </nav>

    <!-- 加载 / 错误态 -->
    <div v-if="isDictTab && loading" class="settings-dark-state" aria-live="polite">
      <div class="state-spinner" />
      <span>正在加载字典配置…</span>
    </div>
    <div v-else-if="isDictTab && error" class="settings-dark-state">
      <strong>暂时无法加载设置</strong>
      <p>{{ error }}</p>
      <button type="button" class="dark-ghost-pill" @click="load">重新加载</button>
    </div>

    <!-- 五个功能子页面 -->
    <UploadTester v-else-if="activeTab === 'upload'" />
    <MembershipSettingsPanel v-else-if="activeTab === 'membershipCategories'" section="categories" @categories-change="onMembershipCatsChange" />
    <MembershipSettingsPanel v-else-if="activeTab === 'membershipUsePlatforms'" section="usePlatforms" @use-platforms-change="onMembershipUsePlatformsChange" />
    <MembershipSettingsPanel v-else-if="activeTab === 'membership'" section="remind" @open-categories="activeTab = 'membershipCategories'" />
    <ExternalApiSettings v-else-if="activeTab === 'externalApis'" />
    <ImageSearchSettings v-else-if="activeTab === 'imageSearch'" />
    <OpenApiSkillSettings v-else-if="activeTab === 'openApi'" />

    <!-- 四个字典管理页面（左列表 + 右常驻暗核标题编辑器） -->
    <section v-else class="settings-dict-layout">
      <!-- 左：字典列表卡片 -->
      <div class="card dict-list-card">
        <div class="dict-list-head">
          <div class="dict-title-row">
            <h2>{{ activeLabel }}</h2>
            <span class="dict-badge mono">{{ tabCount(activeTab) }} 项</span>
          </div>
          <div class="dict-head-tools">
            <label class="dict-search">
              <img :src="searchIcon" alt="" />
              <input v-model.trim="dictKeyword" :placeholder="`搜索${activeShortLabel}…`" />
            </label>
            <PrimaryButton :label="`新建${activeShortLabel}`" :icon="plusIcon" @click="createNew" />
          </div>
        </div>

        <!-- 分类树 / 标签树（扁平化后按深度缩进渲染，支持任意层级） -->
        <template v-if="activeTab === 'categories'">
          <div v-if="flatCategories.length" class="tree-list">
            <button
              v-for="row in flatCategories"
              :key="row.node.id"
              type="button"
              class="dict-row"
              :class="{ selected: selectedId === row.node.id, 'tree-child': row.depth > 0 }"
              :style="row.depth ? { marginLeft: `${row.depth * 28}px`, width: `calc(100% - ${row.depth * 28}px)` } : undefined"
              @click="selectCategory(row.node)"
            >
              <span v-if="row.depth === 0" class="root-chip mono">L1</span>
              <span v-else class="tree-elbow" aria-hidden="true" />
              <strong class="row-name">{{ row.node.name }}</strong>
              <span class="row-meta">{{ nodeMeta(row.node, row.depth, '分类', '子分类') }}</span>
              <span class="row-sort mono">#{{ row.node.sort ?? 0 }}</span>
            </button>
          </div>
          <div v-else class="dict-empty-dark">
            <strong>{{ dictKeyword ? '没有匹配的分类' : '暂无分类数据' }}</strong>
            <p>{{ dictKeyword ? '试试其他关键词。' : '点击右上角“新建分类”创建第一项。' }}</p>
          </div>
        </template>

        <template v-else-if="activeTab === 'tags'">
          <div v-if="flatTags.length" class="tree-list">
            <button
              v-for="row in flatTags"
              :key="row.node.id"
              type="button"
              class="dict-row"
              :class="{ selected: selectedId === row.node.id, 'tree-child': row.depth > 0 }"
              :style="row.depth ? { marginLeft: `${row.depth * 28}px`, width: `calc(100% - ${row.depth * 28}px)` } : undefined"
              @click="selectSimple(row.node)"
            >
              <span v-if="row.depth === 0" class="root-chip mono">L1</span>
              <span v-else class="tree-elbow" aria-hidden="true" />
              <span class="tag-swatch" :style="{ background: row.node.color || '#b7ff3c' }" />
              <strong class="row-name">{{ row.node.name }}</strong>
              <span class="row-meta">{{ nodeMeta(row.node, row.depth, '标签', '子标签') }}</span>
              <span class="row-sort mono">#{{ row.node.sort ?? 0 }}</span>
            </button>
          </div>
          <div v-else class="dict-empty-dark">
            <strong>{{ dictKeyword ? '没有匹配的标签' : '暂无标签数据' }}</strong>
            <p>{{ dictKeyword ? '试试其他关键词。' : '点击右上角“新建标签”创建第一项。' }}</p>
          </div>
        </template>

        <!-- 品牌 / 平台列表 -->
        <template v-else>
          <div v-if="filteredSimpleItems.length" class="simple-grid">
            <button
              v-for="item in filteredSimpleItems"
              :key="item.id"
              type="button"
              class="dict-row"
              :class="{ selected: selectedId === item.id }"
              @click="selectSimple(item)"
            >
              <DictIconBadge
                :icon="(item as BrandItem | PlatformItem).icon"
                :name="item.name"
                :initial="activeTab === 'brands' ? (item as BrandItem).initial : undefined"
                :kind="activeTab === 'brands' ? 'brand' : 'platform'"
                size="md"
              />
              <div class="row-copy">
                <strong class="row-name">{{ item.name }}</strong>
                <small>{{ itemCaption(item) }}</small>
              </div>
              <span class="row-sort mono">#{{ item.sort ?? 0 }}</span>
            </button>
          </div>
          <div v-else class="dict-empty-dark">
            <strong>{{ dictKeyword ? `没有匹配的${activeShortLabel}` : `暂无${activeShortLabel}数据` }}</strong>
            <p>{{ dictKeyword ? '试试其他关键词。' : `点击右上角“新建${activeShortLabel}”创建第一项。` }}</p>
          </div>
        </template>
      </div>

      <!-- 右：常驻曜石黑顶栏详情编辑器 -->
      <aside class="editor-shell">
        <div class="editor-dark-head">
          <div>
            <h3>{{ selectedId ? `编辑${activeShortLabel}` : `新建${activeShortLabel}` }}</h3>
            <p>{{ editorSubtitle }}</p>
          </div>
          <span class="editor-mode-pill mono" :class="{ edit: Boolean(selectedId) }">
            {{ selectedId ? 'EDIT' : 'NEW' }}
          </span>
        </div>

        <div class="editor-body">
          <button
            v-if="selectedId && (activeTab === 'categories' || activeTab === 'tags')"
            type="button"
            class="editor-child-add"
            @click="createChild"
          >
            ＋ 在此节点下新增子{{ activeShortLabel }}
          </button>

          <el-form label-position="top" class="dl-form" @submit.prevent>
            <el-form-item label="名称" required>
              <el-input v-model="itemForm.name" :placeholder="`输入${activeShortLabel}名称`" />
            </el-form-item>

            <el-form-item v-if="activeTab === 'categories' || activeTab === 'tags'" label="上级节点">
              <el-tree-select
                v-model="itemForm.parentId"
                :data="parentOptions"
                check-strictly
                clearable
                :props="{ label: 'name', value: 'id', children: 'children' }"
                placeholder="无（作为根节点）"
              />
              <p v-if="selectedId && itemForm.parentId == null" class="parent-root-hint">
                保存后该{{ activeShortLabel }}将移到根层级。
              </p>
            </el-form-item>

            <div v-if="activeTab === 'brands'" class="editor-two-col">
              <el-form-item label="别名">
                <el-input v-model="itemForm.alias" placeholder="如：索尼 / Apple" />
              </el-form-item>
              <el-form-item label="首字母">
                <el-input v-model="itemForm.initial" maxlength="4" placeholder="如：S" />
              </el-form-item>
            </div>

            <el-form-item v-if="activeTab === 'tags'" label="标签颜色">
              <div class="color-picker-row">
                <el-color-picker v-model="itemForm.color" />
                <span class="color-hex mono">{{ itemForm.color || '#b7ff3c' }}</span>
                <div class="color-presets">
                  <button
                    v-for="hex in tagColorPresets"
                    :key="hex"
                    type="button"
                    class="preset-dot"
                    :style="{ background: hex }"
                    :aria-label="`选择颜色 ${hex}`"
                    @click="itemForm.color = hex"
                  />
                </div>
              </div>
            </el-form-item>

            <el-form-item v-if="activeTab === 'platforms'" label="平台链接">
              <el-input v-model="itemForm.link" placeholder="https://..." />
            </el-form-item>

            <el-form-item v-if="activeTab === 'brands' || activeTab === 'platforms'" label="图标">
              <DictIconPicker
                v-model="itemForm.icon"
                :kind="activeTab === 'brands' ? 'brand' : 'platform'"
                :name="itemForm.name"
                :extra-text="activeTab === 'brands' ? itemForm.alias : itemForm.link"
                :initial="itemForm.initial"
                :session-key="`${activeTab}:${selectedId ?? 'new'}`"
                @uploading-change="uploadingIcon = $event"
              />
            </el-form-item>

            <el-form-item label="排序权重（数字越小越靠前）">
              <el-input-number v-model="itemForm.sort" :min="0" placeholder="留空则追加到末尾" />
              <p v-if="!selectedId && (activeTab === 'categories' || activeTab === 'tags')" class="parent-root-hint">
                留空则自动排到同级末尾；填 0 会排到同级最前。
              </p>
            </el-form-item>
          </el-form>

          <div class="editor-footer">
            <button
              type="button"
              class="dict-delete-btn"
              :disabled="!selectedId || uploadingIcon"
              @click="deleteConfirmOpen = true"
            >
              删除
            </button>
            <div class="editor-footer-right">
              <button v-if="selectedId" type="button" class="dl-btn-cancel" @click="createNew">取消编辑</button>
              <PrimaryButton :label="`保存${activeShortLabel}`" :loading="savingItem" :disabled="uploadingIcon" @click="saveItem" />
            </div>
          </div>
        </div>
      </aside>
    </section>

    <!-- 统一曜石黑顶栏删除确认弹窗 -->
    <el-dialog
      v-model="deleteConfirmOpen"
      :show-close="false"
      width="min(440px, calc(100vw - 24px))"
      class="settings-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="settings-dialog-head">
          <h3>删除{{ activeShortLabel }}</h3>
          <div class="settings-dialog-right">
            <span class="danger-badge">二次确认</span>
            <button type="button" class="dark-close-circle" aria-label="关闭" @click="deleteConfirmOpen = false">×</button>
          </div>
        </div>
      </template>
      <div class="delete-confirm-card">
        <strong>确认删除「{{ itemForm.name || '当前选中项' }}」？</strong>
        <p>删除后可能影响关联该字典项的历史记录展示，此操作不可撤销。</p>
      </div>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="deleteConfirmOpen = false">取消</button>
        <button type="button" class="dl-btn-danger" :disabled="deletingItem" @click="confirmRemoveItem">
          {{ deletingItem ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchMembershipCategories, fetchMembershipUsePlatforms } from '@/api/memberships'
import {
  createBrand,
  createCategory,
  createPlatform,
  createTag,
  deleteBrand,
  deleteCategory,
  deletePlatform,
  deleteTag,
  fetchBrands,
  fetchCategories,
  fetchPlatforms,
  fetchTags,
  updateBrand,
  updateCategory,
  updatePlatform,
  updateTag
} from '@/api/settings'
import type { BrandItem, CategoryNode, PlatformItem, TagNode } from '@/types'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import UploadTester from '@/components/UploadTester.vue'
import MembershipSettingsPanel from '@/components/MembershipSettingsPanel.vue'
import ExternalApiSettings from '@/components/ExternalApiSettings.vue'
import ImageSearchSettings from '@/components/ImageSearchSettings.vue'
import OpenApiSkillSettings from '@/components/OpenApiSkillSettings.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import DictIconPicker from '@/components/DictIconPicker.vue'
import plusIcon from '@/assets/icons/plus.svg'
import searchIcon from '@/assets/icons/search.svg'

type DictTabKey = 'categories' | 'brands' | 'tags' | 'platforms' | 'membershipCategories' | 'membershipUsePlatforms'
type ServiceTabKey = 'membership' | 'externalApis' | 'imageSearch' | 'upload' | 'openApi'
type TabKey = DictTabKey | ServiceTabKey
type SimpleItem = BrandItem | TagNode | PlatformItem

const dictTabs: ReadonlyArray<{ key: DictTabKey; label: string }> = [
  { key: 'categories', label: '分类管理' },
  { key: 'brands', label: '品牌管理' },
  { key: 'tags', label: '标签管理' },
  { key: 'platforms', label: '平台管理' },
  { key: 'membershipCategories', label: '会员分类' },
  { key: 'membershipUsePlatforms', label: '使用平台' }
]
const serviceTabs: ReadonlyArray<{ key: ServiceTabKey; label: string }> = [
  { key: 'membership', label: '数字会员' },
  { key: 'externalApis', label: '外接 API' },
  { key: 'imageSearch', label: '搜图配置' },
  { key: 'upload', label: '上传测试' },
  { key: 'openApi', label: '开放 API / Skill / MCP' }
]
const tagColorPresets = ['#b7ff3c', '#29c477', '#38bdf8', '#f5a623', '#f472b6', '#a78bfa', '#171915']

const route = useRoute()
const allTabKeys = new Set<string>([...dictTabs, ...serviceTabs].map(t => t.key))
const initialTab = typeof route.query.tab === 'string' && allTabKeys.has(route.query.tab)
  ? (route.query.tab as TabKey)
  : 'categories'

const activeTab = ref<TabKey>(initialTab)
const dictKeyword = ref('')
const categories = ref<CategoryNode[]>([])
const brands = ref<BrandItem[]>([])
const tags = ref<TagNode[]>([])
const platforms = ref<PlatformItem[]>([])
const membershipCategoryCount = ref(0)
const membershipUsePlatformCount = ref(0)
const selectedId = ref<number>()
const loading = ref(true)
const error = ref('')
const savingItem = ref(false)
const uploadingIcon = ref(false)
const deletingItem = ref(false)
const deleteConfirmOpen = ref(false)

const itemForm = reactive<{
  name: string
  parentId?: number | null
  alias?: string
  initial?: string
  color?: string
  link?: string
  icon?: string | null
  /** 分类/标签新建时留空，交由服务端追加到同级末尾；品牌/平台沿用 0。 */
  sort?: number
}>({ name: '', color: '#b7ff3c', icon: null, sort: 0 })

const isDictTab = computed(() => ['categories', 'brands', 'tags', 'platforms'].includes(activeTab.value))
const activeLabel = computed(() => [...dictTabs, ...serviceTabs].find(v => v.key === activeTab.value)?.label || '字典管理')
const activeShortLabel = computed(() => activeLabel.value.replace('管理', ''))

function countTree(nodes: Array<{ children?: unknown[] }>): number {
  return nodes.reduce((sum, n) => sum + 1 + (Array.isArray(n.children) ? countTree(n.children as Array<{ children?: unknown[] }>) : 0), 0)
}

function tabCount(key: TabKey): number {
  if (key === 'categories') return countTree(categories.value)
  if (key === 'brands') return brands.value.length
  if (key === 'tags') return countTree(tags.value)
  if (key === 'platforms') return platforms.value.length
  if (key === 'membershipCategories') return membershipCategoryCount.value
  if (key === 'membershipUsePlatforms') return membershipUsePlatformCount.value
  return 0
}

function onMembershipCatsChange(count: number) {
  membershipCategoryCount.value = count
}

function onMembershipUsePlatformsChange(count: number) {
  membershipUsePlatformCount.value = count
}

/** 搜索时保留命中节点及其祖先链；命中节点保留完整子树，便于查看其层级结构。 */
function filterTree<T extends { id: number; name: string; children?: T[] }>(nodes: T[], q: string): T[] {
  if (!q) return nodes
  return nodes.reduce<T[]>((acc, node) => {
    if (node.name.toLowerCase().includes(q)) {
      acc.push(node)
      return acc
    }
    const children = filterTree(node.children || [], q)
    if (children.length) {
      acc.push({ ...node, children } as T)
    }
    return acc
  }, [])
}

/** 把树按先序拍平成带缩进深度的行，供列表渲染任意层级。 */
function flattenTree<T extends { id: number; children?: T[] }>(nodes: T[], depth = 0): Array<{ node: T; depth: number }> {
  return nodes.flatMap(node => [{ node, depth }, ...flattenTree(node.children || [], depth + 1)])
}

const filteredCategories = computed(() => filterTree(categories.value, dictKeyword.value.toLowerCase()))
const filteredTags = computed(() => filterTree(tags.value, dictKeyword.value.toLowerCase()))
const flatCategories = computed(() => flattenTree(filteredCategories.value))
const flatTags = computed(() => flattenTree(filteredTags.value))

function nodeMeta(
  node: { children?: unknown[] },
  depth: number,
  rootLabel: string,
  childLabel: string
): string {
  const count = Array.isArray(node.children) ? node.children.length : 0
  if (count) return `${count} 个子${rootLabel}`
  return depth === 0 ? rootLabel : childLabel
}

/** 编辑时上级节点不得选自身及自己的子孙，避免形成环路。 */
function excludeSelfAndDescendants<T extends { id: number; children?: T[] }>(nodes: T[], excludeId?: number): T[] {
  if (excludeId == null) return nodes
  return nodes.reduce<T[]>((acc, node) => {
    if (node.id === excludeId) return acc
    acc.push({ ...node, children: excludeSelfAndDescendants(node.children || [], excludeId) } as T)
    return acc
  }, [])
}

const parentOptions = computed(() => {
  if (activeTab.value === 'categories') return excludeSelfAndDescendants(categories.value, selectedId.value)
  if (activeTab.value === 'tags') return excludeSelfAndDescendants(tags.value, selectedId.value)
  return []
})

const filteredSimpleItems = computed<SimpleItem[]>(() => {
  const list: SimpleItem[] = activeTab.value === 'brands' ? brands.value : platforms.value
  const q = dictKeyword.value.toLowerCase()
  if (!q) return list
  return list.filter(item => {
    const extra = activeTab.value === 'brands'
      ? `${(item as BrandItem).alias || ''} ${(item as BrandItem).initial || ''}`
      : (item as PlatformItem).link || ''
    return `${item.name} ${extra}`.toLowerCase().includes(q)
  })
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [c, b, t, p, mc, mup] = await Promise.all([
      fetchCategories(),
      fetchBrands(),
      fetchTags(),
      fetchPlatforms(),
      fetchMembershipCategories().catch(() => []),
      fetchMembershipUsePlatforms().catch(() => [])
    ])
    categories.value = Array.isArray(c) ? c : []
    brands.value = Array.isArray(b) ? b : []
    tags.value = Array.isArray(t) ? t : []
    platforms.value = Array.isArray(p) ? p : []
    membershipCategoryCount.value = Array.isArray(mc) ? mc.length : 0
    membershipUsePlatformCount.value = Array.isArray(mup) ? mup.length : 0
    if (!selectedId.value && activeTab.value === 'categories' && categories.value[0]) {
      selectCategory(categories.value[0])
    }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function resetForm() {
  selectedId.value = undefined
  uploadingIcon.value = false
  const isTree = activeTab.value === 'categories' || activeTab.value === 'tags'
  // 分类/标签新建时排序留空，由服务端追加到同级末尾，避免默认 0 插到最前面。
  Object.assign(itemForm, { name: '', parentId: undefined, alias: '', initial: '', color: '#b7ff3c', link: '', icon: null, sort: isTree ? undefined : 0 })
}

function selectCategory(item: CategoryNode) {
  selectedId.value = item.id
  Object.assign(itemForm, { name: item.name, parentId: item.parentId, sort: item.sort || 0, alias: '', initial: '', link: '', icon: null })
}

function selectSimple(item: SimpleItem) {
  selectedId.value = item.id
  Object.assign(itemForm, {
    name: item.name,
    parentId: 'parentId' in item ? item.parentId : undefined,
    alias: 'alias' in item ? item.alias : '',
    initial: 'initial' in item ? item.initial : '',
    color: 'color' in item ? item.color || '#b7ff3c' : '#b7ff3c',
    link: 'link' in item ? item.link : '',
    icon: 'icon' in item ? (item.icon ?? null) : null,
    sort: item.sort || 0
  })
}

function createNew() {
  resetForm()
}

// 在当前选中节点下新增子分类 / 子标签：保留该节点为上级，切换到新建模式。
function createChild() {
  if (activeTab.value !== 'categories' && activeTab.value !== 'tags') return
  const parentId = selectedId.value
  if (parentId == null) return
  resetForm()
  itemForm.parentId = parentId
}

interface NamedTreeNode { id: number; name: string; children?: NamedTreeNode[] }

function findTreeName(nodes: NamedTreeNode[], id: number): string | undefined {
  for (const node of nodes) {
    if (node.id === id) return node.name
    if (node.children) {
      const found = findTreeName(node.children, id)
      if (found) return found
    }
  }
  return undefined
}

const childParentName = computed(() => {
  if (selectedId.value != null || itemForm.parentId == null) return ''
  if (activeTab.value === 'categories') return findTreeName(categories.value, itemForm.parentId) || ''
  if (activeTab.value === 'tags') return findTreeName(tags.value, itemForm.parentId) || ''
  return ''
})

const editorSubtitle = computed(() => {
  if (selectedId.value) return `当前选中 ID #${selectedId.value}`
  if (childParentName.value) return `将在「${childParentName.value}」下新增子${activeShortLabel.value}`
  return `填写下方信息并保存为新的${activeShortLabel.value}`
})

function itemCaption(item: SimpleItem): string {
  if (activeTab.value === 'brands') return (item as BrandItem).alias || '未设置别名'
  return (item as PlatformItem).link || '未设置平台链接'
}

async function saveItem() {
  if (uploadingIcon.value) {
    ElMessage.warning('图标上传中，请稍候保存')
    return
  }
  if (!itemForm.name.trim()) {
    ElMessage.warning('请输入名称')
    return
  }
  savingItem.value = true
  try {
    if (activeTab.value === 'categories') {
      const p = { name: itemForm.name.trim(), parentId: itemForm.parentId, sort: itemForm.sort }
      selectedId.value ? await updateCategory(selectedId.value, p) : await createCategory(p)
    } else if (activeTab.value === 'brands') {
      const p = { name: itemForm.name.trim(), alias: itemForm.alias, initial: itemForm.initial, icon: itemForm.icon ?? '', sort: itemForm.sort ?? 0 }
      selectedId.value ? await updateBrand(selectedId.value, p) : await createBrand(p)
    } else if (activeTab.value === 'tags') {
      const p = { name: itemForm.name.trim(), parentId: itemForm.parentId, color: itemForm.color, sort: itemForm.sort }
      selectedId.value ? await updateTag(selectedId.value, p) : await createTag(p)
    } else {
      const p = { name: itemForm.name.trim(), link: itemForm.link, icon: itemForm.icon ?? '', sort: itemForm.sort ?? 0 }
      selectedId.value ? await updatePlatform(selectedId.value, p) : await createPlatform(p)
    }
    ElMessage.success('字典项已保存')
    resetForm()
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingItem.value = false
  }
}

async function confirmRemoveItem() {
  if (!selectedId.value || !isDictTab.value) return
  deletingItem.value = true
  try {
    const actions = { categories: deleteCategory, brands: deleteBrand, tags: deleteTag, platforms: deletePlatform }
    await actions[activeTab.value as 'categories' | 'brands' | 'tags' | 'platforms'](selectedId.value)
    deleteConfirmOpen.value = false
    ElMessage.success('已删除')
    resetForm()
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    deletingItem.value = false
  }
}

watch(
  () => route.query.tab,
  (tab) => {
    if (typeof tab === 'string' && allTabKeys.has(tab)) {
      activeTab.value = tab as TabKey
    }
  }
)

watch(activeTab, () => {
  dictKeyword.value = ''
  resetForm()
})

onMounted(load)
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.page.settings-page { max-width: min(1760px, 100%); }
.settings-page :deep(.page-header) {
  height: auto;
  min-height: 68px;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

/* 独立暗黑设置导航栏 */
.settings-dark-nav {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  margin-bottom: 18px;
  border-radius: 20px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  box-shadow: 0 10px 26px rgba(15, 16, 14, .08);
}
.nav-cluster {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}
.nav-divider {
  width: 1px;
  height: 22px;
  margin: 0 4px;
  background: #2b3126;
}
.settings-dark-nav button {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 36px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: transparent;
  color: #b4bbb0;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s, border-color .15s;
}
.settings-dark-nav button:hover {
  background: #1a1e17;
  border-color: #2e3429;
  color: #fff;
}
.settings-dark-nav button.active {
  background: var(--dl-lime);
  border-color: var(--dl-lime);
  color: var(--dl-black);
}
.tab-count {
  padding: 1px 7px;
  border-radius: 999px;
  background: #1f241b;
  color: #9ea598;
  font-size: 10.5px;
}
.settings-dark-nav button.active .tab-count {
  background: rgba(15, 16, 14, .14);
  color: var(--dl-black);
}

/* 加载 / 错误暗核状态 */
.settings-dark-state {
  min-height: 340px;
  padding: 40px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  text-align: center;
}
.settings-dark-state p,
.settings-dark-state span { margin: 0; font-size: 12.5px; color: #9ea598; }
.dark-ghost-pill {
  height: 36px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1c2019;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.dark-ghost-pill:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 字典管理左右独立布局 */
.settings-dict-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(340px, 420px);
  gap: 18px;
  align-items: start;
}

.dict-list-card {
  padding: 20px 22px 22px;
  border: 1px solid #e3e6de;
  min-height: 600px;
}
.dict-list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 16px;
  border-bottom: 1px solid #eef0eb;
}
.dict-title-row { display: flex; align-items: center; gap: 10px; }
.dict-title-row h2 { margin: 0; font-size: 18px; font-weight: 800; }
.dict-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}
.dict-head-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.dict-search {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 40px;
  width: 220px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--dl-bg);
  border: 1px solid #dfe3da;
}
.dict-search img { width: 15px; height: 15px; opacity: .7; flex: none; }
.dict-search input { width: 100%; border: 0; outline: 0; background: transparent; font-size: 12.5px; color: var(--dl-text); }

.tree-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 16px;
}
.simple-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 16px;
}
.dict-row {
  width: 100%;
  min-height: 48px;
  padding: 8px 14px;
  border-radius: 14px;
  border: 1.5px solid #ebeee7;
  background: #fafbf8;
  color: var(--dl-text);
  display: flex;
  align-items: center;
  gap: 10px;
  text-align: left;
  cursor: pointer;
  transition: border-color .14s, background .14s, box-shadow .14s;
}
.dict-row:hover { border-color: #b7beb0; background: #fff; }
.dict-row.selected {
  border-color: var(--dl-black);
  background: #f6ffdf;
  box-shadow: 0 0 0 2px var(--dl-lime);
}
/* 缩进由行内 style 按深度计算，此处只区分背景。 */
.dict-row.tree-child { background: #fff; }
.dict-row.tree-child.selected { background: #f6ffdf; }

.root-chip {
  padding: 2px 7px;
  border-radius: 6px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10px;
  font-weight: 800;
  flex: none;
}
.tree-elbow {
  width: 12px;
  height: 10px;
  border-left: 2px solid #9ea598;
  border-bottom: 2px solid #9ea598;
  border-radius: 0 0 0 4px;
  flex: none;
  margin-top: -4px;
}
.tag-swatch {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 1px solid rgba(15, 16, 14, .18);
  flex: none;
}
.mono-avatar {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 11px;
  font-weight: 800;
  display: grid;
  place-items: center;
  flex: none;
}
.row-copy { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.row-name {
  font-size: 13px;
  font-weight: 700;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.row-copy small {
  font-size: 11px;
  color: var(--dl-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.row-meta { margin-left: auto; font-size: 11px; color: var(--dl-muted); white-space: nowrap; }
.row-sort {
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 10.5px;
  font-weight: 700;
  flex: none;
}
.dict-row.selected .row-sort { background: var(--dl-black); color: var(--dl-lime); }

.dict-empty-dark {
  margin-top: 24px;
  padding: 56px 24px;
  border-radius: 18px;
  background: var(--dl-black);
  color: #fff;
  text-align: center;
}
.dict-empty-dark strong { display: block; font-size: 15px; }
.dict-empty-dark p { margin: 6px 0 0; font-size: 12px; color: #9ea598; }

/* 右侧常驻曜石黑顶栏编辑卡 */
.editor-shell {
  position: sticky;
  top: 20px;
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #dfe3da;
  box-shadow: 0 10px 28px rgba(15, 16, 14, .06);
}
.editor-dark-head {
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.editor-dark-head h3 { margin: 0; font-size: 17px; font-weight: 800; }
.editor-dark-head p { margin: 3px 0 0; font-size: 11.5px; color: #9ea598; }
.editor-mode-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 10.5px;
  font-weight: 800;
}
.editor-mode-pill.edit {
  background: rgba(183, 255, 60, .16);
  color: var(--dl-lime);
  border: 1px solid rgba(183, 255, 60, .4);
}
.editor-body { padding: 20px 22px 22px; }
.editor-child-add {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 38px;
  margin-bottom: 16px;
  border-radius: 12px;
  border: 1.5px dashed #c9d2bc;
  background: #f6ffdf;
  color: #365200;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .14s, border-color .14s, color .14s;
}
.editor-child-add:hover { background: #ecffc9; border-color: var(--dl-black); color: #171915; }
.parent-root-hint {
  margin: 6px 0 0;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--dl-muted);
}
.editor-two-col { display: grid; grid-template-columns: 1fr 110px; gap: 12px; }
.color-picker-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.color-hex { font-size: 12px; font-weight: 700; color: var(--dl-text-secondary); }
.color-presets { display: flex; align-items: center; gap: 6px; margin-left: auto; }
.preset-dot {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border: 1.5px solid rgba(15, 16, 14, .2);
  cursor: pointer;
}
.preset-dot:hover { transform: scale(1.12); }

.editor-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #eef0eb;
}
.editor-footer-right { display: flex; align-items: center; gap: 8px; }
.dict-delete-btn {
  height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #f5c9c9;
  background: #fdecec;
  color: var(--dl-danger);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dict-delete-btn:disabled { opacity: .4; cursor: not-allowed; }
.delete-confirm-card {
  padding: 16px 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #e6e9e1;
}
.delete-confirm-card strong { display: block; font-size: 14px; color: var(--dl-text); }
.delete-confirm-card p { margin: 8px 0 0; font-size: 12px; color: var(--dl-text-secondary); line-height: 1.6; }
.dl-btn-danger {
  height: 38px;
  min-width: 104px;
  padding: 0 20px;
  border-radius: 999px;
  border: 0;
  background: var(--dl-danger);
  color: #fff;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dl-btn-danger:disabled { opacity: .5; cursor: not-allowed; }

@media (max-width: 1180px) {
  .settings-dict-layout { grid-template-columns: 1fr; }
  .editor-shell { position: static; }
}
@media (max-width: 780px) {
  .simple-grid { grid-template-columns: 1fr; }
  .dict-search { width: 100%; }
  .nav-divider { display: none; }
}
</style>

<style>
.settings-dark-dialog.el-dialog {
  padding: 0 !important;
  border-radius: 22px !important;
  overflow: hidden;
  background: var(--dl-bg) !important;
  border: 1px solid #cfd4c8;
  box-shadow: 0 24px 60px rgba(15, 16, 14, .22);
}
.settings-dark-dialog .el-dialog__header { padding: 0 !important; margin: 0 !important; }
.settings-dark-dialog .el-dialog__body { padding: 18px 22px !important; background: var(--dl-bg) !important; }
.settings-dark-dialog .el-dialog__footer {
  padding: 14px 22px !important;
  background: #fff !important;
  border-top: 1px solid #e4e7e1;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.settings-dialog-head {
  width: 100%;
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.settings-dialog-head h3 { margin: 0; font-size: 17px; font-weight: 800; color: #fff; }
.settings-dialog-right { display: flex; align-items: center; gap: 10px; }
.danger-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(217, 75, 75, .2);
  color: #ff9c9c;
  border: 1px solid rgba(217, 75, 75, .45);
  font-size: 11px;
  font-weight: 700;
}
.dark-close-circle {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid #343a2f;
  background: #1e221b;
  color: #d8ddd4;
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
}
.dark-close-circle:hover { border-color: var(--dl-lime); color: var(--dl-lime); }
</style>
