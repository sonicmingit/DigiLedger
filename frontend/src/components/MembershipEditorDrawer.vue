<template>
  <el-drawer
    :model-value="open"
    :title="isEdit ? `编辑会员 · ${form.name || ''}` : '新增数字会员'"
    size="560px"
    class="asset-editor-drawer"
    destroy-on-close
    @update:model-value="(val: boolean) => emit('update:open', val)"
  >
    <el-form label-position="top" class="dl-form">
      <div class="dl-modal-card">
        <div class="type-switch">
          <button
            v-for="opt in billingTypeOptions"
            :key="opt.value"
            type="button"
            :class="{ active: form.billingType === opt.value }"
            @click="switchBillingType(opt.value)"
          >
            {{ opt.label }}
          </button>
        </div>
        <p v-if="isEdit && detail && form.billingType !== detail.billingType" class="type-change-hint">
          保存后将切换类型并自动重算到期日与状态，历史消费流水会完整保留。
        </p>

        <div class="form-grid" style="margin-top: 14px">
          <el-form-item label="会员 / 软件名称" required>
            <el-input v-model.trim="form.name" maxlength="200" placeholder="如 GPT Plus、DeepSeek API、Quicker" />
          </el-form-item>
          <el-form-item label="分类">
            <el-select v-model="form.categoryId" clearable placeholder="选择分类">
              <template v-if="selectedCategory" #prefix>
                <i class="cat-dot" :style="{ background: selectedCategory.color || '#6B7280' }" />
              </template>
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id">
                <span class="dl-cat-option">
                  <i class="cat-dot" :style="{ background: c.color || '#6B7280' }" />
                  <span>{{ c.name }}</span>
                </span>
              </el-option>
            </el-select>
          </el-form-item>
        </div>

        <div v-if="form.billingType === 'RECURRING'" class="form-grid">
          <el-form-item label="计费周期" required>
            <el-select v-model="form.billingCycle">
              <el-option label="月付" value="MONTHLY" />
              <el-option label="季付" value="QUARTERLY" />
              <el-option label="年付" value="YEARLY" />
              <el-option label="自定义天数" value="CUSTOM" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.billingCycle === 'CUSTOM'" label="自定义周期天数" required>
            <el-input-number v-model="form.cycleDays" :min="1" :max="3650" controls-position="right" style="width: 100%" />
          </el-form-item>
          <el-form-item v-else label="续费意向">
            <el-select v-model="form.renewalIntent" style="width: 100%">
              <el-option label="计划续费" value="PLANNED" />
              <el-option
                label="自动续费"
                value="AUTO_RENEW"
                :disabled="autoRenewBlocked && form.renewalIntent !== 'AUTO_RENEW'"
              />
              <el-option label="到期不续" value="DO_NOT_RENEW" />
              <el-option label="已停订" value="STOPPED" />
            </el-select>
            <p v-if="autoRenewBlocked" class="field-warn-hint">存在未启用流水，暂不可开启自动续费</p>
          </el-form-item>
        </div>

        <div v-if="form.billingType === 'RECURRING' && form.billingCycle === 'CUSTOM'" class="form-grid">
          <el-form-item label="续费意向">
            <el-select v-model="form.renewalIntent" style="width: 100%">
              <el-option label="计划续费" value="PLANNED" />
              <el-option
                label="自动续费"
                value="AUTO_RENEW"
                :disabled="autoRenewBlocked && form.renewalIntent !== 'AUTO_RENEW'"
              />
              <el-option label="到期不续" value="DO_NOT_RENEW" />
              <el-option label="已停订" value="STOPPED" />
            </el-select>
            <p v-if="autoRenewBlocked" class="field-warn-hint">存在未启用流水，暂不可开启自动续费</p>
          </el-form-item>
          <div />
        </div>

        <div v-if="isEdit" class="form-grid">
          <el-form-item label="使用状态">
            <el-select v-model="statusChoice" style="width: 100%">
              <el-option :label="activeStatusOptionLabel" value="ACTIVE" />
              <el-option label="已停用" value="STOPPED" />
              <el-option v-if="form.billingType === 'PERMANENT'" label="丢失" value="LOST" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.billingType === 'RECURRING'" label="最后有效期">
            <el-date-picker
              v-model="form.currentExpireDate"
              type="date"
              value-format="YYYY-MM-DD"
              clearable
              placeholder="手动指定或清空"
              style="width: 100%"
            />
          </el-form-item>
          <div v-else />
        </div>

        <div class="form-grid">
          <el-form-item label="使用平台">
            <el-select
              v-model="selectedUsePlatforms"
              multiple
              filterable
              allow-create
              default-first-option
              clearable
              collapse-tags
              collapse-tags-tooltip
              placeholder="选择使用平台"
              style="width: 100%"
            >
              <el-option
                v-for="up in usePlatformOptions"
                :key="up.name"
                :label="up.name"
                :value="up.name"
              >
                <span class="dl-icon-option">
                  <DictIconBadge :icon="up.icon" :name="up.name" kind="use-platform" size="xs" />
                  <span>{{ up.name }}</span>
                </span>
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="设备 / 席位限制">
            <el-input v-model.trim="form.seatLimit" maxlength="100" placeholder="如 1 / 3 台 / 无" />
          </el-form-item>
        </div>

        <div v-if="form.billingType === 'PERMANENT'" class="form-grid">
          <el-form-item label="长效有效期备注">
            <el-date-picker v-model="form.longTermUntil" type="date" value-format="YYYY-MM-DD" placeholder="如 2035-01-01" style="width: 100%" />
          </el-form-item>
          <div />
        </div>

        <div v-if="form.billingType === 'RECHARGE'" class="form-grid">
          <el-form-item label="当前剩余余额（CNY，最低 0）">
            <el-input-number
              v-model="form.remainingBalance"
              :min="0"
              :precision="2"
              controls-position="right"
              :placeholder="isEdit ? '0.00' : '留空自动按首笔充值金额'"
              style="width: 100%"
            />
          </el-form-item>
          <div />
        </div>

        <div v-if="form.billingType === 'RECURRING'" class="form-grid">
          <el-form-item label="到期提醒开关">
            <el-switch v-model="form.remindEnabled" active-text="开启提醒" inactive-text="静音" />
          </el-form-item>
          <el-form-item label="单独提醒天数">
            <el-input-number v-model="form.remindDays" :min="1" :max="365" placeholder="跟随全局" controls-position="right" style="width: 100%" />
          </el-form-item>
        </div>
      </div>

      <div class="dl-modal-card" style="margin-top: 14px">
        <div class="section-heading" style="margin-bottom: 10px">
          <div>
            <strong>软件图标</strong>
            <span>常用软件预设或自定义上传</span>
          </div>
        </div>
        <DictIconPicker
          v-model="form.icon"
          kind="membership"
          :name="form.name"
          :session-key="sessionKey"
          compact
        />
      </div>

      <div class="dl-modal-card" style="margin-top: 14px">
        <div class="section-heading" style="margin-bottom: 10px">
          <div>
            <strong>登录方式与授权</strong>
            <span>可同时勾选多项；请勿填写登录密码</span>
          </div>
          <RouterLink to="/settings?tab=membership" class="preset-manage-link">维护常用登录</RouterLink>
        </div>

        <div class="login-mode-chips" role="group" aria-label="登录方式多选">
          <button type="button" :class="{ active: useAccount }" @click="toggleMode('account')">账号</button>
          <button type="button" :class="{ active: useEmail }" @click="toggleMode('email')">邮箱</button>
          <button type="button" :class="{ active: usePhone }" @click="toggleMode('phone')">手机</button>
          <button type="button" :class="{ active: useQuick }" @click="toggleMode('quick')">快捷登录</button>
        </div>

        <div v-if="useAccount" class="login-field-block">
          <el-form-item label="登录账号">
            <el-select
              v-model="form.loginAccount"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="选择常用账号或直接输入"
              style="width: 100%"
            >
              <el-option
                v-for="p in accountPresets"
                :key="p.id"
                :label="p.label ? `${p.label} · ${p.value}` : p.value"
                :value="p.value"
              />
            </el-select>
          </el-form-item>
        </div>

        <div v-if="useEmail" class="login-field-block">
          <el-form-item label="绑定邮箱">
            <el-select
              v-model="form.loginEmail"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="选择常用邮箱或直接输入"
              style="width: 100%"
            >
              <el-option
                v-for="p in emailPresets"
                :key="p.id"
                :label="p.label ? `${p.label} · ${p.value}` : p.value"
                :value="p.value"
              />
            </el-select>
          </el-form-item>
        </div>

        <div v-if="usePhone" class="login-field-block">
          <el-form-item label="绑定手机">
            <el-select
              v-model="form.loginPhone"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="选择常用手机号或直接输入"
              style="width: 100%"
            >
              <el-option
                v-for="p in phonePresets"
                :key="p.id"
                :label="p.label ? `${p.label} · ${p.value}` : p.value"
                :value="p.value"
              />
            </el-select>
          </el-form-item>
        </div>

        <div v-if="useQuick" class="login-field-block">
          <el-form-item label="快捷登录渠道">
            <div class="quick-provider-grid">
              <button
                v-for="opt in quickLoginOptions"
                :key="opt.value"
                type="button"
                class="quick-chip"
                :class="{ active: form.quickLoginProviders.includes(opt.value) }"
                @click="toggleQuickProvider(opt.value)"
              >
                <DictIconBadge :icon="opt.icon" :name="opt.label" kind="quick-login" size="xs" />
                <span>{{ opt.label }}</span>
              </button>
            </div>
          </el-form-item>
          <el-form-item v-if="form.quickLoginProviders.includes('OTHER')" label="其他快捷方式">
            <el-input v-model.trim="form.quickLoginOther" maxlength="100" placeholder="如 Apple ID、QQ、扫码登录" />
          </el-form-item>
        </div>

        <el-form-item v-if="isEdit && (detail?.accountHint || form.accountHint)" label="历史账号提示（可编辑或清空）">
          <el-input v-model.trim="form.accountHint" clearable maxlength="200" placeholder="留空即清除历史账号提示" />
        </el-form-item>

        <el-form-item :label="isEdit ? '更新激活码' : '激活码'">
          <div class="license-row">
            <el-input
              v-model="form.licenseKey"
              :disabled="clearLicense"
              type="password"
              show-password
              autocomplete="new-password"
              :placeholder="isEdit ? '留空保留原值' : '服务端加密保存'"
            />
            <el-checkbox v-if="isEdit && detail?.hasLicenseKey" v-model="clearLicense">清空</el-checkbox>
          </div>
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="官网 / 购买网址">
            <el-input v-model.trim="form.websiteUrl" maxlength="500" placeholder="https://..." />
          </el-form-item>
          <el-form-item label="外部笔记链接">
            <el-input v-model.trim="form.externalNoteUrl" maxlength="500" placeholder="https://..." />
          </el-form-item>
        </div>
        <el-form-item label="简介">
          <el-input v-model.trim="form.description" maxlength="500" placeholder="简要说明用途" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.notes" type="textarea" :rows="2" maxlength="10000" placeholder="支持 Markdown" />
        </el-form-item>
      </div>

      <!-- 新建时可选携带首笔消费流水 -->
      <div v-if="!isEdit" class="dl-modal-card" style="margin-top: 14px">
        <div class="section-heading" style="margin-bottom: 10px">
          <div>
            <strong>同时记录首笔购买</strong>
            <span>选择外币自动查询实时汇率并折算 CNY</span>
          </div>
          <el-switch v-model="includeInitial" />
        </div>
        <template v-if="includeInitial">
          <div class="form-grid">
            <el-form-item label="套餐 / 版本描述">
              <el-input v-model.trim="rec.planName" maxlength="200" placeholder="如 月付 Plus / 50元 API 额度" />
            </el-form-item>
            <el-form-item label="购买平台">
              <el-select v-model="rec.platformId" clearable filterable placeholder="选择平台">
                <template v-if="selectedPlatform" #prefix>
                  <DictIconBadge :icon="selectedPlatform.icon" :name="selectedPlatform.name" kind="platform" size="xs" />
                </template>
                <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id">
                  <span class="dl-icon-option">
                    <DictIconBadge :icon="p.icon" :name="p.name" kind="platform" size="xs" />
                    <span>{{ p.name }}</span>
                  </span>
                </el-option>
              </el-select>
            </el-form-item>
          </div>
          <div class="form-grid">
            <el-form-item label="购买日期" :required="form.billingType === 'RECHARGE'">
              <el-date-picker v-model="rec.purchaseDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
            <el-form-item label="实付金额 / 币种">
              <div class="money-inline">
                <el-input-number v-model="rec.originalAmount" :min="0" :precision="2" controls-position="right" placeholder="金额" style="flex: 1" />
                <el-select v-model="rec.currency" style="width: 96px">
                  <el-option v-for="cur in currencies" :key="cur" :label="cur" :value="cur" />
                </el-select>
              </div>
            </el-form-item>
          </div>
          <div v-if="rec.currency !== 'CNY'" class="form-grid">
            <el-form-item label="汇率">
              <div class="fx-input-wrap">
                <el-input-number v-model="rec.exchangeRate" :min="0.0001" :max="999999" :step="0.01" controls-position="right" style="width: 100%" />
                <button type="button" class="fx-refresh-btn" :disabled="fxLoading" @click="loadFxRate(rec.currency)">
                  {{ fxLoading ? '查询中…' : '获取实时' }}
                </button>
              </div>
              <p v-if="fxHint" class="fx-hint">{{ fxHint }}</p>
            </el-form-item>
            <el-form-item label="折算 CNY">
              <el-input-number v-model="rec.amountCny" :min="0" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </div>
          <div v-if="form.billingType === 'RECURRING'" class="enable-row">
            <div class="enable-copy">
              <strong>启用状态</strong>
              <span v-if="form.renewalIntent === 'AUTO_RENEW'">已选自动续费，不可登记未启用流水</span>
              <span v-else>未启用时仅记录购买日期与时长，不顺延到期日</span>
            </div>
            <el-switch
              v-model="rec.isEnabled"
              :disabled="form.renewalIntent === 'AUTO_RENEW' && rec.isEnabled"
              active-text="已启用"
              inactive-text="未启用"
            />
          </div>

          <div v-if="form.billingType === 'RECURRING' && rec.isEnabled" class="form-grid">
            <el-form-item label="启用日期">
              <el-date-picker
                v-model="rec.activatedDate"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
                @change="onInitialActivatedChange"
              />
            </el-form-item>
            <el-form-item label="权益开始日">
              <el-date-picker
                v-model="rec.periodStart"
                type="date"
                value-format="YYYY-MM-DD"
                style="width: 100%"
                @change="initialPeriodStartTouched = true"
              />
            </el-form-item>
          </div>
          <div v-if="form.billingType === 'RECURRING'" class="form-grid">
            <el-form-item label="有效时间">
              <div class="duration-inline">
                <el-input-number v-model="durationCount" :min="1" :max="3650" controls-position="right" style="flex: 1" />
                <el-select v-model="durationUnit" style="width: 84px">
                  <el-option label="日" value="DAY" />
                  <el-option label="月" value="MONTH" />
                  <el-option label="年" value="YEAR" />
                </el-select>
              </div>
              <p v-if="rec.isEnabled && rec.periodEnd" class="calc-expire-hint">自动计算到期：<strong>{{ rec.periodEnd }}</strong></p>
              <p v-else-if="!rec.isEnabled" class="calc-expire-hint">待启用后按启用日顺延 <strong>{{ estimatedDurationDays }} 天</strong></p>
            </el-form-item>
            <div />
          </div>
          <div class="form-grid">
            <el-form-item label="订单号">
              <el-input v-model.trim="rec.orderNo" maxlength="100" placeholder="可选" />
            </el-form-item>
            <el-form-item label="购买链接">
              <el-input v-model.trim="rec.purchaseUrl" maxlength="500" placeholder="https://..." />
            </el-form-item>
          </div>
          <el-form-item label="首笔流水备注">
            <el-input v-model="rec.notes" type="textarea" :rows="2" maxlength="2000" placeholder="可选" />
          </el-form-item>
        </template>
        <template v-else>
          <div class="form-grid">
            <el-form-item label="历史首次购入日">
              <el-date-picker v-model="form.legacyFirstPurchaseDate" type="date" value-format="YYYY-MM-DD" clearable placeholder="可选" style="width: 100%" />
            </el-form-item>
            <el-form-item v-if="form.billingType === 'RECURRING'" label="历史到期日">
              <el-date-picker v-model="form.legacyExpireDate" type="date" value-format="YYYY-MM-DD" clearable placeholder="可选" style="width: 100%" />
            </el-form-item>
            <div v-else />
          </div>
        </template>
      </div>
    </el-form>

    <template #footer>
      <button type="button" class="dl-btn-cancel" @click="emit('update:open', false)">取消</button>
      <button type="button" class="dl-btn-save" :disabled="saving" @click="submit">
        {{ saving ? '保存中…' : (isEdit ? '保存修改' : '创建会员') }}
      </button>
    </template>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import DictIconPicker from './DictIconPicker.vue'
