<template>
  <div class="page membership-detail-page">
    <div class="detail-top">
      <div class="detail-crumb">
        <RouterLink to="/memberships" class="back-pill">← 数字会员</RouterLink>
        <template v-if="detail">
          <span class="crumb-sep" aria-hidden="true">/</span>
          <RouterLink
            v-if="detail.categoryId"
            class="crumb-cat crumb-link"
            :to="{ path: '/memberships', query: { categoryId: String(detail.categoryId) } }"
          >
            <i v-if="detail.categoryColor" class="crumb-cat-dot" :style="{ background: detail.categoryColor }" />
            <span>{{ detail.categoryName || '未分类' }}</span>
          </RouterLink>
          <span v-else class="crumb-cat">{{ detail.categoryName || '未分类' }}</span>
          <span class="crumb-sep" aria-hidden="true">/</span>
          <span class="crumb-name">{{ detail.name }}</span>
        </template>
      </div>
      <div v-if="detail" class="top-actions">
        <button type="button" class="secondary-button" @click="drawerOpen = true">编辑</button>
        <button
          v-if="detail.billingType === 'RECURRING' && detail.manualStatus !== 'STOPPED'"
          type="button"
          class="secondary-button"
          @click="toggleIntent"
        >
          {{ detail.renewalIntent === 'DO_NOT_RENEW' ? '恢复计划续费' : '设为到期不续' }}
        </button>
        <button
          v-if="detail.billingType === 'RECHARGE' && (detail.oneTimeStats?.activeQuotaCount || 0) > 0"
          type="button"
          class="pill-button dark-button"
          @click="openExhaust(null)"
        >
          标记用完
        </button>
        <button type="button" class="pill-button primary-button" @click="openNewRecord">
          {{ detail.billingType === 'RECURRING' ? '+ 续费' : (detail.billingType === 'RECHARGE' ? '+ 充值' : (detail.billingType === 'ONE_TIME' ? '+ 记一笔' : '+ 升级/赠送')) }}
        </button>
        <button type="button" class="pill-button danger-solid-btn" @click="removeMembership">
          删除
        </button>
      </div>
    </div>

    <AsyncState :loading="loading" :error="error" :empty="!detail" @retry="load">
      <template v-if="detail">
        <div class="detail-hero-head">
          <DictIconBadge :icon="detail.icon" :name="detail.name" kind="membership" size="lg" />
          <div>
            <h1>{{ detail.name }}</h1>
            <p class="subtle detail-meta-line">
              <span>{{ detail.categoryName || '未分类' }} · {{ BILLING_TYPE_LABEL[detail.billingType] }}<template v-if="detail.billingType === 'RECURRING'"> · {{ BILLING_CYCLE_LABEL[detail.billingCycle] }}</template></span>
              <span v-for="up in detailUsePlatforms" :key="up.name" class="use-platform-chip">
                <DictIconBadge :icon="up.icon" :name="up.name" kind="use-platform" size="xs" />
                <span>{{ up.name }}</span>
              </span>
            </p>
          </div>
        </div>

        <div class="detail-grid">
          <div class="detail-left">
            <!-- 暗色核心状态卡片 -->
            <section class="dark-card hero-status">
              <div class="hero-chip-row">
                <span class="status-chip" :class="{ exhausted: detail.billingType === 'RECHARGE' && detail.status === 'EXHAUSTED' }">{{ heroChipText }}</span>
                <button
                  v-if="detail.billingType === 'RECHARGE'"
                  type="button"
                  class="edit-balance-chip"
                  @click="openBalanceModal"
                >
                  ✎ 修改余额
                </button>
              </div>
              <span v-if="detail.billingType === 'ONE_TIME'" class="hero-inline-label hero-main-label">总支出</span>
              <span v-else-if="detail.billingType === 'RECHARGE'" class="hero-inline-label hero-main-label">当前余额</span>
              <strong
                class="hero-main"
                :class="{ zero: detail.billingType === 'RECHARGE' && rechargeBalance <= 0 }"
              >{{ heroMainValue }}</strong>
              <span v-if="detail.billingType === 'RECHARGE' && rechargeBalanceFxHint" class="hero-fx-sub">
                {{ rechargeBalanceFxHint }}
              </span>
              <span v-else-if="detail.billingType === 'ONE_TIME' && oneTimeForeignHint" class="hero-fx-sub">
                {{ oneTimeForeignHint }}
              </span>
              <template v-if="detail.billingType === 'RECURRING'">
                <div class="hero-metrics-grid">
                  <div>
                    <span class="hero-metric-label">累计支出</span>
                    <span class="hero-metric-spend">{{ money(detail.totalSpendCny) }}</span>
                  </div>
                  <div class="hero-metric-divider">
                    <span class="hero-metric-label">累计订阅</span>
                    <span class="hero-metric-months">
                      {{ subscribedMonths != null ? subscribedMonths : '—' }}<small v-if="subscribedMonths != null">个月</small>
                    </span>
                  </div>
                </div>
                <p class="hero-sub-line">{{ heroSubLine }}</p>
              </template>
              <template v-else-if="detail.billingType === 'PERMANENT'">
                <div class="hero-spend-inline">
                  <span class="hero-inline-label">累计支出</span>
                  <span class="hero-inline-val">{{ money(detail.totalSpendCny) }}</span>
                </div>
                <div class="hero-sep" />
                <div class="hero-kv-line">
                  <span>首次购入</span>
                  <strong>{{ detail.firstPurchaseDate || '未记录' }}</strong>
                </div>
              </template>
              <template v-else-if="detail.billingType === 'RECHARGE'">
                <div class="hero-metrics-grid">
                  <div>
                    <span class="hero-metric-label">累计充值</span>
                    <span class="hero-metric-spend">{{ money(detail.totalSpendCny) }}</span>
                    <span class="hero-metric-sub">{{ rechargeTotalSubText }}</span>
                  </div>
                  <div class="hero-metric-divider">
                    <span class="hero-metric-label">参考月均</span>
                    <span class="hero-metric-months">{{ oneTimeMonthlyText }}</span>
                    <span class="hero-metric-sub">
                      {{ detail.oneTimeStats?.avgExhaustDays != null ? `平均 ${detail.oneTimeStats.avgExhaustDays} 天/笔` : '待用完回溯' }}
                    </span>
                  </div>
                </div>
                <div class="hero-sep" />
                <div class="hero-kv-line">
                  <span>消耗进度</span>
                  <strong>已用完 {{ detail.oneTimeStats?.exhaustedCount || 0 }} / {{ detail.oneTimeStats?.quotaCount || 0 }} 笔</strong>
                </div>
              </template>
              <template v-else>
                <div class="hero-sep" />
                <div class="hero-kv-line">
                  <span>购入日期</span>
                  <strong>{{ detail.firstPurchaseDate || '未记录' }}</strong>
                </div>
                <div v-if="detail.recordCount > 1" class="hero-kv-line" style="margin-top: 6px">
                  <span>购买记录</span>
                  <strong>{{ detail.recordCount }} 笔</strong>
                </div>
              </template>
              <p v-if="heroHint" class="hero-hint">{{ heroHint }}</p>
            </section>

            <!-- 档案信息卡片 -->
            <section class="card info-card">
              <h2>档案信息</h2>
              <div class="kv"><span>当前状态</span><strong>{{ STATUS_LABEL[detail.status] }}</strong></div>
              <div v-if="detail.billingType === 'RECURRING'" class="kv"><span>续费意向</span><strong>{{ INTENT_LABEL[detail.renewalIntent] }}</strong></div>
              <div v-if="detail.billingType === 'RECURRING' && detail.manualStatus !== 'STOPPED'" class="kv">
                <span>自动续费</span>
                <span class="kv-copy">
                  <span v-if="unactivatedCount > 0 && detail.renewalIntent !== 'AUTO_RENEW'" class="mutex-hint">待启用流水互斥</span>
                  <el-switch
                    :model-value="detail.renewalIntent === 'AUTO_RENEW'"
                    :disabled="unactivatedCount > 0 && detail.renewalIntent !== 'AUTO_RENEW'"
                    inline-prompt
                    active-text="开"
                    inactive-text="关"
                    @change="toggleAutoRenew"
                  />
                </span>
              </div>
              <div v-if="detail.seatLimit" class="kv"><span>设备 / 席位限制</span><strong>{{ detail.seatLimit }}</strong></div>
              <div v-if="detail.billingType === 'RECURRING'" class="kv"><span>提醒阈值</span><strong>{{ detail.remindEnabled ? `${detail.effectiveRemindDays} 天` : '已静音' }}</strong></div>
              <div v-if="detail.loginAccount" class="kv">
                <span>登录账号</span>
                <span class="kv-copy">
                  <strong>{{ detail.loginAccount }}</strong>
                  <button type="button" class="copy-chip" @click="copyText(detail.loginAccount, '登录账号')">复制</button>
                </span>
              </div>
              <div v-if="detail.loginEmail" class="kv">
                <span>绑定邮箱</span>
                <span class="kv-copy">
                  <strong>{{ detail.loginEmail }}</strong>
                  <button type="button" class="copy-chip" @click="copyText(detail.loginEmail, '绑定邮箱')">复制</button>
                </span>
              </div>
              <div v-if="detail.loginPhone" class="kv">
                <span>绑定手机</span>
                <span class="kv-copy">
                  <strong>{{ detail.loginPhone }}</strong>
                  <button type="button" class="copy-chip" @click="copyText(detail.loginPhone, '绑定手机')">复制</button>
                </span>
              </div>
              <div v-if="detail.quickLoginProviders?.length" class="kv">
                <span>快捷登录</span>
                <span class="quick-badges">
                  <span v-for="code in detail.quickLoginProviders" :key="code" class="quick-badge">
                    <DictIconBadge :icon="quickProviderIcon(code)" :name="quickProviderName(code)" kind="quick-login" size="xs" />
                    {{ code === 'OTHER' && detail.quickLoginOther ? detail.quickLoginOther : quickProviderName(code) }}
                  </span>
                </span>
              </div>
              <div v-if="!hasStructuredLogin && detail.accountHint" class="kv"><span>账号提示</span><strong>{{ detail.accountHint }}</strong></div>
              <div v-if="detail.websiteUrl" class="kv">
                <span>官网</span>
                <a :href="detail.websiteUrl" target="_blank" rel="noopener noreferrer" class="ext-link">打开链接 ↗</a>
              </div>
              <div v-if="detail.externalNoteUrl" class="kv">
                <span>外部笔记</span>
                <a :href="detail.externalNoteUrl" target="_blank" rel="noopener noreferrer" class="ext-link">查看笔记 ↗</a>
              </div>
              <p v-if="detail.description" class="desc-text">{{ detail.description }}</p>
            </section>

            <!-- 激活码安全模块（详情不解密，点击 POST 揭示） -->
            <section v-if="detail.hasLicenseKey" class="card license-card">
              <h2>授权激活码</h2>
              <div class="license-box">
                <span class="mono key-text">{{ revealedKey !== null ? revealedKey : (detail.licenseKeyMasked || '********') }}</span>
                <button type="button" class="mini-dark-btn" :disabled="revealing" @click="handleReveal">
                  {{ revealing ? '读取中…' : (revealedKey !== null ? '复制 / 隐藏' : '揭示 / 复制') }}
                </button>
              </div>
              <p class="license-note">AES-256-GCM 密文存储；离开页面或切到后台自动清理明文。</p>
            </section>
          </div>

          <div class="detail-right">
            <section class="card records-card">
              <div class="card-head record-card-head">
                <h2>{{ detail.billingType === 'RECHARGE' ? '充值流水' : '购买流水' }}（{{ detail.recordCount }} 笔）</h2>
                <span v-if="unactivatedCount > 0" class="pending-pill">
                  {{ unactivatedCount }} 笔待启用，暂未顺延到期日
                </span>
                <span v-else-if="detail.billingType === 'RECHARGE'" class="summary-pill">
                  {{ detail.oneTimeStats?.activeQuotaCount || 0 }} 笔进行中 · {{ detail.oneTimeStats?.exhaustedCount || 0 }} 笔已用完
                </span>
              </div>

              <div v-if="detail.records.length" class="record-list">
                <article v-for="r in detail.records" :key="r.id" class="record-item" :class="{ unactivated: r.isEnabled === false }">
                  <div class="rec-main">
                    <div class="rec-title">
                      <strong>{{ RECORD_TYPE_LABEL[r.recordType] }}</strong>
                      <span v-if="r.planName">· {{ r.planName }}</span>
                      <span v-if="detail.billingType === 'RECURRING' && r.isEnabled === false" class="quota-tag pending">
                        待启用
                      </span>
                      <span v-if="detail.billingType === 'RECHARGE' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP')" class="quota-tag" :class="{ done: Boolean(r.exhaustedDate) }">
                        {{ r.exhaustedDate ? '已用完' : '进行中' }}
                      </span>
                    </div>
                    <div class="rec-meta">
                      <span>{{ detail.billingType === 'RECHARGE' ? '充值' : '购入' }} {{ r.purchaseDate || '无日期' }}</span>
                      <span v-if="r.isEnabled !== false && r.activatedDate && r.activatedDate !== r.purchaseDate">
                        启用 {{ r.activatedDate }}
                      </span>
                      <span v-if="r.platformName" class="rec-platform">
                        <DictIconBadge :icon="platformIcon(r.platformId, r.platformName)" :name="r.platformName" kind="platform" size="xs" />
                        <span>{{ r.platformName }}</span>
                      </span>
                    </div>
                    <div v-if="r.isEnabled === false" class="rec-period">
                      待启用 · 预估时长 {{ r.periodDays || 30 }} 天（启用后按启用日顺延）
                    </div>
                    <div v-else-if="r.periodStart || r.periodEnd" class="rec-period">
                      周期 {{ r.periodStart || '—' }} ~ {{ r.periodEnd || '—' }}
                    </div>
                    <div v-if="detail.billingType === 'RECHARGE' && r.exhaustedDate" class="rec-period">
                      用完 {{ r.exhaustedDate }}
                    </div>
                    <div v-if="detail.billingType === 'RECHARGE' && r.durationDays != null" class="rec-calc">
                      {{ r.isOngoing ? '进行中' : '持续' }} {{ r.durationDays }} 天
                      <template v-if="r.avgDailySpendCny != null"> · ¥{{ r.avgDailySpendCny.toFixed(2) }}/天 · ¥{{ r.avgMonthlySpendCny?.toFixed(2) }}/月{{ r.isOngoing ? '（估算）' : '' }}</template>
                    </div>
                    <div v-if="r.currency !== 'CNY'" class="rec-fx">
                      原币 {{ r.originalAmount ?? '—' }} {{ r.currency }}
                      <template v-if="r.exchangeRate"> × {{ formatFxRate(r.exchangeRate) }}</template>
                      <template v-else-if="r.amountCny == null">（待补汇率/折算）</template>
                    </div>
                    <div v-if="r.orderNo || r.purchaseUrl" class="rec-extra">
                      <span v-if="r.orderNo">订单号 {{ r.orderNo }}</span>
                      <a
                        v-if="r.purchaseUrl"
                        :href="r.purchaseUrl"
                        target="_blank"
                        rel="noopener noreferrer"
                        class="ext-link"
                      >
                        购买链接 ↗
                      </a>
                    </div>
                  </div>
                  <div class="rec-side">
                    <strong>{{ r.amountCny != null ? money(r.amountCny) : (r.originalAmount != null ? `${r.originalAmount} ${r.currency}` : '缺价') }}</strong>
                    <span v-if="r.currency !== 'CNY' && r.originalAmount != null && r.amountCny != null" class="rec-side-fx">
                      {{ r.originalAmount }} {{ r.currency }}
                    </span>
                    <div class="rec-actions">
                      <button
                        v-if="detail.billingType === 'RECHARGE' && (r.recordType === 'INITIAL' || r.recordType === 'TOPUP') && !r.exhaustedDate"
                        type="button"
                        class="text-button"
                        @click="openExhaust(r.id)"
                      >
                        标记用完
                      </button>
                      <button
                        v-if="detail.billingType === 'RECHARGE' && r.exhaustedDate"
                        type="button"
                        class="text-button"
                        @click="undoExhaust(r.id)"
                      >
                        撤销用完
                      </button>
                      <button
                        v-if="detail.billingType === 'RECURRING' && r.isEnabled === false"
                        type="button"
                        class="text-button activate-btn"
                        @click="openActivate(r)"
                      >
                        启用
                      </button>
                      <button type="button" class="text-button" @click="openEditRecord(r)">编辑</button>
                      <button type="button" class="text-button danger" @click="removeRecord(r.id)">删除</button>
                    </div>
                  </div>
                </article>
              </div>
              <div v-else class="empty-records">暂无流水记录</div>
            </section>
          </div>
        </div>

        <MembershipEditorDrawer
          v-model:open="drawerOpen"
          :detail="detail"
          :categories="categories"
          :platforms="platforms"
          @saved="load"
        />
        <MembershipRecordModal
          v-model:open="recordModalOpen"
          :membership="detail"
          :platforms="platforms"
          :record="editingRecord"
          @saved="load"
        />
        <MembershipExhaustModal
          v-model:open="exhaustModalOpen"
          :membership="detail"
          :fixed-record-id="exhaustRecordId"
          @saved="load"
        />

        <!-- 启用待生效流水弹窗 -->
        <el-dialog v-model="activateModalOpen" title="启用囤货流水" width="420px" class="dl-dialog">
          <el-form label-position="top" class="dialog-form">
            <el-form-item label="启用日期" required>
              <el-date-picker
                v-model="activateDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
              />
            </el-form-item>
            <p v-if="activatePreview" class="activate-preview">
              将从 <strong>{{ activatePreview.start }}</strong> 起生效至 <strong>{{ activatePreview.end }}</strong>（含当日），启用后不可改回未启用。
            </p>
          </el-form>
          <template #footer>
            <button type="button" class="dl-btn-cancel" @click="activateModalOpen = false">取消</button>
            <button type="button" class="dl-btn-save" :disabled="activating" @click="confirmActivate">
              {{ activating ? '启用中…' : '确认启用' }}
            </button>
          </template>
        </el-dialog>

        <!-- 修改充值余额弹窗 -->
        <el-dialog v-model="balanceModalOpen" :title="`修改余额 · ${detail.name}`" width="440px" class="dl-dialog">
          <el-form label-position="top" class="dialog-form">
            <el-form-item label="当前剩余余额（人民币 CNY，最低 0）" required>
              <el-input-number
                v-model="balanceDraft"
                :min="0"
                :precision="2"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
              <p v-if="balanceDraftFxHint" class="fx-draft-hint">{{ balanceDraftFxHint }}</p>
            </el-form-item>
            <div class="balance-quick-row">
              <button type="button" class="balance-quick-chip" @click="balanceDraft = 0">清零 ¥0.00</button>
              <button type="button" class="balance-quick-chip" @click="balanceDraft = Math.max(0, Number((balanceDraft - 10).toFixed(2)))">- ¥10</button>
              <button type="button" class="balance-quick-chip" @click="balanceDraft = Math.max(0, Number((balanceDraft - 20).toFixed(2)))">- ¥20</button>
              <button type="button" class="balance-quick-chip" @click="balanceDraft = Math.max(0, Number(detail.totalSpendCny || 0))">重置为累计充值</button>
            </div>
            <div v-if="balanceDraft === 0 && (detail.oneTimeStats?.activeQuotaCount || 0) > 0" class="zero-exhaust-box">
              <el-checkbox v-model="exhaustOnZero">
                余额归零，顺便将当前 {{ detail.oneTimeStats?.activeQuotaCount }} 笔进行中充值标记为今日用完
              </el-checkbox>
            </div>
          </el-form>
          <template #footer>
            <button type="button" class="dl-btn-cancel" @click="balanceModalOpen = false">取消</button>
            <button type="button" class="dl-btn-save" :disabled="savingBalance" @click="confirmBalance">
              {{ savingBalance ? '保存中…' : '保存余额' }}
            </button>
          </template>
        </el-dialog>
      </template>
    </AsyncState>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import AsyncState from '@/components/AsyncState.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import MembershipEditorDrawer from '@/components/MembershipEditorDrawer.vue'
