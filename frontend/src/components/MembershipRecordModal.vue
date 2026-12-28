<template>
  <el-dialog
    :model-value="open"
    :title="modalTitle"
    width="540px"
    class="dl-dialog"
    destroy-on-close
    @update:model-value="(val: boolean) => emit('update:open', val)"
  >
    <el-form label-position="top" class="dialog-form">
      <div v-if="isRenewPrefill" class="prefill-tip">
        <span>已衔接上期到期日 {{ membership.currentExpireDate }} → 本期从 {{ form.periodStart }} 起</span>
      </div>

      <div class="dialog-grid">
        <el-form-item label="流水类型" required>
          <el-select v-model="form.recordType">
            <el-option v-for="opt in allowedRecordTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="购买平台">
          <el-select v-model="form.platformId" clearable filterable placeholder="选择平台">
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

      <el-form-item label="套餐 / 版本 / 额度描述">
        <el-input v-model.trim="form.planName" maxlength="200" placeholder="如 续费 1 个月 / 50元 API 额度" />
      </el-form-item>

      <div v-if="membership.billingType === 'RECURRING' && form.recordType === 'UPGRADE'" class="enable-row">
        <div class="enable-copy">
          <strong>顺延有效期</strong>
          <span>开启后该升级记录将计入周期起止并顺延到期日</span>
        </div>
        <el-switch v-model="form.extendsPeriod" active-text="顺延" inactive-text="不顺延" />
      </div>

      <div v-if="isRecurringPeriodType" class="enable-row">
        <div class="enable-copy">
          <strong>启用状态</strong>
          <span v-if="isEditRecord && !wasUnactivated">已启用流水不可改回未启用</span>
          <span v-else-if="isAutoRenewOn">已开启自动续费，不可登记未启用流水</span>
          <span v-else>未启用时仅记录购买日期与时长，不顺延到期日</span>
        </div>
        <el-switch
          v-model="form.isEnabled"
          :disabled="(isEditRecord && !wasUnactivated) || (isAutoRenewOn && form.isEnabled)"
          active-text="已启用"
          inactive-text="未启用"
        />
      </div>

      <div class="dialog-grid">
        <el-form-item label="购买日期">
          <el-date-picker v-model="form.purchaseDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="实付金额 / 币种">
          <div style="display: flex; gap: 8px; width: 100%">
            <el-input-number v-model="form.originalAmount" :min="0" :precision="2" controls-position="right" style="flex: 1" />
            <el-select v-model="form.currency" style="width: 92px">
              <el-option v-for="cur in currencies" :key="cur" :label="cur" :value="cur" />
            </el-select>
          </div>
        </el-form-item>
      </div>

      <div v-if="form.currency !== 'CNY'" class="dialog-grid">
        <el-form-item label="汇率">
          <div class="fx-input-wrap">
            <el-input-number v-model="form.exchangeRate" :min="0.0001" :max="999999" :step="0.01" controls-position="right" style="width: 100%" />
            <button type="button" class="fx-refresh-btn" :disabled="fxLoading" @click="loadFxRate(form.currency)">
              {{ fxLoading ? '查询中…' : '获取实时' }}
            </button>
          </div>
          <p v-if="fxHint" class="fx-hint">{{ fxHint }}</p>
        </el-form-item>
        <el-form-item label="折算 CNY">
          <el-input-number v-model="form.amountCny" :min="0" :precision="2" controls-position="right" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-if="isRecurringPeriodType && form.isEnabled" class="dialog-grid">
        <el-form-item label="启用日期" required>
          <el-date-picker
            v-model="form.activatedDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            @change="onActivatedDateChange"
          />
        </el-form-item>
        <el-form-item label="开始日期" required>
          <el-date-picker
            v-model="form.periodStart"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
            @change="periodStartTouched = true"
          />
        </el-form-item>
      </div>

      <div v-if="isRecurringPeriodType" class="dialog-grid">
        <el-form-item label="有效时间" required>
          <div class="duration-inline">
            <el-input-number v-model="durationCount" :min="1" :max="3650" controls-position="right" style="flex: 1" />
            <el-select v-model="durationUnit" style="width: 84px">
              <el-option label="日" value="DAY" />
              <el-option label="月" value="MONTH" />
              <el-option label="年" value="YEAR" />
            </el-select>
          </div>
          <p v-if="form.isEnabled && form.periodEnd" class="calc-expire-hint">自动计算到期：<strong>{{ form.periodEnd }}</strong></p>
          <p v-else-if="!form.isEnabled" class="calc-expire-hint">待启用后按启用日顺延 <strong>{{ estimatedDurationDays }} 天</strong></p>
        </el-form-item>
        <div v-if="!isEditRecord && form.isEnabled" class="apply-expire-cell">
          <el-checkbox v-model="form.applyToExpireDate">顺延主档最后有效期</el-checkbox>
          <p v-if="isOlderBackfill" class="calc-expire-hint">该周期早于当前到期日，补录历史建议取消勾选</p>
        </div>
        <div v-else />
      </div>

      <div v-if="!isEditRecord && membership.billingType === 'RECURRING' && (membership.manualStatus === 'STOPPED' || membership.renewalIntent === 'DO_NOT_RENEW' || membership.renewalIntent === 'STOPPED')" class="resume-box">
        <el-checkbox v-model="form.resumeFromStopped">同时恢复为「使用中 / 计划续费」</el-checkbox>
      </div>

      <div class="dialog-grid">
        <el-form-item label="订单号">
          <el-input v-model.trim="form.orderNo" maxlength="100" />
        </el-form-item>
        <el-form-item label="购买链接">
          <el-input v-model.trim="form.purchaseUrl" maxlength="500" placeholder="https://..." />
        </el-form-item>
      </div>
      <el-form-item label="备注">
        <el-input v-model="form.notes" type="textarea" :rows="2" maxlength="10000" />
      </el-form-item>
    </el-form>

    <template #footer>
      <button type="button" class="dl-btn-cancel" @click="emit('update:open', false)">取消</button>
      <button type="button" class="dl-btn-save" :disabled="saving" @click="submit">
        {{ saving ? '提交中…' : '确认保存' }}
      </button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import DictIconBadge from './DictIconBadge.vue'