import DictIconBadge from './DictIconBadge.vue'
import {
  createMembership,
  fetchExchangeRate,
  fetchMembershipLoginPresets,
  fetchMembershipQuickLogins,
  fetchMembershipUsePlatforms,
  updateMembership,
  updateMembershipIntent,
  updateMembershipStatus,
} from '@/api/memberships'
import {
  QUICK_PROVIDER_OPTIONS,
  newClientRequestId,
  type MembershipBillingCycle,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipLoginPreset,
  type MembershipQuickLogin,
  type MembershipQuickProvider,
  type MembershipRenewalIntent,
  type MembershipUsePlatform,
} from '@/types/membership'
import { calcExpireByDuration, todayLocalIso, type DurationUnit } from '@/utils/date'
import type { PlatformItem } from '@/types'

const props = defineProps<{
  open: boolean
  detail?: MembershipDetail | null
  categories: MembershipCategory[]
  platforms: PlatformItem[]
}>()

const emit = defineEmits<{
  'update:open': [value: boolean]
  saved: [id: number]
}>()

const billingTypeOptions: Array<{ value: MembershipBillingType; label: string }> = [
  { value: 'PERMANENT', label: '买断' },
  { value: 'RECURRING', label: '周期' },
  { value: 'ONE_TIME', label: '单次' },
  { value: 'RECHARGE', label: '充值' },
]
const currencies = ['CNY', 'USD', 'HKD', 'EUR', 'JPY', 'GBP', 'SGD', 'TWD']