import MembershipRecordModal from '@/components/MembershipRecordModal.vue'
import MembershipExhaustModal from '@/components/MembershipExhaustModal.vue'
import {
  activateMembershipRecord,
  deleteMembership,
  deleteMembershipRecord,
  exhaustMembershipRecord,
  fetchMembershipCategories,
  fetchMembershipDetail,
  fetchMembershipQuickLogins,
  fetchMembershipUsePlatforms,
  revealMembershipLicenseKey,
  updateMembershipBalance,
  updateMembershipIntent,
} from '@/api/memberships'
import { fetchPlatforms } from '@/api/settings'
import { addDaysLocal, formatLocalDate, todayLocalIso } from '@/utils/date'
import {
  BILLING_CYCLE_LABEL,
  BILLING_TYPE_LABEL,
  INTENT_LABEL,
  QUICK_PROVIDER_LABEL,
  QUICK_PROVIDER_OPTIONS,
  RECORD_TYPE_LABEL,
  STATUS_LABEL,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipQuickLogin,
  type MembershipQuickProvider,
  type MembershipRecordItem,
  type MembershipUsePlatform,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

const route = useRoute()
const router = useRouter()
const id = computed(() => Number(route.params.id))

const loading = ref(true)
const error = ref('')
const detail = ref<MembershipDetail>()
const categories = ref<MembershipCategory[]>([])
const platforms = ref<PlatformItem[]>([])
const usePlatformDict = ref<MembershipUsePlatform[]>([])
const quickLoginDict = ref<MembershipQuickLogin[]>([])

const drawerOpen = ref(false)
const recordModalOpen = ref(false)
const editingRecord = ref<MembershipRecordItem | null>(null)
const exhaustModalOpen = ref(false)

function openNewRecord() {
  editingRecord.value = null
  recordModalOpen.value = true
}

function openEditRecord(r: MembershipRecordItem) {
  editingRecord.value = r
  recordModalOpen.value = true
}
const exhaustRecordId = ref<number | null>(null)
const activateModalOpen = ref(false)
const activating = ref(false)
const activatingRecord = ref<MembershipRecordItem | null>(null)
const activateDate = ref(todayLocalIso())
const handledRenewQuery = ref(false)
const balanceModalOpen = ref(false)
const balanceDraft = ref(0)
const exhaustOnZero = ref(false)
const savingBalance = ref(false)

const unactivatedCount = computed(() =>
  (detail.value?.records || []).filter(r => r.isEnabled === false).length,
)

function addDurationIso(startIso: string, cycle: string | null | undefined, days: number | null | undefined) {
  const d = new Date(`${startIso}T00:00:00`)
  if (cycle === 'YEARLY') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setFullYear(d.getFullYear() + 1)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  } else if (cycle === 'QUARTERLY') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setMonth(d.getMonth() + 3)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  } else if (cycle === 'MONTHLY') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setMonth(d.getMonth() + 1)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  } else {
    d.setDate(d.getDate() + Math.max(1, days || 30) - 1)
  }
  return formatLocalDate(d)
}

