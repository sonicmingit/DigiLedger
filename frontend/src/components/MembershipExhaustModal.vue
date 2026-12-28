<template>
  <el-dialog
    :model-value="open"
    :title="`标记用完 · ${membership.name}`"
    width="468px"
    class="dl-dialog"
    destroy-on-close
    @update:model-value="(val: boolean) => emit('update:open', val)"
  >
    <el-form label-position="top" class="dialog-form">
      <el-form-item v-if="!fixedRecordId && activeQuotas.length > 1" label="选择充值记录" required>
        <el-select v-model="selectedRecordId" style="width: 100%">
          <el-option
            v-for="r in activeQuotas"
            :key="r.id"
            :label="`${r.purchaseDate || '无日期'} · ${r.planName || '充值'} · ¥${r.amountCny ?? '—'}`"
            :value="r.id"
          />
        </el-select>
      </el-form-item>

      <div v-if="targetRecord" class="quota-pill">
        <span>
          已选充值：{{ targetRecord.purchaseDate || '无日期' }}
          <template v-if="targetRecord.planName"> · {{ targetRecord.planName }}</template>
          · ¥{{ targetRecord.amountCny != null ? Number(targetRecord.amountCny).toFixed(2) : '—' }}
          <template v-if="targetRecord.currency !== 'CNY' && targetRecord.originalAmount != null">
            （{{ targetRecord.originalAmount }} {{ targetRecord.currency }}）
          </template>
        </span>
      </div>

      <el-form-item label="回溯用完日期" required>
        <el-date-picker
          v-model="exhaustedDate"
          type="date"
          value-format="YYYY-MM-DD"
          :disabled-date="disableDate"
          style="width: 100%"
        />
      </el-form-item>

      <div v-if="preview" class="preview-card">
        <div>
          <span>持续天数</span>
          <strong>{{ preview.days === 0 ? '当日用完（按 1 天估算）' : `${preview.days} 天` }}</strong>
        </div>
        <div>
          <span>折算日均 / 月均</span>
          <strong>{{ preview.avgText }}</strong>
        </div>
      </div>

      <div class="balance-preview-card">
        <div class="bp-row">
          <span>当前余额</span>
          <strong class="mono">{{ money(currentBalance) }}</strong>
        </div>
        <div class="bp-row">
          <span>本笔扣减</span>
          <strong class="mono">- {{ money(recordAmountCny) }}</strong>
        </div>
        <div class="bp-row highlight">
          <span>{{ isLastActive ? '全部用完 · 自动归零' : '建议扣减后余额' }}</span>
          <strong class="mono">{{ money(suggestedBalance) }}</strong>
        </div>
      </div>

      <el-form-item label="扣减后最终余额（人民币 CNY，可微调，最低 0）">
        <el-input-number
          v-model="finalBalance"
          :min="0"
          :precision="2"
          :step="1"
          controls-position="right"
          style="width: 100%"
        />
        <p v-if="fxBalanceHint" class="fx-sub-hint">{{ fxBalanceHint }}</p>
      </el-form-item>

      <p class="hint-text">当名下所有充值额度均已标记用完，主档状态将自动切换为「已用完」；撤销或再次充值后自动恢复「使用中」。</p>
    </el-form>

    <template #footer>
      <button type="button" class="dl-btn-cancel" @click="emit('update:open', false)">取消</button>
      <button type="button" class="dl-btn-save" :disabled="saving || !selectedRecordId" @click="submit">
        {{ saving ? '保存中…' : '确认用完并更新余额' }}
      </button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { exhaustMembershipRecord } from '@/api/memberships'
import { formatLocalDate, todayLocalIso } from '@/utils/date'
import type { MembershipDetail } from '@/types/membership'

const props = defineProps<{
  open: boolean
  membership: MembershipDetail
  fixedRecordId?: number | null
}>()
const emit = defineEmits<{
  'update:open': [v: boolean]
  saved: []
}>()

const selectedRecordId = ref<number | null>(null)
const exhaustedDate = ref<string>(todayLocalIso())
const finalBalance = ref<number>(0)
const saving = ref(false)

const money = (v = 0) => `¥ ${Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`

const activeQuotas = computed(() =>
  (props.membership.records || [])
    .filter(r => (r.recordType === 'INITIAL' || r.recordType === 'TOPUP') && !r.exhaustedDate)
    .sort((a, b) => (a.purchaseDate || '').localeCompare(b.purchaseDate || '')),
)