const isEdit = computed(() => Boolean(props.detail?.id))
const hasUnactivatedRecords = computed(() =>
  Boolean(isEdit.value && props.detail?.records?.some(r => r.isEnabled === false)),
)
const autoRenewBlocked = computed(() =>
  isEdit.value
    ? hasUnactivatedRecords.value
    : form.billingType === 'RECURRING' && includeInitial.value && !rec.isEnabled,
)
const sessionKey = computed(() => `membership-${props.detail?.id || 'new'}-${props.open}`)
const saving = ref(false)
const includeInitial = ref(true)
const initialActivatedTouched = ref(false)
const clearLicense = ref(false)
const fxLoading = ref(false)
const fxHint = ref('')
const statusChoice = ref<'ACTIVE' | 'STOPPED' | 'LOST'>('ACTIVE')
const activeStatusOptionLabel = computed(() => {
  if (props.detail && !props.detail.manualStatus && props.detail.status === 'EXPIRED') return '使用中 / 自动（当前已过期）'
  if (props.detail && !props.detail.manualStatus && props.detail.status === 'EXHAUSTED') return '使用中 / 自动（当前已用完）'
  return '使用中'
})
const durationCount = ref(1)
const durationUnit = ref<DurationUnit>('MONTH')
const loginPresets = ref<MembershipLoginPreset[]>([])
const usePlatformOptions = ref<MembershipUsePlatform[]>([])
const quickLoginDict = ref<MembershipQuickLogin[]>([])
const selectedUsePlatforms = ref<string[]>([])
const useAccount = ref(false)
const useEmail = ref(false)
const usePhone = ref(false)
const useQuick = ref(false)

