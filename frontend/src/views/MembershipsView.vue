<template>
  <div class="page memberships-page">
    <PageHeader title="数字会员" subtitle="独立于硬件资产，统一管理永久买断、周期会员与一次性额度。">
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
      <!-- 简洁轻量提醒条（不喧宾夺主） -->
      <div v-if="expiring && expiring.noticeCount > 0" class="calm-remind-bar">
        <span class="remind-left">
          <i class="remind-dot" :class="{ overdue: expiring.overdueCount > 0 }" aria-hidden="true" />
          <span>到期提醒：{{ expiring.noticeCount }} 项待关注</span>
          <template v-if="topExpiring">
            <span class="remind-sep">·</span>
            <span class="remind-detail">
              {{ topExpiring.name }}
              {{ topExpiring.daysRemaining < 0 ? `已逾期 ${Math.abs(topExpiring.daysRemaining)} 天` : `${topExpiring.daysRemaining} 天后到期` }}
              <template v-if="topExpiring.renewalIntent === 'AUTO_RENEW'">（自动续费）</template>
            </span>
          </template>
        </span>
        <RouterLink v-if="topExpiring" :to="`/memberships/${topExpiring.id}`" class="remind-link">查看 →</RouterLink>
      </div>

      <!-- 统一紧凑筛选栏：类型 / 分类 / 到期状态全部收进下拉 -->
      <div class="filter-bar">
        <div class="filter-controls">
          <el-select
            v-model="query.billingType"
            clearable
            placeholder="全部类型"
            style="width: 132px"
            class="dl-select"
            @change="reloadList"
          >
            <el-option label="买断" value="PERMANENT" />
            <el-option label="周期" value="RECURRING" />
            <el-option label="一次性购入" value="ONE_TIME" />
          </el-select>
          <el-select
            v-model="query.categoryId"
            clearable
            placeholder="全部分类"
            style="width: 136px"
            class="dl-select"
            @change="reloadList"
          >
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
          <el-select
            v-model="expireStatusFilter"
            clearable
            placeholder="到期 / 状态"
            style="width: 148px"
            class="dl-select"
            @change="onExpireStatusChange"
          >
            <el-option label="30 天内到期" value="WITHIN_30" />
            <el-option label="90 天内到期" value="WITHIN_90" />
            <el-option label="已过期" value="OVERDUE" />
            <el-option label="已停用 / 丢失" value="STOPPED_LOST" />
          </el-select>
          <button v-if="hasActiveFilter" type="button" class="reset-filter-btn" @click="resetFilters">重置</button>
        </div>
        <div class="filter-right">
          <RouterLink to="/settings?tab=membershipCategories" class="manage-cat-link">管理分类</RouterLink>
          <label class="search-mini">
            <input v-model.trim="query.q" placeholder="搜索名称 / 简介…" @keyup.enter="reloadList" />
          </label>
        </div>
      </div>

      <AsyncState :loading="loading" :error="error" :empty="!pageData?.items.length" empty-title="暂无数字会员记录" empty-text="点击右上角「新增会员」开始记录。" @retry="loadList">
        <div v-if="pageData" class="card table-card">
          <table class="m-table">
            <thead>
              <tr>
                <th>会员 / 服务</th>
                <th>分类</th>
                <th>计费类型</th>
                <th>状态 / 提醒</th>
                <th>到期 / 用量</th>
                <th>累计支出 (CNY)</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in pageData.items" :key="item.id" @click="goDetail(item.id)">
                <td>
                  <div class="svc-cell">
                    <DictIconBadge :icon="item.icon" :name="item.name" kind="membership" size="md" />
                    <div class="svc-copy">
                      <strong>{{ item.name }}</strong>
                      <span>
                        {{ item.billingType === 'RECURRING' ? BILLING_CYCLE_LABEL[item.billingCycle] : (item.usePlatform || BILLING_TYPE_LABEL[item.billingType]) }}
                        <template v-if="item.pendingFxRecordCount > 0"> · 外币待折算</template>
                        <template v-else-if="item.recordCount === 0"> · 无流水</template>
                      </span>
                    </div>
                  </div>
                </td>
                <td>
                  <span v-if="item.categoryName" class="cat-cell">
                    <i class="cat-dot" :style="{ background: item.categoryColor || '#7a8075' }" />
                    {{ item.categoryName }}
                  </span>
                  <span v-else class="subtle">未分类</span>
                </td>
                <td class="subtle">{{ BILLING_TYPE_LABEL[item.billingType] }}</td>
                <td>
                  <span class="status-pill" :class="badgeClass(item)">{{ statusBadgeText(item) }}</span>
                </td>
                <td class="subtle">{{ dateCellText(item) }}</td>
                <td>
                  <div class="spend-cell">
                    <strong>{{ item.recordCount === 0 ? '无流水' : (item.pendingFxRecordCount > 0 && item.totalSpendCny === 0 ? '待折算' : money(item.totalSpendCny)) }}</strong>
                    <span v-if="item.recordCount > 0">{{ item.recordCount }} 笔流水</span>
                  </div>
                </td>
                <td @click.stop>
                  <button
                    type="button"
                    class="row-btn"
                    :class="{ primary: item.billingType === 'RECURRING' && item.expireLevel === 'URGENT' }"
                    @click="goDetail(item.id)"
                  >
                    {{ item.billingType === 'RECURRING' && (item.expireLevel === 'URGENT' || item.expireLevel === 'OVERDUE') ? '续费' : '详情' }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>

          <div v-if="pageData.total > pageData.pageSize" class="pager">
            <span class="subtle">共 {{ pageData.total }} 条</span>
            <el-pagination
              v-model:current-page="query.page"
              :page-size="pageData.pageSize"
              :total="pageData.total"
              layout="prev, pager, next"
              @current-change="loadList"
            />
          </div>
        </div>
      </AsyncState>
    </template>

    <MembershipEditorDrawer
      v-model:open="drawerOpen"
      :categories="categories"
      :platforms="platforms"
      @saved="onSaved"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import AsyncState from '@/components/AsyncState.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import MembershipStatsPanel from '@/components/MembershipStatsPanel.vue'
import MembershipEditorDrawer from '@/components/MembershipEditorDrawer.vue'
import plusIcon from '@/assets/icons/plus.svg'
import {
  fetchExpiringMemberships,
  fetchMembershipCategories,
  fetchMemberships,
} from '@/api/memberships'
import { fetchPlatforms } from '@/api/settings'
import {
  BILLING_CYCLE_LABEL,
  BILLING_TYPE_LABEL,
  STATUS_LABEL,
  type MembershipCategory,
  type MembershipExpiringResponse,
  type MembershipListItem,
  type MembershipListQuery,
  type MembershipPage,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

const route = useRoute()
const router = useRouter()

const activeTab = computed<'list' | 'stats'>(() => (route.query.tab === 'stats' ? 'stats' : 'list'))
const expireStatusFilter = ref<string>('')
const loading = ref(true)
const error = ref('')
const pageData = ref<MembershipPage>()
const expiring = ref<MembershipExpiringResponse>()
const categories = ref<MembershipCategory[]>([])
const platforms = ref<PlatformItem[]>([])
const drawerOpen = ref(false)
const statsRef = ref<InstanceType<typeof MembershipStatsPanel>>()

const query = reactive<MembershipListQuery>({
  q: '',
  categoryId: undefined,
  billingType: '',
  expireBucket: '',
  statusIn: undefined,
  page: 1,
  pageSize: 20,
})

const hasActiveFilter = computed(() =>
  Boolean(query.billingType || query.categoryId || expireStatusFilter.value || query.q),
)

const topExpiring = computed(() => expiring.value?.items?.[0] || null)
const money = (v = 0) => `¥ ${Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

function switchTab(tab: 'list' | 'stats') {
  router.replace({ query: { ...route.query, tab } })
}

function onExpireStatusChange(val?: string) {
  query.page = 1
  query.expireBucket = ''
  query.statusIn = undefined
  if (val === 'WITHIN_30' || val === 'WITHIN_90' || val === 'OVERDUE') {
    query.expireBucket = val
  } else if (val === 'STOPPED_LOST') {
    query.statusIn = 'STOPPED,LOST'
  }
  loadList()
}

function resetFilters() {
  query.q = ''
  query.billingType = ''
  query.categoryId = undefined
  query.expireBucket = ''
  query.statusIn = undefined
  expireStatusFilter.value = ''
  reloadList()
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
    return `已逾期 ${Math.abs(item.daysRemaining)} 天`
  }
  if (item.expireLevel === 'URGENT' && item.daysRemaining != null) {
    return item.renewalIntent === 'AUTO_RENEW' ? `剩 ${item.daysRemaining} 天 · 自动扣款` : `剩 ${item.daysRemaining} 天`
  }
  if (item.billingType === 'RECURRING' && item.renewalIntent === 'DO_NOT_RENEW') return '到期不续'
  if (item.billingType === 'RECURRING' && item.expireLevel === 'MUTED') return item.status === 'EXPIRED' ? '已过期 (静音)' : '已静音'
  if (item.pendingFxRecordCount > 0) return '待补汇率'
  return STATUS_LABEL[item.status]
}

function dateCellText(item: MembershipListItem) {
  if (item.billingType === 'PERMANENT') {
    if (item.longTermUntil) return `长效至 ${item.longTermUntil}`
    return item.useMonths != null ? `已用 ${item.useMonths} 个月` : (item.firstPurchaseDate || '永久')
  }
  if (item.billingType === 'RECURRING') {
    if (!item.currentExpireDate) return '未填到期日'
    return item.daysRemaining != null ? `${item.currentExpireDate} (${item.daysRemaining >= 0 ? `${item.daysRemaining}天` : `逾期${Math.abs(item.daysRemaining)}天`})` : item.currentExpireDate
  }
  return item.status === 'EXHAUSTED' ? '已全部用完' : '按量使用中'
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
    pageData.value = await fetchMemberships({
      ...query,
      q: query.q || undefined,
      expireBucket: query.expireBucket || undefined,
      billingType: query.billingType || undefined,
      categoryId: query.categoryId || undefined,
    })
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function reloadList() {
  query.page = 1
  loadList()
}

function openCreate() {
  drawerOpen.value = true
}

function goDetail(id: number) {
  router.push(`/memberships/${id}`)
}

async function onSaved(id: number) {
  await loadMeta()
  if (activeTab.value === 'stats') {
    statsRef.value?.reload()
  } else {
    await loadList()
  }
  router.push(`/memberships/${id}`)
}

watch(
  () => route.query.expireBucket,
  (b) => {
    if (typeof b === 'string' && ['WITHIN_30', 'WITHIN_90', 'OVERDUE'].includes(b)) {
      expireStatusFilter.value = b
      query.expireBucket = b as MembershipListQuery['expireBucket']
    }
  },
  { immediate: true },
)

onMounted(async () => {
  await Promise.all([loadMeta(), loadList()])
})
</script>

<style scoped>
.calm-remind-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  margin-bottom: 18px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e5e8e0;
  font-size: 13px;
  color: var(--dl-text-secondary);
}
.remind-left { display: inline-flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.remind-dot { width: 8px; height: 8px; border-radius: 999px; background: #f5a623; flex: none; }
.remind-dot.overdue { background: #d94b4b; }
.remind-sep { color: var(--dl-muted); }
.remind-detail { color: var(--dl-text); font-weight: 500; }
.remind-link { padding: 4px 12px; border-radius: 999px; background: var(--dl-bg-alt); color: var(--dl-text); font-size: 12px; font-weight: 600; text-decoration: none; white-space: nowrap; }
.remind-link:hover { background: #dfe2db; }

.filter-bar { display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; margin-bottom: 18px; }
.filter-controls { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.reset-filter-btn { border: 0; background: transparent; color: var(--dl-text-secondary); font-size: 12.5px; font-weight: 600; padding: 6px 8px; cursor: pointer; }
.reset-filter-btn:hover { color: var(--dl-text); text-decoration: underline; }
.filter-right { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.manage-cat-link { font-size: 12.5px; font-weight: 600; color: var(--dl-text-secondary); text-decoration: none; white-space: nowrap; }
.manage-cat-link:hover { color: var(--dl-text); text-decoration: underline; }
.search-mini { display: flex; align-items: center; height: 38px; padding: 0 14px; border-radius: 999px; background: #fff; border: 1px solid #e2e6dd; }
.search-mini input { border: 0; outline: 0; font-size: 12.5px; width: 168px; color: var(--dl-text); }

.table-card { overflow-x: auto; padding: 4px 0 0; }
.m-table { width: 100%; border-collapse: collapse; min-width: 820px; }
.m-table th { text-align: left; font-size: 11.5px; font-weight: 600; color: var(--dl-muted); padding: 14px 20px; background: #fafbf8; border-bottom: 1px solid #eef0ea; }
.m-table td { padding: 14px 20px; border-bottom: 1px solid #f0f2ec; font-size: 13px; vertical-align: middle; }
.m-table tbody tr { cursor: pointer; transition: background .12s; }
.m-table tbody tr:hover { background: #f8faf5; }
.m-table tbody tr:last-child td { border-bottom: 0; }

.svc-cell { display: flex; align-items: center; gap: 11px; }
.svc-copy strong { display: block; font-size: 13.5px; color: var(--dl-text); }
.svc-copy span { display: block; font-size: 11px; color: var(--dl-muted); margin-top: 2px; }
.cat-cell { display: inline-flex; align-items: center; gap: 6px; color: var(--dl-text-secondary); font-size: 12.5px; }
.cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: none; }
.spend-cell strong { display: block; font-size: 13.5px; }
.spend-cell span { display: block; font-size: 11px; color: var(--dl-muted); margin-top: 2px; }

.status-pill { display: inline-flex; align-items: center; padding: 3px 10px; border-radius: 999px; font-size: 11px; font-weight: 600; white-space: nowrap; }
.status-pill.ok { background: #dcfaec; color: #177a49; }
.status-pill.warn { background: #fff3d9; color: #a6670b; }
.status-pill.danger { background: #feeaea; color: #c03636; }
.status-pill.info { background: #e2eeff; color: #1d4ed8; }
.status-pill.muted { background: var(--dl-bg-alt); color: var(--dl-muted); }

.row-btn { border: 0; padding: 6px 14px; border-radius: 999px; background: var(--dl-bg-alt); color: var(--dl-text); font-size: 12px; font-weight: 600; cursor: pointer; }
.row-btn:hover { background: #dfe2db; }
.row-btn.primary { background: var(--dl-lime); color: var(--dl-black); }

.pager { display: flex; align-items: center; justify-content: space-between; padding: 14px 20px; border-top: 1px solid #f0f2ec; }
</style>