import { createMembershipRecord, fetchExchangeRate, updateMembershipRecord } from '@/api/memberships'
import { addDaysLocal, calcExpireByDuration, todayLocalIso, type DurationUnit } from '@/utils/date'
import {
  newClientRequestId,
  type MembershipDetail,
  type MembershipRecordItem,
  type MembershipRecordType,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

const props = defineProps<{
  open: boolean
  membership: MembershipDetail
  platforms: PlatformItem[]
  record?: MembershipRecordItem | null
}>()
const emit = defineEmits<{
  'update:open': [v: boolean]
  saved: []
}>()

const currencies = ['CNY', 'USD', 'HKD', 'EUR', 'JPY', 'GBP', 'SGD', 'TWD']
const saving = ref(false)
const fxLoading = ref(false)
const fxHint = ref('')
const durationCount = ref(1)
const durationUnit = ref<DurationUnit>('MONTH')
const hydrating = ref(false)
const activatedDateTouched = ref(false)
const periodStartTouched = ref(false)
const isEditRecord = computed(() => Boolean(props.record?.id))
const wasUnactivated = computed(() => Boolean(isEditRecord.value && props.record?.isEnabled === false))
const isAutoRenewOn = computed(() => props.membership.renewalIntent === 'AUTO_RENEW')

const form = reactive<{
  recordType: MembershipRecordType
  planName: string
  platformId?: number | null
  purchaseDate: string | null
  activatedDate: string | null
  extendsPeriod: boolean
  isEnabled: boolean
  applyToExpireDate: boolean
  periodStart: string | null
  periodEnd: string | null
  originalAmount?: number | null
  currency: string
  exchangeRate?: number | null
  amountCny?: number | null
  orderNo: string
  purchaseUrl: string
  notes: string
  resumeFromStopped: boolean
}>({
  recordType: 'RENEWAL',
  planName: '',
  platformId: null,
  purchaseDate: todayLocalIso(),
  activatedDate: todayLocalIso(),
  extendsPeriod: false,
  isEnabled: true,
  applyToExpireDate: true,
  periodStart: null,
  periodEnd: null,
  originalAmount: null,
  currency: 'CNY',
  exchangeRate: null,
  amountCny: null,
  orderNo: '',
  purchaseUrl: '',
  notes: '',
  resumeFromStopped: false,
})

const selectedPlatform = computed(() => props.platforms.find(p => p.id === form.platformId))

const allowedRecordTypes = computed(() => {
  let opts: Array<{ value: MembershipRecordType; label: string }>
  if (props.membership.billingType === 'RECURRING') {
    opts = [
      { value: 'RENEWAL', label: '续费' },
      { value: 'UPGRADE', label: '升级/补差' },
      { value: 'GIFT', label: '赠送/兑换' },
    ]
  } else if (props.membership.billingType === 'RECHARGE') {
    opts = [
      { value: 'TOPUP', label: '充值/额度' },
      { value: 'GIFT', label: '赠送/兑换' },
    ]
  } else if (props.membership.billingType === 'ONE_TIME') {
    opts = [
      { value: 'INITIAL', label: '单次购买' },
      { value: 'UPGRADE', label: '补充/升级' },
      { value: 'GIFT', label: '赠送/兑换' },
    ]
  } else {
    opts = [
      { value: 'UPGRADE', label: '版本升级' },
      { value: 'GIFT', label: '赠送/兑换' },
    ]
  }
  if (isEditRecord.value && props.record?.recordType === 'INITIAL' && !opts.some(o => o.value === 'INITIAL')) {
    return [{ value: 'INITIAL' as const, label: '首次购买' }, ...opts]
  }
  return opts
})

const modalTitle = computed(() => {
  if (isEditRecord.value) return `编辑流水 · ${props.membership.name}`
  if (props.membership.billingType === 'RECURRING') return `续费 · ${props.membership.name}`
  if (props.membership.billingType === 'RECHARGE') return `充值 · ${props.membership.name}`
  if (props.membership.billingType === 'ONE_TIME') return `记一笔 · ${props.membership.name}`
  return `追加记录 · ${props.membership.name}`
})

const isRecurringPeriodType = computed(
  () => props.membership.billingType === 'RECURRING' && (form.recordType !== 'UPGRADE' || form.extendsPeriod),
)
const showPeriodFields = computed(() => isRecurringPeriodType.value && form.isEnabled)
const estimatedDurationDays = computed(() => {
  if (durationUnit.value === 'YEAR') return durationCount.value * 365
  if (durationUnit.value === 'MONTH') return durationCount.value * 30
  return Math.max(1, durationCount.value)
})
const currentCycleSnapshot = computed(() => {
  if (durationUnit.value === 'YEAR' && durationCount.value === 1) return 'YEARLY'
  if (durationUnit.value === 'MONTH' && durationCount.value === 3) return 'QUARTERLY'
  if (durationUnit.value === 'MONTH' && durationCount.value === 1) return 'MONTHLY'
  return 'CUSTOM'
})
const isOlderBackfill = computed(() => {
  const cur = props.membership.currentExpireDate
  return Boolean(cur && form.periodEnd && form.periodEnd < cur)
})

const isRenewPrefill = computed(
  () => !isEditRecord.value && isRecurringPeriodType.value && form.isEnabled && Boolean(props.membership.currentExpireDate) && props.membership.currentExpireDate! >= todayLocalIso(),
)

function inferDuration(startIso: string | null | undefined, endIso: string | null | undefined): { count: number; unit: DurationUnit } {
  if (!startIso || !endIso) return { count: 1, unit: 'MONTH' }
  const s = new Date(`${startIso}T00:00:00`)
  const e = new Date(`${endIso}T00:00:00`)
  if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime()) || e < s) return { count: 1, unit: 'MONTH' }
  const diffDays = Math.round((e.getTime() - s.getTime()) / 86_400_000) + 1
  // 优先匹配整年 / 整月（复用相同含端日推算规则）
  for (let y = 1; y <= 10; y++) {
    if (calcExpireByDuration(startIso, y, 'YEAR') === endIso) return { count: y, unit: 'YEAR' }
  }
  for (let m = 1; m <= 36; m++) {
    if (calcExpireByDuration(startIso, m, 'MONTH') === endIso) return { count: m, unit: 'MONTH' }
  }
  return { count: Math.max(1, diffDays), unit: 'DAY' }
}