const accountPresets = computed(() => loginPresets.value.filter(p => p.presetType === 'ACCOUNT'))
const emailPresets = computed(() => loginPresets.value.filter(p => p.presetType === 'EMAIL'))
const phonePresets = computed(() => loginPresets.value.filter(p => p.presetType === 'PHONE'))
const quickLoginOptions = computed(() => {
  if (quickLoginDict.value.length) {
    return quickLoginDict.value.map(item => ({
      value: item.code,
      label: item.name,
      icon: item.icon || null,
      color: item.color || '#6B7280',
    }))
  }
  return QUICK_PROVIDER_OPTIONS
})

function parseUsePlatforms(raw?: string | null): string[] {
  if (!raw) return []
  return Array.from(new Set(raw.split(/[,，/]+/).map(s => s.trim()).filter(Boolean)))
}

function serializeUsePlatforms(list: string[]): string | null {
  const cleaned = Array.from(new Set(list.map(s => s.trim()).filter(Boolean)))
  return cleaned.length ? cleaned.join(', ').slice(0, 128) : null
}

function switchBillingType(next: MembershipBillingType) {
  form.billingType = next
  if (next === 'RECURRING') {
    if (form.billingCycle === 'NONE') form.billingCycle = 'MONTHLY'
    if (form.renewalIntent === 'NONE') form.renewalIntent = 'PLANNED'
    if (statusChoice.value === 'LOST') statusChoice.value = 'ACTIVE'
  } else {
    if ((next === 'ONE_TIME' || next === 'RECHARGE') && statusChoice.value === 'LOST') statusChoice.value = 'ACTIVE'
  }
  if (next !== 'PERMANENT') {
    form.longTermUntil = null
  }
  if (next !== 'RECHARGE') {
    form.remainingBalance = null
  }
}

