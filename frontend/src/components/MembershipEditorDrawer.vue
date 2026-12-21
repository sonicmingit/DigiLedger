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
        <p v-if="isEdit" class="field-tip">计费类型创建后锁定，不可变更。</p>

        <div class="form-grid" style="margin-top: 14px">
          <el-form-item label="会员 / 软件名称 *">
            <el-input v-model.trim="form.name" maxlength="200" placeholder="如 GPT Plus、DeepSeek API、Quicker" />
          </el-form-item>
          <el-form-item label="独立分类">
            <el-select v-model="form.categoryId" clearable placeholder="选择分类">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item>
        </div>

        <div v-if="form.billingType === 'RECURRING'" class="form-grid">
          <el-form-item label="计费周期 *">
            <el-select v-model="form.billingCycle">
              <el-option label="月付" value="MONTHLY" />
              <el-option label="季付" value="QUARTERLY" />
              <el-option label="年付" value="YEARLY" />
              <el-option label="自定义天数" value="CUSTOM" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.billingCycle === 'CUSTOM'" label="自定义周期天数 *">
            <el-input-number v-model="form.cycleDays" :min="1" :max="3650" controls-position="right" style="width: 100%" />
          </el-form-item>
          <el-form-item v-else-if="!isEdit" label="续费意向">
            <el-select v-model="form.renewalIntent">
              <el-option label="计划续费" value="PLANNED" />
              <el-option label="自动续费" value="AUTO_RENEW" />
              <el-option label="到期不续" value="DO_NOT_RENEW" />
            </el-select>
          </el-form-item>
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
          <el-form-item label="长效有效期备注（可选）">
            <el-date-picker v-model="form.longTermUntil" type="date" value-format="YYYY-MM-DD" placeholder="如 2035-01-01，不参与提醒" style="width: 100%" />
          </el-form-item>
          <div />
        </div>

        <div v-if="form.billingType === 'RECURRING'" class="form-grid">
          <el-form-item label="到期提醒开关">
            <el-switch v-model="form.remindEnabled" active-text="开启提醒" inactive-text="静音" />
          </el-form-item>
          <el-form-item label="单独提醒天数（留空跟随全局）">
            <el-input-number v-model="form.remindDays" :min="1" :max="365" placeholder="默认跟随全局" controls-position="right" style="width: 100%" />
          </el-form-item>
        </div>
      </div>

      <div class="dl-modal-card" style="margin-top: 14px">
        <div class="section-heading" style="margin-bottom: 10px">
          <div>
            <strong>软件图标</strong>
            <span>常用软件预设或自定义上传（OSS），与品牌图标方式一致</span>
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
            <strong>账号与授权（可选）</strong>
            <span>请勿填写登录密码、验证码或 API Key</span>
          </div>
        </div>
        <el-form-item label="账号 / 登录方式提示（仅详情可见）">
          <el-input v-model.trim="form.accountHint" maxlength="200" placeholder="如 主邮箱 Google 登录、微信扫码" />
        </el-form-item>
        <el-form-item :label="isEdit ? '更新激活码（留空保留原值，勾选清空）' : '激活码（AES-256-GCM 加密存储）'">
          <div class="license-row">
            <el-input
              v-model="form.licenseKey"
              :disabled="clearLicense"
              type="password"
              show-password
              autocomplete="new-password"
              placeholder="输入后服务端加密保存，列表不展示"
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
          <el-input v-model="form.notes" type="textarea" :rows="2" maxlength="10000" placeholder="支持 Markdown（禁用原始 HTML）" />
        </el-form-item>
      </div>

      <!-- 新建时可选携带首笔消费流水 -->
      <div v-if="!isEdit" class="dl-modal-card" style="margin-top: 14px">
        <div class="section-heading" style="margin-bottom: 10px">
          <div>
            <strong>同时记录首笔购买</strong>
            <span>外币未填汇率时留空即可，绝不会默认按 1 折算</span>
          </div>
          <el-switch v-model="includeInitial" />
        </div>
        <template v-if="includeInitial">
          <div class="form-grid">
            <el-form-item label="套餐 / 版本描述">
              <el-input v-model.trim="rec.planName" maxlength="200" placeholder="如 月付 Plus / 50元 API 额度" />
            </el-form-item>
            <el-form-item label="购买平台">
              <el-select v-model="rec.platformId" clearable placeholder="选择平台">
                <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id" />
              </el-select>
            </el-form-item>
          </div>
          <div class="form-grid">
            <el-form-item :label="form.billingType === 'ONE_TIME' ? '购入日期 *' : '购买日期'">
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
            <el-form-item label="汇率（可留空待补）">
              <el-input-number v-model="rec.exchangeRate" :min="0.000001" :precision="6" controls-position="right" style="width: 100%" />
            </el-form-item>
            <el-form-item label="折算 CNY（可留空待补）">
              <el-input-number v-model="rec.amountCny" :min="0" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
          </div>
          <div v-if="form.billingType === 'RECURRING'" class="form-grid">
            <el-form-item label="权益开始日（含当日）">
              <el-date-picker v-model="rec.periodStart" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
            <el-form-item label="最后有效日（含当日）">
              <el-date-picker v-model="rec.periodEnd" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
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
import { createMembership, updateMembership } from '@/api/memberships'
import {
  newClientRequestId,
  type MembershipBillingCycle,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipRenewalIntent,
} from '@/types/membership'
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
  { value: 'PERMANENT', label: '永久买断' },
  { value: 'RECURRING', label: '周期会员' },
  { value: 'ONE_TIME', label: '一次性购入' },
]
const currencies = ['CNY', 'USD', 'HKD', 'EUR', 'JPY', 'GBP', 'SGD', 'TWD']
const todayStr = () => new Date().toISOString().slice(0, 10)

const isEdit = computed(() => Boolean(props.detail?.id))
const sessionKey = computed(() => `membership-${props.detail?.id || 'new'}-${props.open}`)
const saving = ref(false)
const includeInitial = ref(true)
const clearLicense = ref(false)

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

watch(
  () => props.open,
  (val) => {
    if (!val) return
    clearLicense.value = false
    if (props.detail) {
      const d = props.detail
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
      Object.assign(rec, {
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
      ElMessage.success('会员档案已更新')
      emit('saved', props.detail.id)
      emit('update:open', false)
    } else {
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
        renewalIntent: form.billingType === 'RECURRING' ? form.renewalIntent : 'NONE',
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
.field-tip { margin: 8px 0 0; font-size: 11px; color: var(--dl-muted); }
.license-row { display: flex; align-items: center; gap: 10px; width: 100%; }
.money-inline { display: flex; gap: 8px; width: 100%; }
</style>