const targetRecord = computed(() =>
  (props.membership.records || []).find(r => r.id === selectedRecordId.value) || null,
)

const currentBalance = computed(() => Math.max(0, Number(props.membership.remainingBalance ?? 0)))
const recordAmountCny = computed(() => Math.max(0, Number(targetRecord.value?.amountCny ?? 0)))
const isLastActive = computed(() =>
  activeQuotas.value.length === 1 && activeQuotas.value[0]?.id === selectedRecordId.value,
)
const suggestedBalance = computed(() =>
  isLastActive.value ? 0 : Number(Math.max(0, currentBalance.value - recordAmountCny.value).toFixed(2)),
)

const fxBalanceHint = computed(() => {
  const cur = props.membership.balanceCurrency
  const rate = props.membership.balanceExchangeRate
  if (!cur || cur === 'CNY' || !rate || rate <= 0) return ''
  const approx = (Math.max(0, Number(finalBalance.value || 0)) / rate).toFixed(2)
  return `约合 ${approx} ${cur}（按参考汇率 ${Number(Number(rate).toFixed(4)).toString()}）`
})

watch(
  () => props.open,
  (val) => {
    if (!val) return
    exhaustedDate.value = todayLocalIso()
    selectedRecordId.value = props.fixedRecordId ?? activeQuotas.value[0]?.id ?? null
    finalBalance.value = suggestedBalance.value
  },
)

watch(
  () => selectedRecordId.value,
  () => {
    if (props.open) {
      finalBalance.value = suggestedBalance.value
    }
  },
)

const disableDate = (date: Date) => {
  const iso = formatLocalDate(date)
  if (iso > todayLocalIso()) return true
  const buy = targetRecord.value?.purchaseDate
  return Boolean(buy && iso < buy)
}

const preview = computed(() => {
  const r = targetRecord.value
  if (!r?.purchaseDate || !exhaustedDate.value) return null
  const start = new Date(`${r.purchaseDate}T00:00:00`).getTime()
  const end = new Date(`${exhaustedDate.value}T00:00:00`).getTime()
  const days = Math.round((end - start) / 86400000)
  if (days < 0) return null
  const denom = Math.max(1, days)
  const amount = r.amountCny
  const avgText = amount != null ? `¥ ${(amount / denom).toFixed(2)} / 天 · ¥ ${((amount / denom) * 30).toFixed(2)} / 月` : '暂无 CNY 金额'
  return { days, avgText }
})

async function submit() {
  if (!selectedRecordId.value || !exhaustedDate.value) return
  saving.value = true
  try {
    const nextBal = Math.max(0, Number(finalBalance.value ?? 0))
    await exhaustMembershipRecord(props.membership.id, selectedRecordId.value, exhaustedDate.value, nextBal)
    ElMessage.success('已标记用完并更新余额')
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
.quota-pill { padding: 8px 12px; border-radius: 10px; background: var(--dl-accent-soft); font-size: 12px; font-weight: 600; color: var(--dl-black); margin-bottom: 12px; }
.preview-card { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; padding: 12px 14px; border-radius: 14px; background: var(--dl-bg); border: 1px solid #e5e8e0; margin-bottom: 12px; }
.preview-card span { display: block; font-size: 11px; color: var(--dl-muted); margin-bottom: 4px; }
.preview-card strong { font-size: 13px; color: var(--dl-text); }
.balance-preview-card { padding: 12px 14px; border-radius: 14px; background: #fff; border: 1px solid #e3e7dc; margin-bottom: 12px; }
.bp-row { display: flex; justify-content: space-between; align-items: center; padding: 3px 0; font-size: 12.5px; color: var(--dl-text-secondary); }
.bp-row strong { color: var(--dl-text); font-variant-numeric: tabular-nums; }
.bp-row.highlight { margin-top: 4px; padding-top: 6px; border-top: 1px dashed #e5e8e0; }
.bp-row.highlight strong { color: #167a3f; font-size: 14px; }
.fx-sub-hint { margin: 5px 0 0; font-size: 11.5px; color: var(--dl-muted); }
.hint-text { margin: 0; font-size: 11px; color: var(--dl-muted); line-height: 1.5; }
</style>
