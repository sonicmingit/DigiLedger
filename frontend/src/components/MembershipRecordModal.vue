<template>
  <el-dialog
    :model-value="open"
    :title="modalTitle"
    width="520px"
    class="dl-dialog"
    destroy-on-close
    @update:model-value="(val: boolean) => emit('update:open', val)"
  >
    <el-form label-position="top" class="dialog-form">
      <div v-if="isRenewPrefill" class="prefill-tip">
        <span>已自动衔接上期最后有效日 {{ membership.currentExpireDate }} → 本期从 {{ form.periodStart }} 起</span>
      </div>

      <div class="dialog-grid">
        <el-form-item label="流水类型">
          <el-select v-model="form.recordType">
            <el-option v-for="opt in allowedRecordTypes" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="购买平台">
          <el-select v-model="form.platformId" clearable placeholder="选择平台">
            <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id" />
          </el-select>
        </el-form-item>
      </div>

      <el-form-item label="套餐 / 版本 / 额度描述">
        <el-input v-model.trim="form.planName" maxlength="200" placeholder="如 续费 1 个月 / 50元 API 额度" />
      </el-form-item>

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
        <el-form-item label="汇率（可留空待补）">
          <el-input-number v-model="form.exchangeRate" :min="0.000001" :precision="6" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="折算 CNY（可留空待补）">
          <el-input-number v-model="form.amountCny" :min="0" :precision="2" controls-position="right" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-if="showPeriodFields" class="dialog-grid">
        <el-form-item label="开始日期（含当日）">
          <el-date-picker v-model="form.periodStart" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="最后有效日（含当日）">
          <el-date-picker v-model="form.periodEnd" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </div>

      <div v-if="membership.billingType === 'RECURRING' && (membership.manualStatus === 'STOPPED' || membership.renewalIntent === 'DO_NOT_RENEW' || membership.renewalIntent === 'STOPPED')" class="resume-box">
        <el-checkbox v-model="form.resumeFromStopped">同时恢复为「使用中 / 计划续费」</el-checkbox>
      </div>

      <el-form-item label="订单号（可选）">
        <el-input v-model.trim="form.orderNo" maxlength="100" />
      </el-form-item>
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
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createMembershipRecord } from '@/api/memberships'
import {
  newClientRequestId,
  type MembershipDetail,
  type MembershipRecordType,
} from '@/types/membership'
import type { PlatformItem } from '@/types'

const props = defineProps<{
  open: boolean
  membership: MembershipDetail
  platforms: PlatformItem[]
}>()
const emit = defineEmits<{
  'update:open': [v: boolean]
  saved: []
}>()