const form = reactive<{
  name: string
  categoryId?: number | null
  billingType: MembershipBillingType
  billingCycle: MembershipBillingCycle
  cycleDays?: number | null
  renewalIntent: MembershipRenewalIntent
  usePlatform: string
  seatLimit: string
  icon: string | null
  accountHint: string
  loginAccount: string
  loginEmail: string
  loginPhone: string
  quickLoginProviders: MembershipQuickProvider[]
  quickLoginOther: string
  licenseKey: string
  websiteUrl: string
  externalNoteUrl: string
  description: string
  notes: string
  legacyFirstPurchaseDate: string | null
  legacyExpireDate: string | null
  currentExpireDate: string | null
  longTermUntil: string | null
  remainingBalance: number | null
  remindEnabled: boolean
  remindDays?: number | null
}>({
  name: '',
  categoryId: null,
  billingType: 'RECURRING',
  billingCycle: 'MONTHLY',
  cycleDays: null,
  renewalIntent: 'PLANNED',
  usePlatform: '全平台',
  seatLimit: '',
  icon: null,
  accountHint: '',
  loginAccount: '',
  loginEmail: '',
  loginPhone: '',
  quickLoginProviders: [],
  quickLoginOther: '',
  licenseKey: '',
  websiteUrl: '',
  externalNoteUrl: '',
  description: '',
  notes: '',
  legacyFirstPurchaseDate: null,
  legacyExpireDate: null,
  currentExpireDate: null,
  longTermUntil: null,
  remainingBalance: null,
  remindEnabled: true,
  remindDays: null,
})

function toggleMode(mode: 'account' | 'email' | 'phone' | 'quick') {
  if (mode === 'account') {
    useAccount.value = !useAccount.value
    if (!useAccount.value) form.loginAccount = ''
  } else if (mode === 'email') {
    useEmail.value = !useEmail.value
    if (!useEmail.value) form.loginEmail = ''
  } else if (mode === 'phone') {
    usePhone.value = !usePhone.value
    if (!usePhone.value) form.loginPhone = ''
  } else {
    useQuick.value = !useQuick.value
    if (!useQuick.value) {
      form.quickLoginProviders = []
      form.quickLoginOther = ''
    }
  }
}

function toggleQuickProvider(provider: MembershipQuickProvider) {
  const idx = form.quickLoginProviders.indexOf(provider)
  if (idx >= 0) {
    form.quickLoginProviders.splice(idx, 1)
    if (provider === 'OTHER') form.quickLoginOther = ''
  } else {
    form.quickLoginProviders.push(provider)
  }
}

const rec = reactive<{
  planName: string
  platformId?: number | null
  purchaseDate: string | null
  isEnabled: boolean
  activatedDate: string | null
  periodStart: string | null
  periodEnd: string | null
  originalAmount?: number | null
  currency: string
  exchangeRate?: number | null
  amountCny?: number | null
  orderNo: string
  purchaseUrl: string
  notes: string
}>({
  planName: '',
  platformId: null,
  purchaseDate: todayLocalIso(),
  isEnabled: true,
  activatedDate: todayLocalIso(),
  periodStart: todayLocalIso(),
  periodEnd: null,
  originalAmount: null,
  currency: 'CNY',
  exchangeRate: null,
  amountCny: null,
  orderNo: '',
  purchaseUrl: '',
  notes: '',
})

const selectedPlatform = computed(() => props.platforms.find(p => p.id === rec.platformId))
const selectedCategory = computed(() => props.categories.find(c => c.id === form.categoryId))
const initialPeriodStartTouched = ref(false)
const estimatedDurationDays = computed(() => {
  if (durationUnit.value === 'YEAR') return durationCount.value * 365
  if (durationUnit.value === 'MONTH') return durationCount.value * 30
  return Math.max(1, durationCount.value)
})

function syncPeriodEnd() {
  rec.periodEnd = form.billingType === 'RECURRING' && rec.isEnabled
    ? calcExpireByDuration(rec.periodStart, durationCount.value, durationUnit.value)
    : null
}

function recalcCny() {
  if (rec.currency === 'CNY') return
  if (rec.originalAmount != null && rec.exchangeRate != null && rec.exchangeRate > 0) {
    rec.amountCny = Number((rec.originalAmount * rec.exchangeRate).toFixed(2))
  }
}

async function loadFxRate(cur: string) {
  if (!cur || cur === 'CNY') {
    fxHint.value = ''
    return
  }
  fxLoading.value = true
  try {
    const res = await fetchExchangeRate(cur)
    const rawRate = Number(res.rate)
    const normalized = Number(rawRate.toFixed(rawRate < 1 ? 6 : 4))
    rec.exchangeRate = normalized
    fxHint.value = `实时 1 ${cur} ≈ ¥${normalized.toString()} · ${res.source}`
    recalcCny()
  } catch {
    fxHint.value = '暂未获取到实时汇率，可手动填写'
  } finally {
    fxLoading.value = false
  }
}