const formatFxRate = (rate: number) => Number(Number(rate).toFixed(6)).toString()

const activatePreview = computed(() => {
  const r = activatingRecord.value
  const d = detail.value
  if (!r || !d || !activateDate.value) return null
  const start = d.currentExpireDate && d.currentExpireDate >= activateDate.value
    ? addDaysLocal(d.currentExpireDate, 1)
    : activateDate.value
  const end = addDurationIso(start, r.billingCycleSnapshot || d.billingCycle, r.periodDays)
  return { start, end }
})

function openActivate(r: MembershipRecordItem) {
  activatingRecord.value = r
  activateDate.value = todayLocalIso()
  activateModalOpen.value = true
}

async function confirmActivate() {
  if (!detail.value || !activatingRecord.value || !activateDate.value) return
  activating.value = true
  try {
    await activateMembershipRecord(detail.value.id, activatingRecord.value.id, {
      activatedDate: activateDate.value,
      periodDays: activatingRecord.value.periodDays ?? null,
      billingCycleSnapshot: activatingRecord.value.billingCycleSnapshot ?? null,
      periodEnd: null,
    })
    activateModalOpen.value = false
    ElMessage.success('已启用并顺延最后有效期')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    activating.value = false
  }
}

const revealedKey = ref<string | null>(null)
const revealing = ref(false)

