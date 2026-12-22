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
            :disabled="isEdit"
            :class="{ active: form.billingType === opt.value }"
            @click="form.billingType = opt.value"
          >
            {{ opt.label }}
          </button>
        </div>

        <div class="form-grid" style="margin-top: 14px">
          <el-form-item label="会员 / 软件名称" required>
            <el-input v-model.trim="form.name" maxlength="200" placeholder="如 GPT Plus、DeepSeek API、Quicker" />
          </el-form-item>
          <el-form-item label="独立分类">
            <el-select v-model="form.categoryId" clearable placeholder="选择分类">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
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
          <el-form-item v-else label="自动续费">
            <el-switch v-model="autoRenew" active-text="到期自动续期并记账" inactive-text="关闭" />
          </el-form-item>
        </div>

        <div v-if="form.billingType === 'RECURRING' && form.billingCycle === 'CUSTOM'" class="form-grid">
          <el-form-item label="自动续费">
            <el-switch v-model="autoRenew" active-text="到期自动续期并记账" inactive-text="关闭" />
          </el-form-item>
          <div />
        </div>

        <div class="form-grid">
          <el-form-item label="使用平台">
            <el-input v-model.trim="form.usePlatform" maxlength="128" placeholder="如 全平台 / Windows / Android" />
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
            <strong>账号与授权</strong>
            <span>请勿填写登录密码、验证码或 API Key</span>
          </div>
        </div>
        <el-form-item label="账号 / 登录方式提示">
          <el-input v-model.trim="form.accountHint" maxlength="200" placeholder="如 主邮箱 Google 登录、微信扫码" />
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
        <el-form-item label="一句话简介">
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
            <el-form-item label="购买日期" :required="form.billingType === 'ONE_TIME'">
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
                <el-input-number v-model="rec.exchangeRate" :min="0.01" :step="0.01" :precision="2" controls-position="right" style="width: 100%" />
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
          <div v-if="form.billingType === 'RECURRING'" class="form-grid">
            <el-form-item label="权益开始日">
              <el-date-picker v-model="rec.periodStart" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
            <el-form-item label="有效时间">
              <div class="duration-inline">
                <el-input-number v-model="durationCount" :min="1" :max="3650" controls-position="right" style="flex: 1" />
                <el-select v-model="durationUnit" style="width: 84px">
                  <el-option label="日" value="DAY" />
                  <el-option label="月" value="MONTH" />
                  <el-option label="年" value="YEAR" />
                </el-select>
              </div>
              <p v-if="rec.periodEnd" class="calc-expire-hint">自动计算到期：<strong>{{ rec.periodEnd }}</strong></p>
            </el-form-item>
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
import { createMembership, fetchExchangeRate, updateMembership, updateMembershipIntent } from '@/api/memberships'
import {
  newClientRequestId,
  type MembershipBillingCycle,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipRenewalIntent,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

type DurationUnit = 'DAY' | 'MONTH' | 'YEAR'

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
  { value: 'ONE_TIME', label: '单购' },
]
const currencies = ['CNY', 'USD', 'HKD', 'EUR', 'JPY', 'GBP', 'SGD', 'TWD']
const todayStr = () => new Date().toISOString().slice(0, 10)

const calcExpireByDuration = (startIso: string | null, count: number, unit: DurationUnit): string | null => {
  if (!startIso || !count || count < 1) return null
  const d = new Date(`${startIso}T00:00:00`)
  if (Number.isNaN(d.getTime())) return null
  if (unit === 'DAY') {
    d.setDate(d.getDate() + count - 1)
  } else if (unit === 'MONTH') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setMonth(d.getMonth() + count)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  } else {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setFullYear(d.getFullYear() + count)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  }
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const isEdit = computed(() => Boolean(props.detail?.id))
const sessionKey = computed(() => `membership-${props.detail?.id || 'new'}-${props.open}`)
const saving = ref(false)
const includeInitial = ref(true)
const clearLicense = ref(false)
const fxLoading = ref(false)
const fxHint = ref('')
const autoRenew = ref(false)
const durationCount = ref(1)
const durationUnit = ref<DurationUnit>('MONTH')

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
  licenseKey: string
  websiteUrl: string
  externalNoteUrl: string
  description: string
  notes: string
  longTermUntil: string | null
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
  licenseKey: '',
  websiteUrl: '',
  externalNoteUrl: '',
  description: '',
  notes: '',
  longTermUntil: null,
  remindEnabled: true,
  remindDays: null,
})

const rec = reactive<{
  planName: string
  platformId?: number | null
  purchaseDate: string | null
  periodStart: string | null
  periodEnd: string | null
  originalAmount?: number | null
  currency: string
  exchangeRate?: number | null
  amountCny?: number | null
}>({
  planName: '',
  platformId: null,
  purchaseDate: todayStr(),
  periodStart: todayStr(),
  periodEnd: null,
  originalAmount: null,
  currency: 'CNY',
  exchangeRate: null,
  amountCny: null,
})

const selectedPlatform = computed(() => props.platforms.find(p => p.id === rec.platformId))