function onInitialActivatedChange(val: string | null) {
  initialActivatedTouched.value = true
  if (val) {
    rec.periodStart = val
    syncPeriodEnd()
  }
}

watch(() => [rec.periodStart, rec.isEnabled, durationCount.value, durationUnit.value, form.billingType], syncPeriodEnd)
watch(() => rec.purchaseDate, (pd) => {
  if (!isEdit.value && rec.isEnabled) {
    if (!initialActivatedTouched.value) {
      rec.activatedDate = pd
    }
    if (!initialPeriodStartTouched.value) {
      rec.periodStart = pd
    }
  }
})
watch(() => rec.isEnabled, (enabled) => {
  if (enabled) {
    if (!rec.activatedDate) rec.activatedDate = rec.purchaseDate || todayLocalIso()
    if (!rec.periodStart) rec.periodStart = rec.activatedDate
    syncPeriodEnd()
  } else {
    rec.activatedDate = null
    rec.periodStart = null
    rec.periodEnd = null
    if (!isEdit.value && form.renewalIntent === 'AUTO_RENEW') {
      form.renewalIntent = 'PLANNED'
    }
  }
})
watch(() => form.billingCycle, (cycle) => {
  if (cycle === 'MONTHLY') { durationCount.value = 1; durationUnit.value = 'MONTH' }
  else if (cycle === 'QUARTERLY') { durationCount.value = 3; durationUnit.value = 'MONTH' }
  else if (cycle === 'YEARLY') { durationCount.value = 1; durationUnit.value = 'YEAR' }
  else if (cycle === 'CUSTOM') { durationCount.value = form.cycleDays || 30; durationUnit.value = 'DAY' }
})
watch(() => rec.currency, (cur) => {
  if (cur === 'CNY') {
    rec.exchangeRate = null
    rec.amountCny = null
    fxHint.value = ''
  } else if (props.open && !isEdit.value) {
    void loadFxRate(cur)
  }
})
watch(() => [rec.originalAmount, rec.exchangeRate], recalcCny)

watch(
  () => props.open,
  (val) => {
    if (!val) return
    clearLicense.value = false
    initialActivatedTouched.value = false
    initialPeriodStartTouched.value = false
    fxHint.value = ''
    fetchMembershipLoginPresets().then(list => { loginPresets.value = list }).catch(() => { loginPresets.value = [] })
    fetchMembershipUsePlatforms().then(list => { usePlatformOptions.value = list }).catch(() => { usePlatformOptions.value = [] })
    fetchMembershipQuickLogins().then(list => { quickLoginDict.value = list }).catch(() => { quickLoginDict.value = [] })
    if (props.detail) {
      const d = props.detail
      statusChoice.value = d.manualStatus === 'STOPPED' ? 'STOPPED' : d.manualStatus === 'LOST' ? 'LOST' : 'ACTIVE'
      selectedUsePlatforms.value = parseUsePlatforms(d.usePlatform)
      const qp = [...(d.quickLoginProviders || [])]
      useAccount.value = Boolean(d.loginAccount)
      useEmail.value = Boolean(d.loginEmail)
      usePhone.value = Boolean(d.loginPhone)
      useQuick.value = qp.length > 0
      Object.assign(form, {
        name: d.name,
        categoryId: d.categoryId ?? null,
        billingType: d.billingType,
        billingCycle: d.billingCycle,
        cycleDays: d.cycleDays ?? null,
        renewalIntent: d.renewalIntent,
        usePlatform: d.usePlatform || '',
        seatLimit: d.seatLimit || '',
        icon: d.icon ?? null,
        accountHint: d.accountHint || '',
        loginAccount: d.loginAccount || '',
        loginEmail: d.loginEmail || '',
        loginPhone: d.loginPhone || '',
        quickLoginProviders: qp,
        quickLoginOther: d.quickLoginOther || '',
        licenseKey: '',
        websiteUrl: d.websiteUrl || '',
        externalNoteUrl: d.externalNoteUrl || '',
        description: d.description || '',
        notes: d.notes || '',
        legacyFirstPurchaseDate: d.legacyFirstPurchaseDate ?? null,
        legacyExpireDate: d.legacyExpireDate ?? null,
        currentExpireDate: d.currentExpireDate ?? null,
        longTermUntil: d.longTermUntil ?? null,
        remainingBalance: d.billingType === 'RECHARGE' ? (d.remainingBalance ?? 0) : null,
        remindEnabled: d.remindEnabled,
        remindDays: d.remindDays ?? null,
      })
    } else {
      statusChoice.value = 'ACTIVE'
      selectedUsePlatforms.value = ['全平台']
      useAccount.value = false
      useEmail.value = false
      usePhone.value = false
      useQuick.value = false
      Object.assign(form, {
        name: '',
        categoryId: props.categories[0]?.id ?? null,
        billingType: 'RECURRING',
        billingCycle: 'MONTHLY',
        cycleDays: null,
        renewalIntent: 'PLANNED',
        usePlatform: '全平台',
        seatLimit: '',
        icon: null,
        accountHint: '',
        loginAccount: '',
        loginEmail: '',
        loginPhone: '',
        quickLoginProviders: [],
        quickLoginOther: '',
        licenseKey: '',
        websiteUrl: '',
        externalNoteUrl: '',
        description: '',
        notes: '',
        legacyFirstPurchaseDate: null,
        legacyExpireDate: null,
        currentExpireDate: null,
        longTermUntil: null,
        remainingBalance: null,
        remindEnabled: true,
        remindDays: null,
      })
      includeInitial.value = true
      durationCount.value = 1
      durationUnit.value = 'MONTH'
      const today = todayLocalIso()
      Object.assign(rec, {
        planName: '',
        platformId: null,
        purchaseDate: today,
        isEnabled: true,
        activatedDate: today,
        periodStart: today,
        periodEnd: calcExpireByDuration(today, 1, 'MONTH'),
        originalAmount: null,
        currency: 'CNY',
        exchangeRate: null,
        amountCny: null,
        orderNo: '',
        purchaseUrl: '',
        notes: '',
      })
    }
  },
)

