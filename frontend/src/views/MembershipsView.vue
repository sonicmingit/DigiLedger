<template>
  <div class="page memberships-page">
    <PageHeader title="数字会员" subtitle="独立于硬件资产，统一管理买断、周期、单次与充值服务。">
      <button
        type="button"
        class="secondary-button"
        @click="switchTab(activeTab === 'list' ? 'stats' : 'list')"
      >
        {{ activeTab === 'list' ? '分类统计' : '← 会员清单' }}
      </button>
      <PrimaryButton label="新增会员" :icon="plusIcon" @click="openCreate" />
    </PageHeader>

    <MembershipStatsPanel v-if="activeTab === 'stats'" ref="statsRef" />

    <template v-else>
      <!-- 简洁轻量提醒条（点击直接筛选全部待关注项，单项名可直达详情） -->
      <div v-if="expiring && expiring.noticeCount > 0" class="calm-remind-bar" :class="{ active: query.noticeOnly }">
        <span class="remind-left">
          <i class="remind-dot" :class="{ overdue: expiring.overdueCount > 0 }" aria-hidden="true" />
          <strong>到期提醒：{{ expiring.noticeCount }} 项待关注</strong>
          <template v-for="item in previewExpiringItems" :key="item.id">
            <span class="remind-sep">·</span>
            <RouterLink :to="`/memberships/${item.id}`" class="remind-detail remind-item-link">
              {{ item.name }}
              {{ item.daysRemaining < 0 ? `已逾期 ${Math.abs(item.daysRemaining)} 天` : `${item.daysRemaining} 天后到期` }}
              <template v-if="item.renewalIntent === 'AUTO_RENEW'">（自动续费）</template>
            </RouterLink>
          </template>
        </span>
        <button type="button" class="remind-filter-btn" @click="toggleNoticeOnly">
          {{ query.noticeOnly ? '已筛选待关注 · 取消筛选 ×' : `筛选查看全部 (${expiring.noticeCount}) →` }}
        </button>
      </div>

      <!-- 统一曜石黑筛选控制条（1:1 复刻物品中心风格） -->
      <section class="memberships-dark-bar" aria-label="数字会员筛选栏">
        <div class="bar-filters">
          <label class="dark-search-box">
            <svg class="search-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <circle cx="11" cy="11" r="7" stroke="currentColor" stroke-width="2" />
              <path d="m20 20-3.5-3.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
            </svg>
            <input
              v-model.trim="query.q"
              placeholder="搜索名称、简介或平台…"
              @keyup.enter="applyFilters"
            />
            <button
              v-if="query.q"
              type="button"
              class="search-clear"
              aria-label="清空搜索词"
              @click="query.q = ''; applyFilters()"
            >
              ×
            </button>
          </label>

          <el-select
            v-model="query.categoryId"
            class="dark-filter-control"
            popper-class="memberships-dark-popper"
            clearable
            placeholder="全部分类"
            @change="applyFilters"
          >
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id">
              <span class="dl-cat-option">
                <i class="cat-dot" :style="{ background: c.color || '#7a8075' }" />
                <span>{{ c.name }}</span>
              </span>
            </el-option>
          </el-select>

          <el-select
            v-model="expireStatusFilter"
            class="dark-filter-control dark-expire-select"
            popper-class="memberships-dark-popper"
            clearable
            placeholder="到期 / 状态"
            @change="onExpireStatusChange"
          >
            <el-option label="30 天内到期" value="WITHIN_30" />
            <el-option label="90 天内到期" value="WITHIN_90" />
            <el-option label="已过期" value="OVERDUE" />
            <el-option label="已停用 / 丢失" value="STOPPED_LOST" />
          </el-select>

          <RouterLink to="/settings?tab=membershipCategories" class="bar-link-ghost">管理分类</RouterLink>
        </div>

        <div class="bar-actions">
          <button type="button" class="bar-btn-lime" @click="applyFilters">搜索</button>
          <button type="button" class="bar-btn-ghost" @click="resetFilters">重置</button>
        </div>
      </section>

      <!-- 统计、类型 Tab 与暗黑分段视图切换条（完全复刻物品中心排版） -->
      <div class="list-meta-bar">
        <div class="meta-left">
          <span class="total-badge">共 <b class="mono">{{ pageData?.total ?? 0 }}</b> 项会员</span>

          <div class="type-tabs-dark" role="tablist" aria-label="会员类型筛选">
            <button
              v-for="tab in typeTabs"
              :key="tab.value"
              type="button"
              role="tab"
              :aria-selected="(query.billingType || '') === tab.value"
              :class="{ active: (query.billingType || '') === tab.value }"
              @click="selectTypeTab(tab.value)"
            >
              {{ tab.label }}
            </button>
          </div>

          <span v-if="activeFilterCount > 0" class="filter-count-pill">
            已筛选 {{ activeFilterCount }} 项
            <button type="button" @click="resetFilters">清空</button>
          </span>
        </div>

        <div class="view-seg-dark" role="tablist" aria-label="视图切换">
          <button
            type="button"
            role="tab"
            :aria-selected="viewMode === 'card'"
            :class="{ active: viewMode === 'card' }"
            @click="setViewMode('card')"
          >
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <rect x="2.5" y="2.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="11.5" y="2.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="2.5" y="11.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="11.5" y="11.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
            </svg>
            <span>卡片视图</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="viewMode === 'list'"
            :class="{ active: viewMode === 'list' }"
            @click="setViewMode('list')"
          >
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <path d="M3 5.5h14M3 10h14M3 14.5h14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            </svg>
            <span>列表视图</span>
          </button>
        </div>
      </div>

      <!-- 暗黑加载 / 错误 / 空态 -->
      <div v-if="loading" class="assets-dark-state" aria-live="polite">
        <div class="state-spinner" />
        <span>正在加载数字会员…</span>
      </div>
      <div v-else-if="error" class="assets-dark-state">
        <strong>暂时无法加载数字会员</strong>
        <p>{{ error }}</p>
        <button type="button" class="bar-btn-ghost" @click="loadList">重新加载</button>
      </div>
      <div v-else-if="!pageData?.items.length" class="assets-dark-state">
        <div class="empty-badge" aria-hidden="true">◇</div>
        <strong>{{ activeFilterCount > 0 ? '没有符合筛选条件的会员' : '还没有数字会员' }}</strong>
        <p>{{ activeFilterCount > 0 ? '试试切换类型 Tab 或清空筛选条件。' : '点击右上角新增第一项买断、周期、单次或充值服务。' }}</p>
        <div class="empty-actions">
          <button v-if="activeFilterCount > 0" type="button" class="bar-btn-ghost" @click="resetFilters">清空筛选</button>
          <PrimaryButton label="新增会员" :icon="plusIcon" @click="openCreate" />
        </div>
      </div>

      <template v-else>
        <!-- 卡片视图（1:1 复刻物品中心轻盈白卡结构） -->
        <section v-if="viewMode === 'card'" class="membership-grid" aria-label="数字会员卡片列表">
          <article
            v-for="(item, index) in pageData.items"
            :key="item.id"
            class="card membership-card"
            tabindex="0"
            @click="goDetail(item.id)"
            @keyup.enter.self="goDetail(item.id)"
          >
            <div class="m-visual" :class="{ soft: index % 2 }">
              <div class="m-visual-icon">
                <DictIconBadge :icon="item.icon" :name="item.name" kind="membership" size="lg" />
              </div>
              <span class="status-pill floating" :class="badgeClass(item)">{{ statusBadgeText(item) }}</span>
              <span class="type-badge mono">{{ BILLING_TYPE_LABEL[item.billingType] }}<template v-if="item.billingType === 'RECURRING' && item.billingCycle !== 'NONE'"> · {{ BILLING_CYCLE_LABEL[item.billingCycle] }}</template><template v-if="item.billingType === 'RECURRING' && item.renewalIntent === 'AUTO_RENEW'"> · 自动</template></span>
            </div>

            <div class="m-body">
              <h2 :title="item.name">{{ item.name }}</h2>
              <p class="m-category">
                <i v-if="item.categoryColor" class="cat-dot inline" :style="{ background: item.categoryColor }" />
                {{ item.categoryName || '未分类' }}<template v-if="item.usePlatform"> · {{ item.usePlatform }}</template>
              </p>

              <p class="card-investment">
                <span>{{ item.billingType === 'RECHARGE' ? '当前余额' : (item.billingType === 'ONE_TIME' ? '总支出' : '累计支出') }}</span>
                <strong class="mono">{{ item.billingType === 'RECHARGE' ? balanceDisplay(item) : spendDisplay(item) }}</strong>
              </p>

              <dl class="m-facts">
                <div>
                  <dt>{{ dateFactLabel(item) }}</dt>
                  <dd class="mono">{{ dateFactValue(item) }}</dd>
                </div>
                <div>
                  <dt>{{ item.billingType === 'RECHARGE' ? '累计充值' : '流水' }}</dt>
                  <dd class="mono">{{ item.billingType === 'RECHARGE' ? spendDisplay(item) : `${item.recordCount} 笔` }}</dd>
                </div>
                <div>
                  <dt>{{ item.billingType === 'RECURRING' ? '周期状态' : '使用情况' }}</dt>
                  <dd>{{ extraFactValue(item) }}</dd>
                </div>
              </dl>

              <div class="card-actions">
                <button
                  type="button"
                  class="action-chip lime"
                  @click.stop="onPrimaryAction(item)"
                >
                  {{ primaryActionLabel(item) }}
                </button>
                <button type="button" class="action-chip" @click.stop="openEdit(item.id)">编辑</button>
                <button type="button" class="action-chip danger" @click.stop="openDeleteDialog(item)">删除</button>
              </div>
            </div>
          </article>
        </section>

        <!-- 列表视图（1:1 复刻物品中心曜石黑表头 + 大尺寸图标底座 + 可排序列） -->
        <section v-else class="asset-list-shell" aria-label="数字会员明细列表">
          <div class="table-scroll">
            <table class="assets-table">
              <thead>
                <tr>
                  <th>会员 / 服务</th>
                  <th>状态</th>
                  <th>类型</th>
                  <th>分类</th>
                  <th class="sortable" :class="{ sorted: query.sortBy === 'firstPurchaseDate' }" @click="toggleSort('firstPurchaseDate')">
                    首次购入 <b class="sort-icon">{{ sortIndicator('firstPurchaseDate') }}</b>
                  </th>
                  <th class="sortable" :class="{ sorted: query.sortBy === 'expireDate' }" @click="toggleSort('expireDate')">
                    到期 / 用量 <b class="sort-icon">{{ sortIndicator('expireDate') }}</b>
                  </th>
                  <th class="sortable" :class="{ sorted: query.sortBy === 'totalSpend' }" @click="toggleSort('totalSpend')">
                    累计支出 <b class="sort-icon">{{ sortIndicator('totalSpend') }}</b>
                  </th>
                  <th class="col-actions">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="item in pageData.items"
                  :key="item.id"
                  tabindex="0"
                  @click="goDetail(item.id)"
                  @keyup.enter="goDetail(item.id)"
                >
                  <td>
                    <div class="list-item-name">
                      <div class="list-thumb">
                        <DictIconBadge :icon="item.icon" :name="item.name" kind="membership" size="lg" />
                      </div>
                      <div class="list-name-copy">
                        <strong :title="item.name">{{ item.name }}</strong>
                        <small>
                          {{ item.usePlatform || '未指定平台' }}
                          <template v-if="item.pendingFxRecordCount > 0"> · 外币待折算</template>
                          <template v-else-if="item.recordCount === 0"> · 无流水</template>
                        </small>
                      </div>
                    </div>
                  </td>
                  <td>
                    <span class="status-pill" :class="badgeClass(item)">{{ statusBadgeText(item) }}</span>
                  </td>
                  <td>
                    <span class="type-pill">
                      {{ BILLING_TYPE_LABEL[item.billingType] }}<template v-if="item.billingType === 'RECURRING' && item.billingCycle !== 'NONE'"> · {{ BILLING_CYCLE_LABEL[item.billingCycle] }}</template>
                    </span>
                    <span v-if="item.billingType === 'RECURRING' && item.renewalIntent === 'AUTO_RENEW'" class="auto-pill">自动</span>
                  </td>
                  <td class="cell-category">
                    <span v-if="item.categoryName" class="cat-cell">
                      <i class="cat-dot" :style="{ background: item.categoryColor || '#7a8075' }" />
                      {{ item.categoryName }}
                    </span>
                    <span v-else class="muted-cell">未分类</span>
                  </td>
                  <td class="mono cell-num">{{ item.firstPurchaseDate || '未记录' }}</td>
                  <td class="mono cell-num">{{ dateCellText(item) }}</td>
                  <td>
                    <div class="spend-stack">
                      <strong class="mono cell-total">{{ spendDisplay(item) }}</strong>
                      <small v-if="item.recordCount > 0">{{ item.recordCount }} 笔流水</small>
                    </div>
                  </td>
                  <td class="col-actions" @click.stop>
                    <div class="row-actions">
                      <button type="button" class="action-chip lg lime" @click.stop="onPrimaryAction(item)">
                        {{ primaryActionLabel(item) }}
                      </button>
                      <button type="button" class="action-chip lg" @click.stop="openEdit(item.id)">编辑</button>
                      <button type="button" class="action-chip lg danger" @click.stop="openDeleteDialog(item)">删除</button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </section>

        <!-- 分页栏（1:1 复刻物品中心样式，始终显示总条数与每页条数） -->
        <div class="pagination-wrap">
          <el-pagination
            class="asset-pagination"
            v-model:current-page="query.page"
            v-model:page-size="query.pageSize"
            :total="pageData.total"
            :page-sizes="[20, 50, 100]"
            layout="total, sizes, prev, pager, next"
            @current-change="loadList"
            @size-change="changePageSize"
          />
        </div>
      </template>
    </template>

    <MembershipEditorDrawer
      v-model:open="drawerOpen"
      :detail="editingDetail"
      :categories="categories"
      :platforms="platforms"
      @saved="onSaved"
    />

    <!-- 统一曜石黑顶栏删除确认弹窗 -->
    <el-dialog
      v-model="deleteDialogOpen"
      :show-close="false"
      width="min(440px, calc(100vw - 24px))"
      class="memberships-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="assets-dialog-head">
          <h3>删除数字会员</h3>
          <div class="assets-dialog-right">
            <span class="danger-badge">不可撤销</span>
            <button type="button" class="dark-close-circle" aria-label="关闭" @click="deleteDialogOpen = false">×</button>
          </div>
        </div>
      </template>
      <div class="delete-confirm-card">
        <strong>确认删除「{{ deleteTarget?.name || '' }}」？</strong>
        <p>删除后该会员及其关联购买、续费流水将被一并移除，此操作无法撤销。</p>
      </div>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="deleteDialogOpen = false">取消</button>
        <button type="button" class="dl-btn-danger" :disabled="deleting" @click="confirmDelete">
          {{ deleting ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import MembershipStatsPanel from '@/components/MembershipStatsPanel.vue'
import MembershipEditorDrawer from '@/components/MembershipEditorDrawer.vue'
import plusIcon from '@/assets/icons/plus.svg'
import {
  deleteMembership,
  fetchExpiringMemberships,
  fetchMembershipCategories,
  fetchMembershipDetail,
  fetchMemberships,
} from '@/api/memberships'
import { fetchPlatforms } from '@/api/settings'
import {
  BILLING_CYCLE_LABEL,
  BILLING_TYPE_LABEL,
  STATUS_LABEL,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipExpiringResponse,
  type MembershipListItem,
  type MembershipListQuery,
  type MembershipPage,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

const VIEW_MODE_KEY = 'dl:memberships:viewMode'

const route = useRoute()
const router = useRouter()

const activeTab = computed<'list' | 'stats'>(() => (route.query.tab === 'stats' ? 'stats' : 'list'))
const viewMode = ref<'card' | 'list'>(readSavedViewMode())
const expireStatusFilter = ref<string>('')
const loading = ref(true)
const error = ref('')
const pageData = ref<MembershipPage>()
const expiring = ref<MembershipExpiringResponse>()
const categories = ref<MembershipCategory[]>([])
const platforms = ref<PlatformItem[]>([])
const drawerOpen = ref(false)
const editingDetail = ref<MembershipDetail | null>(null)
const deleteDialogOpen = ref(false)
const deleteTarget = ref<MembershipListItem | null>(null)
const deleting = ref(false)
const statsRef = ref<InstanceType<typeof MembershipStatsPanel>>()

const typeTabs: ReadonlyArray<{ value: MembershipBillingType | ''; label: string }> = [
  { value: '', label: '全部' },
  { value: 'PERMANENT', label: '买断' },
  { value: 'RECURRING', label: '周期' },
  { value: 'ONE_TIME', label: '单次' },
  { value: 'RECHARGE', label: '充值' },
]

const query = reactive<MembershipListQuery>({
  q: '',
  categoryId: undefined,
  billingType: '',
  expireBucket: '',
  noticeOnly: false,
  statusIn: undefined,
  sortBy: 'updatedAt',
  sortOrder: 'desc',
  page: 1,
  pageSize: 20,
})

function readSavedViewMode(): 'card' | 'list' {
  try {
    return localStorage.getItem(VIEW_MODE_KEY) === 'card' ? 'card' : 'list'
  } catch {
    return 'list'
  }
}

function setViewMode(mode: 'card' | 'list') {
  viewMode.value = mode
  try {
    localStorage.setItem(VIEW_MODE_KEY, mode)
  } catch {
    // ignore storage quota errors
  }
}

const activeFilterCount = computed(() => {
  let n = 0
  if (query.q) n++
  if (query.categoryId) n++
  if (query.billingType) n++
  if (expireStatusFilter.value) n++
  if (query.noticeOnly) n++
  return n
})

const previewExpiringItems = computed(() => (expiring.value?.items || []).slice(0, 2))
const money = (v = 0) => `¥${Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })}`

function spendDisplay(item: MembershipListItem) {
  if (item.recordCount === 0) return '无流水'
  if (item.pendingFxRecordCount > 0 && item.totalSpendCny === 0) return '待折算'
  return money(item.totalSpendCny)
}

function balanceDisplay(item: MembershipListItem) {
  const bal = Math.max(0, Number(item.remainingBalance ?? 0))
  return `¥${bal.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

function primaryActionLabel(item: MembershipListItem) {
  if (item.billingType === 'RECURRING' && (item.expireLevel === 'URGENT' || item.expireLevel === 'OVERDUE')) return '续费'
  return '详情'
}

function switchTab(tab: 'list' | 'stats') {
  router.replace({ query: { ...route.query, tab } })
}

function selectTypeTab(val: MembershipBillingType | '') {
  if ((query.billingType || '') === val) return
  query.billingType = val
  applyFilters()
}

function onExpireStatusChange(val?: string) {
  query.expireBucket = ''
  query.statusIn = undefined
  query.noticeOnly = false
  if (val === 'WITHIN_30' || val === 'WITHIN_90' || val === 'OVERDUE') {
    query.expireBucket = val
    query.sortBy = 'expireDate'
    query.sortOrder = 'asc'
  } else if (val === 'STOPPED_LOST') {
    query.statusIn = 'STOPPED,LOST'
  }
  applyFilters()
}

function toggleNoticeOnly() {
  const next = !query.noticeOnly
  query.noticeOnly = next
  if (next) {
    expireStatusFilter.value = ''
    query.expireBucket = ''
    query.statusIn = undefined
    query.sortBy = 'expireDate'
    query.sortOrder = 'asc'
  } else {
    query.sortBy = 'updatedAt'
    query.sortOrder = 'desc'
  }
  applyFilters()
}

function applyFilters() {
  query.page = 1
  loadList()
}

function resetFilters() {
  query.q = ''
  query.billingType = ''
  query.categoryId = undefined
  query.expireBucket = ''
  query.noticeOnly = false
  query.statusIn = undefined
  query.sortBy = 'updatedAt'
  query.sortOrder = 'desc'
  expireStatusFilter.value = ''
  applyFilters()
}

function changePageSize() {
  query.page = 1
  loadList()
}

function toggleSort(key: NonNullable<MembershipListQuery['sortBy']>) {
  if (query.sortBy === key) {
    query.sortOrder = query.sortOrder === 'asc' ? 'desc' : 'asc'
  } else {
    query.sortBy = key
    query.sortOrder = key === 'expireDate' ? 'asc' : 'desc'
  }
  query.page = 1
  loadList()
}

function sortIndicator(key: NonNullable<MembershipListQuery['sortBy']>) {
  return query.sortBy === key ? (query.sortOrder === 'asc' ? '↑' : '↓') : '↕'
}

function badgeClass(item: MembershipListItem) {
  if (item.expireLevel === 'OVERDUE' || item.expireLevel === 'URGENT') return 'danger'
  if (item.expireLevel === 'SOON_30') return 'warn'
  if (item.expireLevel === 'SOON_90') return 'info'
  if (item.expireLevel === 'MUTED' || item.status === 'STOPPED' || item.status === 'LOST') return 'muted'
  if (item.pendingFxRecordCount > 0) return 'warn'
  return 'ok'
}

function statusBadgeText(item: MembershipListItem) {
  if (item.status === 'STOPPED' || item.status === 'LOST' || item.status === 'EXHAUSTED') {
    return STATUS_LABEL[item.status]
  }
  if (item.expireLevel === 'OVERDUE' && item.daysRemaining != null) {
    return `逾期 ${Math.abs(item.daysRemaining)} 天`
  }
  if (item.expireLevel === 'URGENT' && item.daysRemaining != null) {
    return item.renewalIntent === 'AUTO_RENEW' ? `剩 ${item.daysRemaining} 天 · 自动` : `剩 ${item.daysRemaining} 天`
  }
  if (item.billingType === 'RECURRING' && item.renewalIntent === 'DO_NOT_RENEW') return '到期不续'
  if (item.billingType === 'RECURRING' && item.expireLevel === 'MUTED') return item.status === 'EXPIRED' ? '过期 (静音)' : '已静音'
  if (item.pendingFxRecordCount > 0) return '待补汇率'
  return STATUS_LABEL[item.status]
}

function dateCellText(item: MembershipListItem) {
  if (item.billingType === 'PERMANENT') {
    if (item.longTermUntil) return `长效至 ${item.longTermUntil}`
    return item.useMonths != null ? `已用 ${item.useMonths} 个月` : '永久'
  }
  if (item.billingType === 'RECURRING') {
    if (!item.currentExpireDate) return '未填到期日'
    if (item.daysRemaining != null) {
      return `${item.currentExpireDate} (${item.daysRemaining >= 0 ? `剩${item.daysRemaining}天` : `逾期${Math.abs(item.daysRemaining)}天`})`
    }
    return item.currentExpireDate
  }
  if (item.billingType === 'RECHARGE') {
    return item.status === 'EXHAUSTED' ? '已用完 · 余额 ¥0.00' : `余额 ${balanceDisplay(item)}`
  }
  return '单次购买'
}

function dateFactLabel(item: MembershipListItem) {
  if (item.billingType === 'RECURRING') return '到期日'
  return item.billingType === 'ONE_TIME' ? '购入日期' : '首次购入'
}

function dateFactValue(item: MembershipListItem) {
  if (item.billingType === 'RECURRING') return item.currentExpireDate || '未填写'
  return item.firstPurchaseDate || '未记录'
}

function extraFactValue(item: MembershipListItem) {
  if (item.billingType === 'PERMANENT') {
    if (item.longTermUntil) return item.longTermUntil
    return item.useMonths != null ? `${item.useMonths} 个月` : '永久'
  }
  if (item.billingType === 'RECURRING') {
    if (item.daysRemaining == null) return '未设到期'
    return item.daysRemaining < 0 ? `逾期 ${Math.abs(item.daysRemaining)} 天` : `剩 ${item.daysRemaining} 天`
  }
  if (item.billingType === 'RECHARGE') {
    return item.status === 'EXHAUSTED' ? '已用完' : `${item.recordCount} 笔充值`
  }
  return item.status === 'STOPPED' ? '已停用' : '单次消费'
}

async function loadMeta() {
  const [cats, plats, exp] = await Promise.all([
    fetchMembershipCategories().catch(() => []),
    fetchPlatforms().catch(() => []),
    fetchExpiringMemberships({ limit: 3 }).catch(() => undefined),
  ])
  categories.value = cats
  platforms.value = plats
  expiring.value = exp
}

async function loadList() {
  loading.value = true
  error.value = ''
  try {
    const res = await fetchMemberships({
      ...query,
      q: query.q || undefined,
      expireBucket: query.expireBucket || undefined,
      noticeOnly: query.noticeOnly || undefined,
      billingType: query.billingType || undefined,
      categoryId: query.categoryId || undefined,
    })
    pageData.value = res
    if (!res.items.length && res.total > 0 && (query.page || 1) > 1) {
      query.page = Math.max(1, (query.page || 1) - 1)
      await loadList()
    }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingDetail.value = null
  drawerOpen.value = true
}

async function openEdit(id: number) {
  try {
    editingDetail.value = await fetchMembershipDetail(id)
    drawerOpen.value = true
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

function openDeleteDialog(item: MembershipListItem) {
  deleteTarget.value = item
  deleteDialogOpen.value = true
}

async function confirmDelete() {
  if (!deleteTarget.value) return
  deleting.value = true
  try {
    await deleteMembership(deleteTarget.value.id)
    deleteDialogOpen.value = false
    deleteTarget.value = null
    ElMessage.success('会员已删除')
    await Promise.all([loadMeta(), loadList()])
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    deleting.value = false
  }
}

function goDetail(id: number) {
  router.push(`/memberships/${id}`)
}

function onPrimaryAction(item: MembershipListItem) {
  if (primaryActionLabel(item) === '续费') {
    router.push({ path: `/memberships/${item.id}`, query: { action: 'renew' } })
    return
  }
  goDetail(item.id)
}

async function onSaved(id: number) {
  const wasEdit = Boolean(editingDetail.value?.id)
  editingDetail.value = null
  await loadMeta()
  if (activeTab.value === 'stats') {
    statsRef.value?.reload()
  } else {
    await loadList()
  }
  if (!wasEdit) {
    router.push(`/memberships/${id}`)
  }
}

watch(
  () => [route.query.expireBucket, route.query.categoryId, route.query.noticeOnly],
  ([b, cid, notice]) => {
    if (typeof b === 'string' && ['WITHIN_30', 'WITHIN_90', 'OVERDUE'].includes(b)) {
      expireStatusFilter.value = b
      query.expireBucket = b as MembershipListQuery['expireBucket']
      query.noticeOnly = false
      query.sortBy = 'expireDate'
      query.sortOrder = 'asc'
    }
    if (notice === '1' || notice === 'true') {
      query.noticeOnly = true
      query.expireBucket = ''
      expireStatusFilter.value = ''
      query.sortBy = 'expireDate'
      query.sortOrder = 'asc'
    }
    if (cid !== undefined && cid !== null && String(cid).trim() !== '') {
      const parsed = Number(cid)
      if (Number.isFinite(parsed) && parsed > 0) {
        query.categoryId = parsed
      }
    }
  },
  { immediate: true },
)

onMounted(async () => {
  await Promise.all([loadMeta(), loadList()])
})
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.page.memberships-page { max-width: min(1760px, 100%); }
.memberships-page :deep(.page-header) {
  height: auto;
  min-height: 68px;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

/* 简洁轻量提醒条 */
.calm-remind-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  margin-bottom: 14px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e5e8e0;
  font-size: 13px;
  color: var(--dl-text-secondary);
  flex-wrap: wrap;
  transition: background .15s, border-color .15s;
}
.calm-remind-bar.active {
  background: var(--dl-black);
  border-color: #262b22;
  color: #e6ebe2;
}
.remind-left { display: inline-flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.remind-left strong { color: var(--dl-text); font-weight: 700; }
.calm-remind-bar.active .remind-left strong { color: #fff; }
.remind-dot { width: 8px; height: 8px; border-radius: 999px; background: #f5a623; flex: none; }
.remind-dot.overdue { background: #d94b4b; }
.remind-sep { color: var(--dl-muted); }
.remind-detail { color: var(--dl-text); font-weight: 500; }
.remind-item-link { text-decoration: none; padding: 2px 6px; border-radius: 6px; transition: background .15s; }
.remind-item-link:hover { background: rgba(183, 255, 60, .28); }
.calm-remind-bar.active .remind-detail { color: #dce3d6; }
.remind-filter-btn {
  border: 0;
  padding: 6px 14px;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: opacity .15s;
}
.remind-filter-btn:hover { opacity: .88; }
.calm-remind-bar.active .remind-filter-btn {
  background: var(--dl-lime);
  color: var(--dl-black);
}

/* 1. 曜石黑一体化筛选控制条（复刻物品中心） */
.memberships-dark-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 14px;
  margin-bottom: 16px;
  border-radius: 20px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  box-shadow: 0 10px 26px rgba(15, 16, 14, .09);
}
.bar-filters {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.dark-search-box {
  flex: 1 1 240px;
  max-width: 360px;
  height: 38px;
  padding: 0 12px 0 14px;
  border-radius: 999px;
  background: #1a1e17;
  border: 1px solid #2e3429;
  display: flex;
  align-items: center;
  gap: 8px;
  transition: border-color .15s, box-shadow .15s;
}
.dark-search-box:focus-within {
  border-color: var(--dl-lime);
  box-shadow: 0 0 0 2px rgba(183, 255, 60, .2);
}
.search-svg { width: 16px; height: 16px; color: #9ea598; flex: none; }
.dark-search-box input {
  width: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: #fff;
  font-size: 13px;
}
.dark-search-box input::placeholder { color: #8c9386; }
.search-clear {
  width: 20px;
  height: 20px;
  border: 0;
  border-radius: 50%;
  background: #2b3126;
  color: #d6dcd2;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
  flex: none;
}
.search-clear:hover { background: var(--dl-lime); color: var(--dl-black); }

.memberships-dark-bar :deep(.dark-filter-control) { width: 146px; flex: none; }
.memberships-dark-bar :deep(.dark-filter-control.dark-expire-select) { width: 152px; }
.memberships-dark-bar :deep(.dark-filter-control .el-select__wrapper) {
  min-height: 38px !important;
  height: 38px !important;
  border-radius: 999px !important;
  background: #1a1e17 !important;
  box-shadow: 0 0 0 1px #2e3429 inset !important;
  padding: 0 14px !important;
}
.memberships-dark-bar :deep(.dark-filter-control .el-select__wrapper.is-focused) {
  box-shadow: 0 0 0 1.5px var(--dl-lime) inset !important;
}
.memberships-dark-bar :deep(.dark-filter-control .el-select__placeholder),
.memberships-dark-bar :deep(.dark-filter-control .el-select__selected-item),
.memberships-dark-bar :deep(.dark-filter-control .el-select__caret) {
  color: #dfe5db !important;
  font-size: 12.5px;
  font-weight: 600;
}
.memberships-dark-bar :deep(.dark-filter-control .el-select__placeholder.is-transparent) {
  color: #8f9789 !important;
}

.dl-cat-option { display: inline-flex; align-items: center; gap: 8px; }
.bar-link-ghost {
  height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #d6dcd2;
  font-size: 12.5px;
  font-weight: 700;
  text-decoration: none;
  display: inline-flex;
  align-items: center;
  transition: border-color .15s, color .15s;
}
.bar-link-ghost:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.bar-actions { display: flex; align-items: center; gap: 8px; flex: none; }
.bar-btn-lime {
  height: 38px;
  padding: 0 20px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
  transition: transform .12s, box-shadow .15s;
}
.bar-btn-lime:hover { transform: translateY(-1px); box-shadow: 0 6px 14px rgba(183, 255, 60, .28); }
.bar-btn-ghost {
  height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #d6dcd2;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: border-color .15s, color .15s;
}
.bar-btn-ghost:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 暗黑加载/空态 */
.assets-dark-state {
  min-height: 360px;
  padding: 48px 28px;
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
.empty-badge {
  width: 62px;
  height: 62px;
  border-radius: 18px;
  border: 1.5px dashed rgba(183, 255, 60, .6);
  background: rgba(183, 255, 60, .09);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 26px;
}
.assets-dark-state strong { font-size: 18px; font-weight: 800; }
.assets-dark-state p,
.assets-dark-state span { margin: 0; font-size: 13px; color: #9ea598; }
.empty-actions { display: flex; align-items: center; gap: 10px; margin-top: 6px; }

/* 统计、类型 Tab 与视图切换条 */
.list-meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.meta-left { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.total-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 14px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dfe3da;
  font-size: 13px;
  font-weight: 700;
  color: var(--dl-text-secondary);
}
.total-badge b { color: var(--dl-text); font-size: 14.5px; }

.type-tabs-dark {
  display: inline-flex;
  padding: 4px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dfe3da;
  gap: 2px;
}
.type-tabs-dark button {
  height: 30px;
  padding: 0 15px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .14s, color .14s;
}
.type-tabs-dark button:hover { color: var(--dl-text); background: var(--dl-bg-alt); }
.type-tabs-dark button.active {
  background: var(--dl-black);
  color: var(--dl-lime);
}

.filter-count-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #f4ffdf;
  border: 1px solid #cce98f;
  color: #365200;
  font-size: 12px;
  font-weight: 700;
}
.filter-count-pill button {
  border: 0;
  background: transparent;
  color: #171915;
  font-weight: 800;
  font-size: 12px;
  cursor: pointer;
  text-decoration: underline;
  padding: 0;
}

.view-seg-dark {
  display: inline-flex;
  padding: 4px;
  border-radius: 999px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  gap: 4px;
}
.view-seg-dark button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #aeb6a8;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.view-seg-dark button svg { width: 14px; height: 14px; flex: none; }
.view-seg-dark button:hover { color: #fff; }
.view-seg-dark button.active { background: var(--dl-lime); color: var(--dl-black); }

/* 2A. 卡片视图（1:1 复刻物品中心白卡结构） */
.membership-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 20px;
}
.membership-card {
  padding: 15px;
  border: 1px solid #e3e6de;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  transition: transform .16s ease, box-shadow .16s ease, border-color .16s ease;
}
.membership-card:hover,
.membership-card:focus-visible {
  outline: 0;
  transform: translateY(-3px);
  border-color: var(--dl-black);
  box-shadow: 0 14px 30px rgba(15, 16, 14, .09);
}
.m-visual {
  position: relative;
  height: 140px;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 18px;
  background: var(--dl-bg-alt);
  border: 1px solid #ebeee7;
}
.m-visual.soft { background: #f3f9e8; }
.m-visual-icon {
  transform: scale(1.22);
  transition: transform .2s ease;
}
.membership-card:hover .m-visual-icon { transform: scale(1.3); }

.type-badge {
  position: absolute;
  left: 10px;
  bottom: 10px;
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, .94);
  border: 1px solid #d7ddd1;
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 700;
  backdrop-filter: blur(6px);
}

.m-body { padding-top: 13px; display: flex; flex-direction: column; flex: 1; }
.m-body h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 800;
  line-height: 1.3;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.m-category {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--dl-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: flex;
  align-items: center;
  gap: 5px;
}
.cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: none; display: inline-block; }
.cat-dot.inline { width: 7px; height: 7px; }

.card-investment {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 10px;
  margin: 10px 0 2px;
  padding: 8px 10px;
  border-radius: var(--dl-radius-sm);
  background: var(--dl-black);
  color: #c6cdc0;
  font-size: 11px;
  font-weight: 600;
}
.card-investment strong {
  min-width: 0;
  max-width: 100%;
  margin-inline-start: auto;
  color: var(--dl-lime);
  font-size: 18px;
  font-weight: 800;
  line-height: 1.25;
  text-align: end;
  overflow-wrap: anywhere;
}

.m-facts {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, .75fr) minmax(0, 1fr);
  gap: 8px;
  margin: 10px 0 0;
  line-height: 1.4;
}
.m-facts dt { font-size: 11px; color: var(--dl-text-secondary); }
.m-facts dd { margin: 2px 0 0; font-size: 12px; font-weight: 700; color: var(--dl-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.card-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid #eff1ec;
}

/* 状态徽章（复刻物品中心） */
.status-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 11.5px;
  font-weight: 800;
  white-space: nowrap;
}
.status-pill.floating { position: absolute; top: 10px; right: 10px; box-shadow: 0 4px 10px rgba(15, 16, 14, .12); }
.status-pill.ok { background: var(--dl-lime); border-color: #9fe81e; color: var(--dl-black); }
.status-pill.warn { background: #fff0d5; border-color: #f3c46b; color: #8f5600; }
.status-pill.danger { background: #feeaea; border-color: #f4bdb4; color: #bd3c28; }
.status-pill.info { background: #e2eeff; border-color: #a8c7fa; color: #1d4ed8; }
.status-pill.muted { background: #eef0eb; border-color: #cfd5c9; color: #4e554b; }

.action-chip {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #e2e6dd;
  background: #f7f8f5;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: background .14s, border-color .14s, color .14s;
}
.action-chip:hover { border-color: var(--dl-black); color: var(--dl-text); background: #fff; }
.action-chip.lime { background: #ecffc9; border-color: #c5ec7c; color: #365200; }
.action-chip.lime:hover { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.action-chip.danger { background: #fff2f0; border-color: #f6ceca; color: var(--dl-danger); }
.action-chip.danger:hover { background: var(--dl-danger); border-color: var(--dl-danger); color: #fff; }
.action-chip.lg { height: 32px; padding: 0 13px; font-size: 12.5px; }

/* 2B. 列表视图（1:1 复刻物品中心曜石黑表头 + 54px 大图标底座 + 大字号高可读排版） */
.asset-list-shell {
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #dfe3da;
  box-shadow: 0 10px 28px rgba(15, 16, 14, .06);
}
.table-scroll { overflow-x: auto; }
.assets-table {
  width: 100%;
  min-width: 980px;
  border-collapse: collapse;
  font-size: 13.5px;
}
.assets-table thead tr { background: var(--dl-black); }
.assets-table th {
  padding: 16px 14px;
  color: #b5bcb0;
  font-size: 12.5px;
  font-weight: 700;
  text-align: left;
  white-space: nowrap;
  border-bottom: 1px solid #262b22;
}
.assets-table th.sortable { cursor: pointer; user-select: none; transition: color .14s; }
.assets-table th.sortable:hover,
.assets-table th.sorted { color: #fff; }
.sort-icon { margin-left: 4px; color: #6b7366; font-size: 12px; }
.assets-table th.sorted .sort-icon { color: var(--dl-lime); }

.assets-table td {
  padding: 14px 14px;
  border-bottom: 1px solid #eef0eb;
  color: var(--dl-text-secondary);
  vertical-align: middle;
  white-space: nowrap;
}
.assets-table tbody tr {
  cursor: pointer;
  transition: background .12s;
}
.assets-table tbody tr:hover { background: #f8ffec; }
.assets-table tbody tr:last-child td { border-bottom: 0; }

.list-item-name {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 220px;
}
.list-thumb {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  overflow: hidden;
  background: var(--dl-bg);
  border: 1px solid #e3e6de;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.list-thumb :deep(.dict-icon-badge) {
  border: 0;
  box-shadow: none;
  background: transparent;
}
.list-name-copy { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.list-name-copy strong {
  font-size: 15px;
  font-weight: 800;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 260px;
}
.list-name-copy small { font-size: 12px; color: var(--dl-muted); }

.type-pill {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  border: 1px solid #dfe3da;
  color: var(--dl-text);
  font-size: 12px;
  font-weight: 700;
}
.auto-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  margin-left: 6px;
  padding: 0 8px;
  border-radius: 999px;
  background: #ecffc9;
  border: 1px solid #c5ec7c;
  color: #365200;
  font-size: 11px;
  font-weight: 700;
}
.cell-category { font-size: 13.5px; color: var(--dl-text); font-weight: 500; }
.cat-cell { display: inline-flex; align-items: center; gap: 7px; }
.cell-num { font-size: 13.5px; color: var(--dl-text-secondary); }
.spend-stack { display: flex; flex-direction: column; gap: 2px; }
.spend-stack small { font-size: 11.5px; color: var(--dl-muted); }
.cell-total { font-size: 16px; font-weight: 800; color: var(--dl-text); }
.muted-cell { color: var(--dl-muted); }
.col-actions { text-align: right; }
.row-actions { display: inline-flex; align-items: center; gap: 8px; }

/* 分页栏（1:1 复刻物品中心） */
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}
.asset-pagination :deep(.el-pager li.is-active) {
  background: var(--dl-black) !important;
  color: var(--dl-lime) !important;
  border-radius: 10px;
  font-weight: 800;
}
.asset-pagination :deep(.el-pager li),
.asset-pagination :deep(.btn-prev),
.asset-pagination :deep(.btn-next) {
  border-radius: 10px;
  font-weight: 600;
}

.delete-confirm-card {
  padding: 16px 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #e6e9e1;
}
.delete-confirm-card strong { display: block; font-size: 14px; color: var(--dl-text); }
.delete-confirm-card p { margin: 8px 0 0; font-size: 12.5px; color: var(--dl-text-secondary); line-height: 1.6; }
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

@media (max-width: 1560px) {
  .dark-search-box { flex: 1 1 200px; }
  .assets-table th,
  .assets-table td { padding: 13px 10px; }
  .list-item-name { min-width: 186px; gap: 11px; }
  .list-name-copy strong { max-width: 180px; font-size: 14.5px; }
  .action-chip.lg { padding: 0 10px; font-size: 12px; }
  .row-actions { gap: 6px; }
}
@media (max-width: 1320px) {
  .membership-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 980px) {
  .membership-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dark-search-box { max-width: none; flex-basis: 100%; }
}
@media (max-width: 640px) {
  .membership-grid { grid-template-columns: 1fr; }
  .memberships-dark-bar :deep(.dark-filter-control),
  .memberships-dark-bar :deep(.dark-filter-control.dark-expire-select) { width: calc(50% - 4px); }
}
</style>

<!-- 独立暗核下拉弹层与删除弹窗样式（不依赖 AssetsView 懒加载分包） -->
<style>
.memberships-dark-popper.el-popper {
  background: #151813 !important;
  border: 1px solid #2e3429 !important;
  border-radius: 16px !important;
  box-shadow: 0 18px 42px rgba(0, 0, 0, .42) !important;
  overflow: hidden;
}
.memberships-dark-popper .el-popper__arrow::before {
  background: #151813 !important;
  border-color: #2e3429 !important;
}
.memberships-dark-popper .el-select-dropdown__item {
  color: #d8ded4 !important;
  font-size: 13px;
  font-weight: 600;
  height: 38px;
  line-height: 38px;
  border-radius: 10px;
  margin: 2px 6px;
  padding: 0 12px;
}
.memberships-dark-popper .el-select-dropdown__item.is-hovering,
.memberships-dark-popper .el-select-dropdown__item:hover {
  background: #23281f !important;
  color: #fff !important;
}
.memberships-dark-popper .el-select-dropdown__item.is-selected {
  background: rgba(183, 255, 60, .14) !important;
  color: var(--dl-lime) !important;
  font-weight: 800;
}
.memberships-dark-popper .el-select-dropdown__empty { color: #8c9386 !important; }

.memberships-dark-dialog.el-dialog {
  padding: 0 !important;
  border-radius: 22px !important;
  overflow: hidden;
  background: var(--dl-bg) !important;
  border: 1px solid #cfd4c8;
  box-shadow: 0 24px 60px rgba(15, 16, 14, .22);
}
.memberships-dark-dialog .el-dialog__header { padding: 0 !important; margin: 0 !important; }
.memberships-dark-dialog .el-dialog__body { padding: 18px 22px !important; background: var(--dl-bg) !important; }
.memberships-dark-dialog .el-dialog__footer {
  padding: 14px 22px !important;
  background: #fff !important;
  border-top: 1px solid #e4e7e1;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.memberships-dark-dialog .assets-dialog-head {
  width: 100%;
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.memberships-dark-dialog .assets-dialog-head h3 { margin: 0; font-size: 17px; font-weight: 800; color: #fff; }
.memberships-dark-dialog .assets-dialog-right { display: flex; align-items: center; gap: 10px; }
.memberships-dark-dialog .danger-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(217, 75, 75, .2);
  color: #ff9c9c;
  border: 1px solid rgba(217, 75, 75, .45);
  font-size: 11px;
  font-weight: 700;
}
.memberships-dark-dialog .dark-close-circle {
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
.memberships-dark-dialog .dark-close-circle:hover {
  border-color: var(--dl-lime);
  color: var(--dl-lime);
}
</style>