function syncPeriodEnd() {
  rec.periodEnd = form.billingType === 'RECURRING'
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
    const rounded = Number(Number(res.rate).toFixed(2))
    rec.exchangeRate = rounded
    fxHint.value = `实时 1 ${cur} ≈ ¥${rounded.toFixed(2)} · ${res.source}`
    recalcCny()
  } catch {
    fxHint.value = '暂未获取到实时汇率，可手动填写'
  } finally {
    fxLoading.value = false
  }
}

watch(() => [rec.periodStart, durationCount.value, durationUnit.value, form.billingType], syncPeriodEnd)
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
    fxHint.value = ''
    if (props.detail) {
      const d = props.detail
      autoRenew.value = d.renewalIntent === 'AUTO_RENEW'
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
        licenseKey: '',
        websiteUrl: d.websiteUrl || '',
        externalNoteUrl: d.externalNoteUrl || '',
        description: d.description || '',
        notes: d.notes || '',
        longTermUntil: d.longTermUntil ?? null,
        remindEnabled: d.remindEnabled,
        remindDays: d.remindDays ?? null,
      })
    } else {
      autoRenew.value = false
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
        licenseKey: '',
        websiteUrl: '',
        externalNoteUrl: '',
        description: '',
        notes: '',
        longTermUntil: null,
        remindEnabled: true,
        remindDays: null,
      })
      includeInitial.value = true
      durationCount.value = 1
      durationUnit.value = 'MONTH'
      Object.assign(rec, {
        planName: '',
        platformId: null,
        purchaseDate: todayStr(),
        periodStart: todayStr(),
        periodEnd: calcExpireByDuration(todayStr(), 1, 'MONTH'),
        originalAmount: null,
        currency: 'CNY',
        exchangeRate: null,
        amountCny: null,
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
        usePlatform: form.usePlatform || null,
        seatLimit: form.seatLimit || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint || null,
        websiteUrl: form.websiteUrl || null,
        externalNoteUrl: form.externalNoteUrl || null,
        description: form.description || null,
        notes: form.notes || null,
        remindEnabled: form.remindEnabled,
        remindDays: form.remindDays ?? null,
      }
      if (form.billingType === 'RECURRING') {
        payload.billingCycle = form.billingCycle
        payload.cycleDays = form.billingCycle === 'CUSTOM' ? (form.cycleDays ?? null) : null
      }
      if (form.billingType === 'PERMANENT') {
        payload.longTermUntil = form.longTermUntil || null
      }
      if (clearLicense.value) {
        payload.licenseKey = null
      } else if (form.licenseKey.trim()) {
        payload.licenseKey = form.licenseKey.trim()
      }
      await updateMembership(props.detail.id, payload)
      if (form.billingType === 'RECURRING' && props.detail.manualStatus !== 'STOPPED') {
        const wasAuto = props.detail.renewalIntent === 'AUTO_RENEW'
        if (autoRenew.value !== wasAuto) {
          await updateMembershipIntent(props.detail.id, autoRenew.value ? 'AUTO_RENEW' : 'PLANNED')
        }
      }
      ElMessage.success('会员档案已更新')
      emit('saved', props.detail.id)
      emit('update:open', false)
    } else {
      syncPeriodEnd()
      const initialRecord = includeInitial.value
        ? {
            clientRequestId: newClientRequestId(),
            recordType: 'INITIAL' as const,
            planName: rec.planName || null,
            platformId: rec.platformId ?? null,
            purchaseDate: rec.purchaseDate || null,
            periodStart: form.billingType === 'RECURRING' ? (rec.periodStart || null) : null,
            periodEnd: form.billingType === 'RECURRING' ? (rec.periodEnd || null) : null,
            originalAmount: rec.originalAmount ?? null,
            currency: rec.currency,
            exchangeRate: rec.currency === 'CNY' ? undefined : (rec.exchangeRate ?? null),
            amountCny: rec.currency === 'CNY' ? undefined : (rec.amountCny ?? null),
          }
        : undefined
      const id = await createMembership({
        clientRequestId: newClientRequestId(),
        name: form.name.trim(),
        categoryId: form.categoryId ?? null,
        billingType: form.billingType,
        billingCycle: form.billingType === 'RECURRING' ? form.billingCycle : 'NONE',
        cycleDays: form.billingType === 'RECURRING' && form.billingCycle === 'CUSTOM' ? (form.cycleDays ?? null) : null,
        renewalIntent: form.billingType === 'RECURRING' ? (autoRenew.value ? 'AUTO_RENEW' : 'PLANNED') : 'NONE',
        usePlatform: form.usePlatform || null,
        seatLimit: form.seatLimit || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint || null,
        licenseKey: form.licenseKey.trim() || null,
        websiteUrl: form.websiteUrl || null,
        externalNoteUrl: form.externalNoteUrl || null,
        description: form.description || null,
        notes: form.notes || null,
        longTermUntil: form.billingType === 'PERMANENT' ? (form.longTermUntil || null) : null,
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
.type-switch { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; background: var(--dl-bg-alt); padding: 4px; border-radius: 14px; }
.type-switch button { height: 36px; border: 0; border-radius: 10px; background: transparent; font-size: 13px; font-weight: 600; color: var(--dl-text-secondary); cursor: pointer; }
.type-switch button.active { background: var(--dl-black); color: var(--dl-lime); }
.type-switch button:disabled { cursor: not-allowed; opacity: .72; }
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
</style>
