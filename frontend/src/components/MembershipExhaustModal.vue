<template>
  <el-dialog
    :model-value="open"
    :title="`标记用完 · ${membership.name}`"
    width="460px"
    class="dl-dialog"
    destroy-on-close
    @update:model-value="(val: boolean) => emit('update:open', val)"
  >
    <el-form label-position="top" class="dialog-form">
      <el-form-item v-if="!fixedRecordId && activeQuotas.length > 1" label="选择要标记用完的充值记录 *">
        <el-select v-model="selectedRecordId" style="width: 100%">
          <el-option
            v-for="r in activeQuotas"
            :key="r.id"
            :label="`#${r.id} · ${r.purchaseDate || '无日期'} · ${r.planName || '充值'} (¥${r.amountCny ?? '—'})`"
            :value="r.id"
          />
        </el-select>
      </el-form-item>

      <div v-if="targetRecord" class="quota-pill">
        <span>已选流水：#{{ targetRecord.id }} · 购入 {{ targetRecord.purchaseDate || '无日期' }} · ¥{{ targetRecord.amountCny ?? '—' }}</span>
      </div>

      <el-form-item label="回溯用完日期（≥ 购入日 且 ≤ 今天）">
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

      <p class="hint-text">当名下所有充值额度均已标记用完，主档状态将自动切换为「已用完」；撤销或再次充值后自动恢复「使用中」。</p>
    </el-form>

    <template #footer>
      <button type="button" class="dl-btn-cancel" @click="emit('update:open', false)">取消</button>
      <button type="button" class="dl-btn-save" :disabled="saving || !selectedRecordId" @click="submit">
        {{ saving ? '保存中…' : '确认用完' }}
      </button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { exhaustMembershipRecord } from '@/api/memberships'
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

const todayIso = () => new Date().toISOString().slice(0, 10)
const selectedRecordId = ref<number | null>(null)
const exhaustedDate = ref<string>(todayIso())
const saving = ref(false)

const activeQuotas = computed(() =>
  (props.membership.records || [])
    .filter(r => (r.recordType === 'INITIAL' || r.recordType === 'TOPUP') && !r.exhaustedDate)
    .sort((a, b) => (a.purchaseDate || '').localeCompare(b.purchaseDate || '')),
)

const targetRecord = computed(() =>
  (props.membership.records || []).find(r => r.id === selectedRecordId.value) || null,
)

watch(
  () => props.open,
  (val) => {
    if (!val) return
    exhaustedDate.value = todayIso()
    selectedRecordId.value = props.fixedRecordId ?? activeQuotas.value[0]?.id ?? null
  },
)

const disableDate = (date: Date) => {
  const iso = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
  if (iso > todayIso()) return true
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
    await exhaustMembershipRecord(props.membership.id, selectedRecordId.value, exhaustedDate.value)
    ElMessage.success('已标记用完日期')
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
.quota-pill { padding: 8px 12px; border-radius: 10px; background: var(--dl-accent-soft); font-size: 12px; font-weight: 600; color: var(--dl-black); }
.preview-card { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; padding: 14px 16px; border-radius: 14px; background: var(--dl-bg); border: 1px solid #e5e8e0; }
.preview-card span { display: block; font-size: 11px; color: var(--dl-muted); margin-bottom: 4px; }
.preview-card strong { font-size: 13px; color: var(--dl-text); }
.hint-text { margin: 0; font-size: 11px; color: var(--dl-muted); line-height: 1.5; }
</style>