function syncPeriodEnd() {
  form.periodEnd = showPeriodFields.value
    ? calcExpireByDuration(form.periodStart, durationCount.value, durationUnit.value)
    : null
}

function recalcCny() {
  if (form.currency === 'CNY') return
  if (form.originalAmount != null && form.exchangeRate != null && form.exchangeRate > 0) {
    form.amountCny = Number((form.originalAmount * form.exchangeRate).toFixed(2))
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
    form.exchangeRate = normalized
    fxHint.value = `实时 1 ${cur} ≈ ¥${normalized.toString()} · ${res.source}`
    recalcCny()
  } catch {
    fxHint.value = '暂未获取到实时汇率，可手动填写'
  } finally {
    fxLoading.value = false
  }
}

function onActivatedDateChange(val: string | null) {
  activatedDateTouched.value = true
  if (hydrating.value || !val) return
  form.periodStart = val
  syncPeriodEnd()
}

watch(() => form.purchaseDate, (pd) => {
  if (hydrating.value) return
  if (!isEditRecord.value && form.isEnabled) {
    if (!activatedDateTouched.value) {
      form.activatedDate = pd
    }
    if (!periodStartTouched.value && pd) {
      form.periodStart = pd
    }
  }
})
watch(() => form.isEnabled, (enabled) => {
  if (hydrating.value) return
  if (enabled) {
    if (!form.activatedDate) form.activatedDate = form.purchaseDate || todayLocalIso()
    const baseStart = props.membership.currentExpireDate && props.membership.currentExpireDate >= form.activatedDate
      ? addDaysLocal(props.membership.currentExpireDate, 1)
      : form.activatedDate
    form.periodStart = baseStart
    syncPeriodEnd()
  } else {
    form.activatedDate = null
    form.periodStart = null
    form.periodEnd = null
  }
})
watch(() => form.extendsPeriod, (ext) => {
  if (hydrating.value || props.membership.billingType !== 'RECURRING' || form.recordType !== 'UPGRADE') return
  if (ext && form.isEnabled) {
    if (!form.activatedDate) form.activatedDate = form.purchaseDate || todayLocalIso()
    if (!form.periodStart) {
      const base = form.activatedDate
      form.periodStart = props.membership.currentExpireDate && props.membership.currentExpireDate >= base
        ? addDaysLocal(props.membership.currentExpireDate, 1)
        : base
    }
    syncPeriodEnd()
  } else if (!ext) {
    form.periodStart = null
    form.periodEnd = null
  }
})
watch(() => [form.periodStart, durationCount.value, durationUnit.value, showPeriodFields.value], () => {
  if (!hydrating.value) syncPeriodEnd()
})
watch(() => form.currency, (cur) => {
  if (hydrating.value) return
  if (cur === 'CNY') {
    form.exchangeRate = null
    form.amountCny = null
    fxHint.value = ''
  } else if (props.open) {
    void loadFxRate(cur)
  }
})
watch(() => [form.originalAmount, form.exchangeRate], () => {
  if (!hydrating.value) recalcCny()
})