const currencies = ['CNY', 'USD', 'HKD', 'EUR', 'JPY', 'GBP', 'SGD', 'TWD']
const saving = ref(false)
const todayIso = () => new Date().toISOString().slice(0, 10)
const addDays = (iso: string, days: number) => {
  const d = new Date(`${iso}T00:00:00`)
  d.setDate(d.getDate() + days)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const calcEndDate = (startIso: string, cycle: string, customDays?: number | null) => {
  const d = new Date(`${startIso}T00:00:00`)
  if (cycle === 'MONTHLY') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setMonth(d.getMonth() + 1)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay))
  } else if (cycle === 'QUARTERLY') {
    d.setMonth(d.getMonth() + 3)
  } else if (cycle === 'YEARLY') {
    d.setFullYear(d.getFullYear() + 1)
  } else {
    d.setDate(d.getDate() + Math.max(1, customDays || 30))
  }
  d.setDate(d.getDate() - 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const form = reactive<{
  recordType: MembershipRecordType
  planName: string
  platformId?: number | null
  purchaseDate: string | null
  periodStart: string | null
  periodEnd: string | null
  originalAmount?: number | null
  currency: string
  exchangeRate?: number | null
  amountCny?: number | null
  orderNo: string
  notes: string
  resumeFromStopped: boolean
}>({
  recordType: 'RENEWAL',
  planName: '',
  platformId: null,
  purchaseDate: todayIso(),
  periodStart: null,
  periodEnd: null,
  originalAmount: null,
  currency: 'CNY',
  exchangeRate: null,
  amountCny: null,
  orderNo: '',
  notes: '',
  resumeFromStopped: false,
})

const allowedRecordTypes = computed(() => {
  if (props.membership.billingType === 'RECURRING') {
    return [
      { value: 'RENEWAL' as const, label: '续费' },
      { value: 'UPGRADE' as const, label: '升级/补差' },
      { value: 'GIFT' as const, label: '赠送/兑换' },
    ]
  }
  if (props.membership.billingType === 'ONE_TIME') {
    return [
      { value: 'TOPUP' as const, label: '充值/额度' },
      { value: 'GIFT' as const, label: '赠送/兑换' },
    ]
  }
  return [
    { value: 'UPGRADE' as const, label: '版本升级' },
    { value: 'GIFT' as const, label: '赠送/兑换' },
  ]
})

const modalTitle = computed(() => {
  if (props.membership.billingType === 'RECURRING') return `续费 · ${props.membership.name}`
  if (props.membership.billingType === 'ONE_TIME') return `充值额度 · ${props.membership.name}`
  return `追加记录 · ${props.membership.name}`
})

const showPeriodFields = computed(
  () => props.membership.billingType === 'RECURRING' && form.recordType !== 'UPGRADE',
)

const isRenewPrefill = computed(
  () => props.membership.billingType === 'RECURRING' && Boolean(props.membership.currentExpireDate) && props.membership.currentExpireDate! >= todayIso(),
)

watch(
  () => props.open,
  (val) => {
    if (!val) return
    const last = props.membership.records?.[0]
    const today = todayIso()
    const defType: MembershipRecordType =
      props.membership.billingType === 'RECURRING'
        ? 'RENEWAL'
        : props.membership.billingType === 'ONE_TIME'
          ? 'TOPUP'
          : 'UPGRADE'
    const baseStart =
      props.membership.currentExpireDate && props.membership.currentExpireDate >= today
        ? addDays(props.membership.currentExpireDate, 1)
        : today
    Object.assign(form, {
      recordType: defType,
      planName: last?.planName || '',
      platformId: last?.platformId ?? null,
      purchaseDate: today,
      periodStart: props.membership.billingType === 'RECURRING' ? baseStart : null,
      periodEnd:
        props.membership.billingType === 'RECURRING'
          ? calcEndDate(baseStart, props.membership.billingCycle, props.membership.cycleDays)
          : null,
      originalAmount: last?.originalAmount ?? null,
      currency: last?.currency || 'CNY',
      exchangeRate: last?.currency && last.currency !== 'CNY' ? (last.exchangeRate ?? null) : null,
      amountCny: last?.currency && last.currency !== 'CNY' ? (last.amountCny ?? null) : null,
      orderNo: '',
      notes: '',
      resumeFromStopped: props.membership.manualStatus === 'STOPPED',
    })
  },
)

async function submit() {
  saving.value = true
  try {
    await createMembershipRecord(props.membership.id, {
      clientRequestId: newClientRequestId(),
      recordType: form.recordType,
      planName: form.planName || null,
      platformId: form.platformId ?? null,
      purchaseDate: form.purchaseDate || null,
      periodStart: showPeriodFields.value ? (form.periodStart || null) : null,
      periodEnd: showPeriodFields.value ? (form.periodEnd || null) : null,
      originalAmount: form.originalAmount ?? null,
      currency: form.currency,
      exchangeRate: form.currency === 'CNY' ? undefined : (form.exchangeRate ?? null),
      amountCny: form.currency === 'CNY' ? undefined : (form.amountCny ?? null),
      orderNo: form.orderNo || null,
      notes: form.notes || null,
      expectedCurrentExpireDate:
        form.recordType === 'RENEWAL' ? (props.membership.currentExpireDate ?? null) : undefined,
      resumeFromStopped: form.resumeFromStopped || undefined,
      updateRenewalIntent: form.resumeFromStopped ? 'PLANNED' : undefined,
    })
    ElMessage.success('记录已保存')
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
</style>