async function submit() {
  if (!form.name.trim()) {
    ElMessage.warning('请填写会员 / 软件名称')
    return
  }
  saving.value = true
  try {
    if (isEdit.value && props.detail) {
      const payload: Record<string, unknown> = {
        name: form.name.trim(),
        categoryId: form.categoryId ?? null,
        billingType: form.billingType,
        usePlatform: serializeUsePlatforms(selectedUsePlatforms.value),
        seatLimit: form.seatLimit || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint || null,
        loginAccount: useAccount.value ? (form.loginAccount?.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail?.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone?.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes('OTHER') ? (form.quickLoginOther.trim() || null) : null,
        websiteUrl: form.websiteUrl || null,
        externalNoteUrl: form.externalNoteUrl || null,
        description: form.description || null,
        notes: form.notes || null,
        remindEnabled: form.remindEnabled,
        remindDays: form.remindDays ?? null,
      }
      if (form.billingType === 'RECURRING') {
        payload.billingCycle = form.billingCycle === 'NONE' ? 'MONTHLY' : form.billingCycle
        payload.cycleDays = form.billingCycle === 'CUSTOM' ? (form.cycleDays ?? null) : null
        payload.currentExpireDate = form.currentExpireDate || null
      } else {
        payload.billingCycle = 'NONE'
        payload.cycleDays = null
        payload.currentExpireDate = null
      }
      if (form.billingType === 'PERMANENT') {
        payload.longTermUntil = form.longTermUntil || null
      } else {
        payload.longTermUntil = null
      }
      if (form.billingType === 'RECHARGE' && form.remainingBalance != null) {
        payload.remainingBalance = Math.max(0, Number(form.remainingBalance))
      }
      if (clearLicense.value) {
        payload.licenseKey = null
      } else if (form.licenseKey.trim()) {
        payload.licenseKey = form.licenseKey.trim()
      }
      await updateMembership(props.detail.id, payload)
      const prevStatus: 'ACTIVE' | 'STOPPED' | 'LOST' =
        props.detail.manualStatus === 'STOPPED' ? 'STOPPED' : props.detail.manualStatus === 'LOST' ? 'LOST' : 'ACTIVE'
      if (statusChoice.value !== prevStatus) {
        await updateMembershipStatus(props.detail.id, statusChoice.value)
      }
      if (form.billingType === 'RECURRING' && form.renewalIntent !== 'NONE' && form.renewalIntent !== props.detail.renewalIntent) {
        await updateMembershipIntent(props.detail.id, form.renewalIntent)
      }
      ElMessage.success('会员档案已更新')
      emit('saved', props.detail.id)
      emit('update:open', false)
    } else {
      syncPeriodEnd()
      const initialCycleSnapshot: MembershipBillingCycle | null =
        form.billingType !== 'RECURRING'
          ? null
          : durationUnit.value === 'YEAR' && durationCount.value === 1
            ? 'YEARLY'
            : durationUnit.value === 'MONTH' && durationCount.value === 3
              ? 'QUARTERLY'
              : durationUnit.value === 'MONTH' && durationCount.value === 1
                ? 'MONTHLY'
                : 'CUSTOM'
      const initialRecord = includeInitial.value
        ? {
            clientRequestId: newClientRequestId(),
            recordType: 'INITIAL' as const,
            planName: rec.planName || null,
            platformId: rec.platformId ?? null,
            purchaseDate: rec.purchaseDate || null,
            isEnabled: form.billingType === 'RECURRING' ? rec.isEnabled : true,
            activatedDate: form.billingType === 'RECURRING' && rec.isEnabled ? (rec.activatedDate || rec.purchaseDate || null) : null,
            billingCycleSnapshot: initialCycleSnapshot,
            periodDays: form.billingType === 'RECURRING' && !rec.isEnabled ? estimatedDurationDays.value : null,
            periodStart: form.billingType === 'RECURRING' && rec.isEnabled ? (rec.periodStart || null) : null,
            periodEnd: form.billingType === 'RECURRING' && rec.isEnabled ? (rec.periodEnd || null) : null,
            originalAmount: rec.originalAmount ?? null,
            currency: rec.currency,
            exchangeRate: rec.currency === 'CNY' ? undefined : (rec.exchangeRate ?? null),
            amountCny: rec.currency === 'CNY' ? undefined : (rec.amountCny ?? null),
            orderNo: rec.orderNo || null,
            purchaseUrl: rec.purchaseUrl || null,
            notes: rec.notes || null,
          }
        : undefined
      const id = await createMembership({
        clientRequestId: newClientRequestId(),
        name: form.name.trim(),
        categoryId: form.categoryId ?? null,
        billingType: form.billingType,
        billingCycle: form.billingType === 'RECURRING' ? form.billingCycle : 'NONE',
        cycleDays: form.billingType === 'RECURRING' && form.billingCycle === 'CUSTOM' ? (form.cycleDays ?? null) : null,
        renewalIntent: form.billingType === 'RECURRING' ? (form.renewalIntent === 'NONE' ? 'PLANNED' : form.renewalIntent) : 'NONE',
        usePlatform: serializeUsePlatforms(selectedUsePlatforms.value),
        seatLimit: form.seatLimit || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint || null,
        loginAccount: useAccount.value ? (form.loginAccount?.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail?.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone?.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes('OTHER') ? (form.quickLoginOther.trim() || null) : null,
        licenseKey: form.licenseKey.trim() || null,
        websiteUrl: form.websiteUrl || null,
        externalNoteUrl: form.externalNoteUrl || null,
        description: form.description || null,
        notes: form.notes || null,
        legacyFirstPurchaseDate: !includeInitial.value ? (form.legacyFirstPurchaseDate || null) : null,
        legacyExpireDate: !includeInitial.value && form.billingType === 'RECURRING' ? (form.legacyExpireDate || null) : null,
        longTermUntil: form.billingType === 'PERMANENT' ? (form.longTermUntil || null) : null,
        remainingBalance: form.billingType === 'RECHARGE' && form.remainingBalance != null ? Math.max(0, Number(form.remainingBalance)) : null,
        remindEnabled: form.billingType === 'RECURRING' ? form.remindEnabled : false,
        remindDays: form.billingType === 'RECURRING' ? (form.remindDays ?? null) : null,
        initialRecord,
      })
      ElMessage.success('数字会员已创建')
      emit('saved', id)
      emit('update:open', false)
    }
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.type-switch { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; background: var(--dl-bg-alt); padding: 4px; border-radius: 14px; }
.type-switch button { height: 36px; border: 0; border-radius: 10px; background: transparent; font-size: 13px; font-weight: 600; color: var(--dl-text-secondary); cursor: pointer; }
.type-switch button.active { background: var(--dl-black); color: var(--dl-lime); }
.type-switch button:disabled { cursor: not-allowed; opacity: .72; }
.type-change-hint { margin: 8px 0 0; font-size: 11.5px; color: #9a6700; }
.field-warn-hint { margin: 4px 0 0; font-size: 11px; color: #d97706; }
.license-row { display: flex; align-items: center; gap: 10px; width: 100%; }
.money-inline { display: flex; gap: 8px; width: 100%; }
.duration-inline { display: flex; gap: 8px; width: 100%; }
.calc-expire-hint { margin: 6px 0 0; font-size: 11.5px; color: var(--dl-text-secondary); }
.calc-expire-hint strong { color: var(--dl-text); font-family: var(--dl-font-mono); }
.fx-input-wrap { display: flex; align-items: center; gap: 8px; width: 100%; }
.fx-refresh-btn { flex: none; height: 32px; padding: 0 10px; border-radius: 999px; border: 1px solid #d5dacd; background: #fff; color: var(--dl-text); font-size: 11.5px; font-weight: 600; cursor: pointer; white-space: nowrap; }
.fx-refresh-btn:hover:not(:disabled) { border-color: var(--dl-black); background: var(--dl-lime); }
.fx-refresh-btn:disabled { opacity: .6; cursor: not-allowed; }
.fx-hint { margin: 5px 0 0; font-size: 11px; color: var(--dl-muted); }
.dl-icon-option { display: inline-flex; align-items: center; gap: 8px; }
.dl-cat-option { display: inline-flex; align-items: center; gap: 8px; }
.cat-dot { width: 8px; height: 8px; border-radius: 999px; display: inline-block; flex: none; }
.preset-manage-link { font-size: 11.5px; font-weight: 600; color: var(--dl-text-secondary); text-decoration: none; white-space: nowrap; }
.preset-manage-link:hover { color: var(--dl-text); text-decoration: underline; }
.login-mode-chips { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.login-mode-chips button { height: 32px; padding: 0 14px; border-radius: 999px; border: 1px solid #d7ddd1; background: #fff; color: var(--dl-text-secondary); font-size: 12.5px; font-weight: 700; cursor: pointer; }
.login-mode-chips button.active { background: var(--dl-black); border-color: var(--dl-black); color: var(--dl-lime); }
.login-field-block { margin-bottom: 4px; }
.quick-provider-grid { display: flex; flex-wrap: wrap; gap: 8px; }
.quick-chip { display: inline-flex; align-items: center; gap: 6px; height: 32px; padding: 0 12px 0 6px; border-radius: 999px; border: 1px solid #d7ddd1; background: #fff; color: var(--dl-text-secondary); font-size: 12px; font-weight: 600; cursor: pointer; }
.quick-chip.active { border-color: var(--dl-black); background: #f4ffdf; color: var(--dl-black); font-weight: 700; }
.quick-dot { width: 8px; height: 8px; border-radius: 999px; flex: none; }
.legacy-hint-note { margin: 0 0 10px; font-size: 11.5px; color: var(--dl-muted); }
.enable-row { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 10px 14px; border-radius: 12px; background: var(--dl-bg); border: 1px solid #e4e8de; margin-bottom: 12px; }
.enable-copy { min-width: 0; }
.enable-copy strong { display: block; font-size: 13px; }
.enable-copy span { display: block; font-size: 11px; color: var(--dl-muted); margin-top: 2px; }
</style>