watch(
  () => props.open,
  async (val) => {
    if (!val) return
    hydrating.value = true
    activatedDateTouched.value = false
    periodStartTouched.value = false
    fxHint.value = ''
    if (props.record) {
      const r = props.record
      const rEnabled = r.isEnabled !== false
      const inferred = inferDuration(r.periodStart, r.periodEnd)
      if (!rEnabled && r.periodDays && r.periodDays > 0) {
        if (r.billingCycleSnapshot === 'YEARLY') {
          durationCount.value = 1; durationUnit.value = 'YEAR'
        } else if (r.billingCycleSnapshot === 'QUARTERLY') {
          durationCount.value = 3; durationUnit.value = 'MONTH'
        } else if (r.billingCycleSnapshot === 'MONTHLY') {
          durationCount.value = 1; durationUnit.value = 'MONTH'
        } else {
          durationCount.value = r.periodDays; durationUnit.value = 'DAY'
        }
      } else {
        durationCount.value = inferred.count
        durationUnit.value = inferred.unit
      }
      const cur = r.currency || 'CNY'
      Object.assign(form, {
        recordType: r.recordType,
        planName: r.planName || '',
        platformId: r.platformId ?? null,
        purchaseDate: r.purchaseDate ?? null,
        activatedDate: r.activatedDate ?? (rEnabled ? (r.purchaseDate ?? null) : null),
        extendsPeriod: Boolean(r.extendsPeriod),
        isEnabled: rEnabled,
        applyToExpireDate: false,
        periodStart: r.periodStart ?? null,
        periodEnd: r.periodEnd ?? null,
        originalAmount: r.originalAmount ?? null,
        currency: cur,
        exchangeRate: cur !== 'CNY' && r.exchangeRate != null ? Number(r.exchangeRate) : null,
        amountCny: cur !== 'CNY' ? (r.amountCny ?? null) : null,
        orderNo: r.orderNo || '',
        purchaseUrl: r.purchaseUrl || '',
        notes: r.notes || '',
        resumeFromStopped: false,
      })
      activatedDateTouched.value = true
      periodStartTouched.value = true
      await nextTick()
      hydrating.value = false
      return
    }
    const last = props.membership.records?.[0]
    const today = todayLocalIso()
    const defType: MembershipRecordType =
      props.membership.billingType === 'RECURRING'
        ? 'RENEWAL'
        : props.membership.billingType === 'RECHARGE'
          ? 'TOPUP'
          : props.membership.billingType === 'ONE_TIME'
            ? 'INITIAL'
            : 'UPGRADE'
    const baseStart =
      props.membership.currentExpireDate && props.membership.currentExpireDate >= today
        ? addDaysLocal(props.membership.currentExpireDate, 1)
        : today

    if (props.membership.billingCycle === 'YEARLY') {
      durationCount.value = 1; durationUnit.value = 'YEAR'
    } else if (props.membership.billingCycle === 'QUARTERLY') {
      durationCount.value = 3; durationUnit.value = 'MONTH'
    } else if (props.membership.billingCycle === 'CUSTOM') {
      durationCount.value = Math.max(1, props.membership.cycleDays || 30); durationUnit.value = 'DAY'
    } else {
      durationCount.value = 1; durationUnit.value = 'MONTH'
    }

    const nextCurrency = last?.currency || 'CNY'
    Object.assign(form, {
      recordType: defType,
      planName: last?.planName || '',
      platformId: last?.platformId ?? null,
      purchaseDate: today,
      activatedDate: today,
      extendsPeriod: false,
      isEnabled: true,
      applyToExpireDate: true,
      periodStart: props.membership.billingType === 'RECURRING' ? baseStart : null,
      periodEnd:
        props.membership.billingType === 'RECURRING'
          ? calcExpireByDuration(baseStart, durationCount.value, durationUnit.value)
          : null,
      originalAmount: last?.originalAmount ?? null,
      currency: nextCurrency,
      exchangeRate: nextCurrency !== 'CNY' && last?.exchangeRate != null ? Number(last.exchangeRate) : null,
      amountCny: nextCurrency !== 'CNY' ? (last?.amountCny ?? null) : null,
      orderNo: '',
      purchaseUrl: '',
      notes: '',
      resumeFromStopped: props.membership.manualStatus === 'STOPPED',
    })
    await nextTick()
    hydrating.value = false
    if (nextCurrency !== 'CNY' && form.exchangeRate == null) {
      void loadFxRate(nextCurrency)
    }
  },
)