const money = (v = 0) => `¥ ${Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

function platformIcon(platformId?: number | null, platformName?: string | null) {
  const byId = platformId != null ? platforms.value.find(p => p.id === platformId) : undefined
  if (byId?.icon) return byId.icon
  const byName = platformName ? platforms.value.find(p => p.name === platformName) : undefined
  return byName?.icon || null
}

const detailUsePlatforms = computed(() => {
  const raw = detail.value?.usePlatform || ''
  const names = Array.from(new Set(raw.split(/[,，/]+/).map(s => s.trim()).filter(Boolean)))
  return names.map(name => {
    const matched = usePlatformDict.value.find(p => p.name.toLowerCase() === name.toLowerCase() || p.code.toLowerCase() === name.toLowerCase())
    return { name, icon: matched?.icon || null }
  })
})

const hasStructuredLogin = computed(() => {
  const d = detail.value
  return Boolean(d?.loginAccount || d?.loginEmail || d?.loginPhone || d?.quickLoginProviders?.length)
})

function quickProviderIcon(code: MembershipQuickProvider) {
  const fromDict = quickLoginDict.value.find(o => o.code === code)
  if (fromDict?.icon) return fromDict.icon
  return QUICK_PROVIDER_OPTIONS.find(o => o.value === code)?.icon || null
}

function quickProviderName(code: MembershipQuickProvider) {
  const fromDict = quickLoginDict.value.find(o => o.code === code)
  return fromDict?.name || QUICK_PROVIDER_LABEL[code] || code
}

async function copyText(val: string, label: string) {
  try {
    await navigator.clipboard.writeText(val)
    ElMessage.success(`已复制${label}`)
  } catch {
    ElMessage.info('请手动复制')
  }
}

const rechargeBalance = computed(() => Math.max(0, Number(detail.value?.remainingBalance ?? 0)))

const rechargeBalanceFxHint = computed(() => {
  const d = detail.value
  if (!d || d.billingType !== 'RECHARGE' || !d.balanceCurrency || d.balanceCurrency === 'CNY') return ''
  if (!d.balanceExchangeRate || d.balanceExchangeRate <= 0) return `原币种 ${d.balanceCurrency}`
  const orig = (rechargeBalance.value / d.balanceExchangeRate).toFixed(2)
  return `约 ${orig} ${d.balanceCurrency}（参考汇率 ${formatFxRate(d.balanceExchangeRate)}）`
})

const balanceDraftFxHint = computed(() => {
  const d = detail.value
  if (!d || !d.balanceCurrency || d.balanceCurrency === 'CNY' || !d.balanceExchangeRate || d.balanceExchangeRate <= 0) return ''
  const orig = (Math.max(0, Number(balanceDraft.value || 0)) / d.balanceExchangeRate).toFixed(2)
  return `约合 ${orig} ${d.balanceCurrency}（参考汇率 ${formatFxRate(d.balanceExchangeRate)}）`
})

const rechargeTotalSubText = computed(() => {
  const d = detail.value
  if (!d) return ''
  const base = `共 ${d.recordCount} 笔`
  if (d.balanceCurrency && d.balanceCurrency !== 'CNY') {
    const foreignSum = (d.records || [])
      .filter(r => r.currency === d.balanceCurrency && r.originalAmount != null)
      .reduce((acc, r) => acc + Number(r.originalAmount || 0), 0)
    if (foreignSum > 0) return `${base} · 原币 ${foreignSum.toFixed(2)} ${d.balanceCurrency}`
  }
  return base
})

const oneTimeForeignHint = computed(() => {
  const d = detail.value
  if (!d || d.billingType !== 'ONE_TIME') return ''
  const foreignRecs = (d.records || []).filter(r => r.currency && r.currency !== 'CNY' && r.originalAmount != null)
  if (!foreignRecs.length) return ''
  const grouped = new Map<string, number>()
  for (const r of foreignRecs) {
    grouped.set(r.currency, (grouped.get(r.currency) || 0) + Number(r.originalAmount || 0))
  }
  const parts = Array.from(grouped.entries()).map(([cur, amt]) => `${amt.toFixed(2)} ${cur}`)
  return `含外币原价 ${parts.join(' + ')}`
})

function openBalanceModal() {
  balanceDraft.value = rechargeBalance.value
  exhaustOnZero.value = false
  balanceModalOpen.value = true
}

async function confirmBalance() {
  if (!detail.value) return
  savingBalance.value = true
  try {
    const nextVal = Math.max(0, Number(balanceDraft.value || 0))
    await updateMembershipBalance(detail.value.id, nextVal, nextVal === 0 && exhaustOnZero.value)
    balanceModalOpen.value = false
    ElMessage.success('余额已更新')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    savingBalance.value = false
  }
}

const heroChipText = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (d.billingType === 'PERMANENT') return '买断 · 不参与周期提醒'
  if (d.billingType === 'ONE_TIME') return `单次 · ${STATUS_LABEL[d.status]}`
  if (d.billingType === 'RECHARGE') {
    return d.status === 'EXHAUSTED'
      ? '充值 · 已用完'
      : `充值 · ${d.oneTimeStats?.activeQuotaCount || 0} 笔进行中`
  }
  if (d.renewalIntent === 'AUTO_RENEW') return '周期会员 · 自动续费'
  return `周期会员 · ${STATUS_LABEL[d.status]}`
})

const heroMainValue = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (d.billingType === 'PERMANENT') return d.useMonths != null ? `已用 ${d.useMonths} 个月` : '永久有效'
  if (d.billingType === 'ONE_TIME') return money(d.totalSpendCny)
  if (d.billingType === 'RECHARGE') return money(rechargeBalance.value)
  if (!d.currentExpireDate || d.daysRemaining == null) return '未设到期日'
  return d.daysRemaining < 0 ? `逾期 ${Math.abs(d.daysRemaining)} 天` : `剩余 ${d.daysRemaining} 天`
})

const oneTimeMonthlyText = computed(() => {
  const w = detail.value?.oneTimeStats?.weightedMonthlySpendCny
  return w != null ? `¥ ${w.toFixed(2)}/月` : '—'
})

const subscribedMonths = computed(() => {
  const d = detail.value
  if (!d || d.billingType !== 'RECURRING') return null
  let totalDays = 0
  for (const r of d.records || []) {
    if (r.isEnabled === false) continue
    const countsForPeriod =
      r.recordType === 'INITIAL' ||
      r.recordType === 'RENEWAL' ||
      r.recordType === 'GIFT' ||
      (r.recordType === 'UPGRADE' && r.extendsPeriod)
    if (!countsForPeriod) continue
    if (r.periodDays && r.periodDays > 0) {
      totalDays += r.periodDays
    } else if (r.periodStart && r.periodEnd) {
      const s = new Date(`${r.periodStart}T00:00:00`)
      const e = new Date(`${r.periodEnd}T00:00:00`)
      if (!Number.isNaN(s.getTime()) && !Number.isNaN(e.getTime()) && e >= s) {
        totalDays += Math.round((e.getTime() - s.getTime()) / 86_400_000) + 1
      }
    }
  }
  if (totalDays <= 0) return null
  return Math.max(1, Math.round(totalDays / 30))
})

const heroSubLine = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (d.billingType === 'PERMANENT') return `首次购入：${d.firstPurchaseDate || '未记录'}`
  if (d.billingType === 'RECHARGE') {
    const avg = d.oneTimeStats?.avgExhaustDays
    return avg != null ? `已用完平均 ${avg} 天` : '按额度回溯统计'
  }
  return `最后有效日：${d.currentExpireDate || '未填写'}`
})

const heroHint = computed(() => {
  const d = detail.value
  if (!d) return ''
  if (d.billingType === 'PERMANENT' && d.longTermUntil) return `长效有效期备注至 ${d.longTermUntil}`
  if (d.billingType === 'RECHARGE') return '充值自动累加余额；标记用完自动扣减（最低 ¥0.00），全部用完自动切为「已用完」'
  if (d.billingType === 'ONE_TIME') return '单次消费仅统计总支出，不参与周期提醒与余额扣减'
  return ''
})

function clearRevealedKey() {
  revealedKey.value = null
}

function onVisibilityChange() {
  if (document.hidden) clearRevealedKey()
}

async function load() {
  loading.value = true
  error.value = ''
  clearRevealedKey()
  try {
    const [d, cats, plats, ups, qls] = await Promise.all([
      fetchMembershipDetail(id.value),
      fetchMembershipCategories().catch(() => []),
      fetchPlatforms().catch(() => []),
      fetchMembershipUsePlatforms().catch(() => []),
      fetchMembershipQuickLogins().catch(() => []),
    ])
    detail.value = d
    categories.value = cats
    platforms.value = plats
    usePlatformDict.value = ups
    quickLoginDict.value = qls
    if (!handledRenewQuery.value && route.query.action === 'renew') {
      handledRenewQuery.value = true
      openNewRecord()
      const nextQuery = { ...route.query }
      delete nextQuery.action
      router.replace({ path: route.path, query: nextQuery })
    }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

async function handleReveal() {
  if (!detail.value) return
  if (revealedKey.value !== null) {
    try {
      await navigator.clipboard.writeText(revealedKey.value)
      ElMessage.success('已复制激活码并隐藏')
    } catch {
      ElMessage.info('请手动复制激活码')
    }
    clearRevealedKey()
    return
  }
  revealing.value = true
  try {
    const res = await revealMembershipLicenseKey(detail.value.id)
    revealedKey.value = res.licenseKey || ''
    if (res.licenseKey) {
      navigator.clipboard?.writeText(res.licenseKey).catch(() => {})
      ElMessage.success('已揭示并复制，切离页面自动清除')
    }
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    revealing.value = false
  }
}

async function toggleAutoRenew(enabled: boolean | string | number) {
  if (!detail.value) return
  const next = enabled ? 'AUTO_RENEW' : 'PLANNED'
  try {
    await updateMembershipIntent(detail.value.id, next)
    ElMessage.success(enabled ? '已开启自动续费，到期将自动顺延并记录流水' : '已关闭自动续费')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

async function toggleIntent() {
  if (!detail.value) return
  const next = detail.value.renewalIntent === 'DO_NOT_RENEW' ? 'PLANNED' : 'DO_NOT_RENEW'
  try {
    await updateMembershipIntent(detail.value.id, next)
    ElMessage.success(next === 'DO_NOT_RENEW' ? '已设为到期不续（不再提醒）' : '已恢复计划续费')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

function openExhaust(recordId: number | null) {
  exhaustRecordId.value = recordId
  exhaustModalOpen.value = true
}

async function undoExhaust(recordId: number) {
  if (!detail.value) return
  try {
    await exhaustMembershipRecord(detail.value.id, recordId, null)
    ElMessage.success('已撤销用完标记')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

async function removeRecord(recordId: number) {
  if (!detail.value) return
  try {
    await dlConfirm({
      title: '删除消费流水',
      message: '确认删除这条消费记录？',
      detail: '删除后主档首次购入日、到期日与累计支出将自动重算，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    await deleteMembershipRecord(detail.value.id, recordId)
    ElMessage.success('记录已删除')
    await load()
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

async function removeMembership() {
  if (!detail.value) return
  try {
    await dlConfirm({
      title: '删除数字会员',
      message: `确认删除「${detail.value.name}」及其全部流水？`,
      detail: '删除后该会员及其关联购买、续费流水将被一并移除，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    await deleteMembership(detail.value.id)
    ElMessage.success('档案已删除')
    router.push('/memberships')
  } catch (e) {
    if (e !== 'cancel') ElMessage.error((e as Error).message)
  }
}

onMounted(() => {
  document.addEventListener('visibilitychange', onVisibilityChange)
  load()
})
onBeforeUnmount(() => {
  document.removeEventListener('visibilitychange', onVisibilityChange)
  clearRevealedKey()
})
</script>

<style scoped>
.detail-top { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 18px; flex-wrap: wrap; }
.detail-crumb { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; font-size: 13px; }
.back-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dfe3da;
  color: var(--dl-text);
  font-size: 12.5px;
  font-weight: 700;
  text-decoration: none;
  transition: border-color .15s, background .15s;
}
.back-pill:hover { border-color: var(--dl-black); background: #fafbf8; }
.crumb-sep { color: #a6aca2; font-weight: 600; }
.crumb-cat {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 11px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 600;
  text-decoration: none;
  transition: background .15s, color .15s;
}
.crumb-cat.crumb-link:hover { background: #dfe3da; color: var(--dl-text); }
.crumb-cat-dot { width: 8px; height: 8px; border-radius: 999px; flex: none; }
.crumb-name { font-weight: 800; color: var(--dl-text); font-size: 13px; }
.top-actions { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
.danger-solid-btn { background: #dc2626; color: #fff; border: 0; }
.danger-solid-btn:hover { background: #b91c1c; }
.detail-hero-head { display: flex; align-items: center; gap: 16px; margin-bottom: 20px; }
.detail-hero-head h1 { margin: 0; font-size: 28px; }
.detail-hero-head p { margin: 4px 0 0; font-size: 13px; }
.detail-meta-line { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.use-platform-chip { display: inline-flex; align-items: center; gap: 4px; padding: 2px 8px 2px 4px; border-radius: 999px; background: #fff; border: 1px solid #e2e6dd; color: var(--dl-text); font-size: 11.5px; font-weight: 600; }
.detail-grid { display: grid; grid-template-columns: 360px minmax(0, 1fr); gap: 20px; align-items: start; }
.detail-left { display: flex; flex-direction: column; gap: 16px; }
.hero-status { padding: 22px 24px; }
.hero-chip-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.status-chip { display: inline-flex; padding: 4px 12px; border-radius: 999px; background: var(--dl-lime); color: var(--dl-black); font-size: 11px; font-weight: 700; }
.status-chip.exhausted { background: rgba(255,255,255,.15); color: rgba(255,255,255,.86); }
.edit-balance-chip { border: 1px solid rgba(183,255,60,.45); background: rgba(183,255,60,.12); color: var(--dl-lime); border-radius: 999px; padding: 4px 11px; font-size: 11.5px; font-weight: 700; cursor: pointer; transition: background .15s; }
.edit-balance-chip:hover { background: rgba(183,255,60,.24); }
.hero-status .hero-main { display: block; margin-top: 12px; font-size: 32px; line-height: 1.15; font-weight: 800; color: var(--dl-lime); font-variant-numeric: tabular-nums; }
.hero-status .hero-main.zero { color: rgba(255,255,255,.45); }
.hero-fx-sub { display: block; margin-top: 4px; font-size: 12px; color: rgba(255,255,255,.62); font-variant-numeric: tabular-nums; }
.hero-metric-sub { display: block; margin-top: 2px; font-size: 10.5px; color: rgba(255,255,255,.52); font-variant-numeric: tabular-nums; }
.summary-pill { padding: 3px 10px; border-radius: 999px; background: var(--dl-bg); border: 1px solid #e4e7e0; color: var(--dl-text-secondary); font-size: 11.5px; font-weight: 600; }
.rec-side-fx { display: block; margin-top: 2px; font-size: 11px; color: var(--dl-muted); font-variant-numeric: tabular-nums; }
.fx-draft-hint { margin: 5px 0 0; font-size: 11.5px; color: var(--dl-muted); }
.balance-quick-row { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.balance-quick-chip { border: 1px solid #d5dacd; background: #fff; color: var(--dl-text-secondary); border-radius: 999px; padding: 4px 11px; font-size: 11.5px; font-weight: 600; cursor: pointer; }
.balance-quick-chip:hover { border-color: var(--dl-black); color: var(--dl-text); }
.zero-exhaust-box { padding: 9px 12px; border-radius: 12px; background: #fff7e6; border: 1px solid #f2d59b; }
.hero-metrics-grid { margin-top: 14px; padding: 12px 14px; border-radius: 14px; background: rgba(255,255,255,.07); border: 1px solid rgba(183,255,60,.22); display: grid; grid-template-columns: minmax(0, 1.35fr) minmax(0, .9fr); gap: 12px; align-items: center; }
.hero-metrics-grid.single { grid-template-columns: 1fr; }
.hero-metric-label { display: block; font-size: 11px; color: rgba(255,255,255,.62); margin-bottom: 3px; }
.hero-metric-spend { display: block; font-size: 20px; font-weight: 800; color: #fff; font-variant-numeric: tabular-nums; letter-spacing: -.01em; }
.hero-metric-divider { border-left: 1px solid rgba(255,255,255,.14); padding-left: 12px; }
.hero-metric-months { display: block; font-size: 18px; font-weight: 800; color: #e4ff9f; font-variant-numeric: tabular-nums; }
.hero-metric-months small { font-size: 12px; font-weight: 600; color: rgba(255,255,255,.7); margin-left: 2px; }
.hero-status .hero-sub-line { margin: 12px 0 0; font-size: 12.5px; color: rgba(255,255,255,.84); font-variant-numeric: tabular-nums; }
.hero-spend-inline { margin-top: 10px; display: flex; align-items: baseline; gap: 8px; }
.hero-inline-label { font-size: 12px; color: rgba(255,255,255,.65); }
.hero-status .hero-main-label { display: block; margin-top: 12px; }
.hero-status .hero-main-label + .hero-main { margin-top: 2px; }
.hero-inline-val { font-size: 21px; font-weight: 800; color: #fff; font-variant-numeric: tabular-nums; }
.hero-sep { height: 1px; background: rgba(255,255,255,.12); margin: 12px 0 10px; }
.hero-kv-line { display: flex; justify-content: space-between; align-items: center; gap: 10px; font-size: 12.5px; color: rgba(255,255,255,.84); }
.hero-kv-line strong { color: #fff; font-weight: 600; font-variant-numeric: tabular-nums; }
.hero-status p.hero-hint { margin: 6px 0 0; font-size: 11px; color: rgba(255,255,255,.55); }
.info-card, .license-card, .records-card { padding: 22px 24px; }
.info-card h2, .license-card h2, .card-head h2 { margin: 0 0 14px; font-size: 15.5px; }
.kv { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 7px 0; font-size: 13px; border-bottom: 1px solid #f2f4ef; }
.kv:last-of-type { border-bottom: 0; }
.kv span { color: var(--dl-muted); }
.kv-copy { display: inline-flex; align-items: center; gap: 6px; min-width: 0; }
.kv-copy strong { color: var(--dl-text); word-break: break-all; }
.copy-chip { border: 1px solid #dfe3da; background: #fff; color: var(--dl-text-secondary); border-radius: 999px; padding: 1px 8px; font-size: 11px; font-weight: 600; cursor: pointer; flex: none; }
.copy-chip:hover { border-color: var(--dl-black); color: var(--dl-text); }
.quick-badges { display: inline-flex; flex-wrap: wrap; justify-content: flex-end; gap: 6px; }
.quick-badge { display: inline-flex; align-items: center; gap: 5px; padding: 2px 9px 2px 4px; border-radius: 999px; background: var(--dl-bg); border: 1px solid #e1e5dc; font-size: 11.5px; font-weight: 600; color: var(--dl-text); }
.quick-dot { width: 7px; height: 7px; border-radius: 999px; flex: none; }
.ext-link { color: #2563eb; text-decoration: none; font-weight: 600; }
.desc-text { margin: 12px 0 0; font-size: 12.5px; color: var(--dl-text-secondary); line-height: 1.5; }
.license-box { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 10px 14px; border-radius: 12px; background: var(--dl-bg); }
.key-text { font-size: 15px; font-weight: 700; word-break: break-all; }
.mini-dark-btn { border: 0; border-radius: 999px; padding: 6px 12px; background: var(--dl-black); color: #fff; font-size: 11.5px; font-weight: 600; cursor: pointer; white-space: nowrap; }
.license-note { margin: 10px 0 0; font-size: 11px; color: var(--dl-muted); }
.ops-card { padding: 14px 18px; display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.ops-tip { font-size: 11.5px; color: var(--dl-muted); }
.inline-kv-select { width: 124px; }
.derived-pill { padding: 2px 7px; border-radius: 999px; background: #fff3d9; color: #a6670b; font-size: 11px; font-weight: 600; }
.record-list { display: flex; flex-direction: column; gap: 12px; }
.record-item { display: flex; justify-content: space-between; gap: 16px; padding: 16px; border-radius: 16px; background: #fafbf8; border: 1px solid #ecefe8; }
.rec-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 13.5px; }
.rec-meta, .rec-period, .rec-calc, .rec-fx, .rec-extra { margin-top: 5px; font-size: 12px; color: var(--dl-muted); }
.rec-extra { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.rec-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.rec-platform { display: inline-flex; align-items: center; gap: 5px; padding: 2px 8px 2px 3px; border-radius: 999px; background: #fff; border: 1px solid #e4e7e0; color: var(--dl-text-secondary); font-size: 11.5px; font-weight: 600; }
.rec-calc { color: var(--dl-text-secondary); }
.quota-tag { padding: 2px 8px; border-radius: 999px; font-size: 10.5px; font-weight: 700; background: #dcfaec; color: #177a49; }
.quota-tag.done { background: var(--dl-bg-alt); color: var(--dl-muted); }
.quota-tag.pending { background: #fff3d9; color: #a6670b; }
.record-card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.pending-pill { padding: 3px 10px; border-radius: 999px; background: #fff3d9; color: #a6670b; font-size: 11.5px; font-weight: 600; }
.record-item.unactivated { background: #fffdf5; border-style: dashed; border-color: #e8cf8a; }
.mutex-hint { font-size: 11px; color: #a6670b; }
.activate-btn { color: #16a34a; font-weight: 700; }
.activate-preview { margin: 8px 0 0; font-size: 12.5px; color: var(--dl-text-secondary); line-height: 1.5; }
.activate-preview strong { color: var(--dl-text); font-family: var(--dl-font-mono); }
.rec-side { text-align: right; flex: none; }
.rec-side strong { font-size: 16px; }
.rec-actions { display: flex; justify-content: flex-end; gap: 6px; margin-top: 6px; }
.empty-records { padding: 36px 0; text-align: center; color: var(--dl-muted); font-size: 13px; }
@media (max-width: 980px) { .detail-grid { grid-template-columns: 1fr; } }
</style>