async function submit() {
  saving.value = true
  try {
    syncPeriodEnd()
    if (isEditRecord.value && props.record) {
      await updateMembershipRecord(props.membership.id, props.record.id, {
        recordType: form.recordType,
        planName: form.planName || null,
        platformId: form.platformId ?? null,
        purchaseDate: form.purchaseDate || null,
        extendsPeriod: props.membership.billingType === 'RECURRING' && form.recordType === 'UPGRADE' ? form.extendsPeriod : false,
        isEnabled: isRecurringPeriodType.value ? form.isEnabled : true,
        activatedDate: showPeriodFields.value ? (form.activatedDate || form.purchaseDate || null) : null,
        billingCycleSnapshot: isRecurringPeriodType.value ? currentCycleSnapshot.value : null,
        periodDays: isRecurringPeriodType.value && !form.isEnabled ? estimatedDurationDays.value : undefined,
        periodStart: showPeriodFields.value ? (form.periodStart || null) : null,
        periodEnd: showPeriodFields.value ? (form.periodEnd || null) : null,
        originalAmount: form.originalAmount ?? null,
        currency: form.currency,
        exchangeRate: form.currency === 'CNY' ? null : (form.exchangeRate ?? null),
        amountCny: form.currency === 'CNY' ? null : (form.amountCny ?? null),
        orderNo: form.orderNo || null,
        purchaseUrl: form.purchaseUrl || null,
        notes: form.notes || null,
      })
      ElMessage.success('流水已更新')
    } else {
      await createMembershipRecord(props.membership.id, {
        clientRequestId: newClientRequestId(),
        recordType: form.recordType,
        planName: form.planName || null,
        platformId: form.platformId ?? null,
        purchaseDate: form.purchaseDate || null,
        extendsPeriod: props.membership.billingType === 'RECURRING' && form.recordType === 'UPGRADE' ? form.extendsPeriod : false,
        isEnabled: isRecurringPeriodType.value ? form.isEnabled : true,
        activatedDate: showPeriodFields.value ? (form.activatedDate || form.purchaseDate || null) : null,
        billingCycleSnapshot: isRecurringPeriodType.value ? currentCycleSnapshot.value : null,
        periodDays: isRecurringPeriodType.value && !form.isEnabled ? estimatedDurationDays.value : null,
        applyToExpireDate: isRecurringPeriodType.value && form.isEnabled ? form.applyToExpireDate : true,
        periodStart: showPeriodFields.value ? (form.periodStart || null) : null,
        periodEnd: showPeriodFields.value ? (form.periodEnd || null) : null,
        originalAmount: form.originalAmount ?? null,
        currency: form.currency,
        exchangeRate: form.currency === 'CNY' ? undefined : (form.exchangeRate ?? null),
        amountCny: form.currency === 'CNY' ? undefined : (form.amountCny ?? null),
        orderNo: form.orderNo || null,
        purchaseUrl: form.purchaseUrl || null,
        notes: form.notes || null,
        expectedCurrentExpireDate:
          form.recordType === 'RENEWAL' && form.isEnabled ? (props.membership.currentExpireDate ?? null) : undefined,
        resumeFromStopped: form.resumeFromStopped || undefined,
        updateRenewalIntent: form.resumeFromStopped ? 'PLANNED' : undefined,
      })
      ElMessage.success('记录已保存')
    }
    emit('saved')
    emit('update:open', false)
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.prefill-tip { padding: 10px 14px; border-radius: 12px; background: #eef4ff; color: #2563eb; font-size: 12px; font-weight: 600; }
.resume-box { padding: 8px 12px; border-radius: 12px; background: var(--dl-accent-soft); }
.duration-inline { display: flex; gap: 8px; width: 100%; }
.calc-expire-hint { margin: 6px 0 0; font-size: 11.5px; color: var(--dl-text-secondary); }
.calc-expire-hint strong { color: var(--dl-text); font-family: var(--dl-font-mono); }
.fx-input-wrap { display: flex; align-items: center; gap: 8px; width: 100%; }
.fx-refresh-btn { flex: none; height: 32px; padding: 0 10px; border-radius: 999px; border: 1px solid #d5dacd; background: #fff; color: var(--dl-text); font-size: 11.5px; font-weight: 600; cursor: pointer; white-space: nowrap; }
.fx-refresh-btn:hover:not(:disabled) { border-color: var(--dl-black); background: var(--dl-lime); }
.fx-refresh-btn:disabled { opacity: .6; cursor: not-allowed; }
.fx-hint { margin: 5px 0 0; font-size: 11px; color: var(--dl-muted); }
.dl-icon-option { display: inline-flex; align-items: center; gap: 8px; }
.enable-row { display: flex; justify-content: space-between; align-items: center; gap: 12px; padding: 10px 14px; border-radius: 12px; background: var(--dl-bg); border: 1px solid #e4e8de; margin-bottom: 12px; }
.enable-copy { min-width: 0; }
.enable-copy strong { display: block; font-size: 13px; }
.enable-copy span { display: block; font-size: 11px; color: var(--dl-muted); margin-top: 2px; }
.apply-expire-cell { display: flex; flex-direction: column; justify-content: center; padding-top: 18px; }
</style>
