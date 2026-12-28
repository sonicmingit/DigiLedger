export type MembershipBillingType = 'PERMANENT' | 'RECURRING' | 'ONE_TIME' | 'RECHARGE'
export type MembershipBillingCycle = 'NONE' | 'MONTHLY' | 'QUARTERLY' | 'YEARLY' | 'CUSTOM'
export type MembershipStatus = 'ACTIVE' | 'EXPIRED' | 'EXHAUSTED' | 'STOPPED' | 'LOST'
export type MembershipManualStatus = 'STOPPED' | 'LOST'
export type MembershipRenewalIntent = 'NONE' | 'AUTO_RENEW' | 'PLANNED' | 'DO_NOT_RENEW' | 'STOPPED'
export type MembershipRecordType = 'INITIAL' | 'RENEWAL' | 'UPGRADE' | 'TOPUP' | 'GIFT'
export type MembershipExpireLevel = 'OVERDUE' | 'URGENT' | 'SOON_30' | 'SOON_90' | 'NORMAL' | 'MUTED'
export type MembershipExpireBucket = 'OVERDUE' | 'WITHIN_7' | 'WITHIN_30' | 'WITHIN_90' | 'LONG_TERM'

export interface MembershipCategory {
  id: number
  code: string
  name: string
  color?: string | null
  sort: number
  membershipCount?: number
  totalSpendCny?: number
}

export interface MembershipUsePlatform {
  id: number
  code: string
  name: string
  icon?: string | null
  iconUrl?: string | null
  sort: number
}

export interface MembershipAttachment {
  id: number
  bizType: string
  bizId: number
  fileName?: string
  url: string
  fileType?: string
  fileSize?: number
}

export interface MembershipRecordItem {
  id: number
  membershipId: number
  recordType: MembershipRecordType
  planName?: string | null
  platformId?: number | null
  platformName?: string | null
  purchaseDate?: string | null
  periodStart?: string | null
  periodEnd?: string | null
  periodDays?: number | null
  billingCycleSnapshot?: MembershipBillingCycle | null
  extendsPeriod?: boolean
  isEnabled?: boolean
  activatedDate?: string | null
  exhaustedDate?: string | null
  isOngoing?: boolean | null
  durationDays?: number | null
  avgDailySpendCny?: number | null
  avgMonthlySpendCny?: number | null
  originalAmount?: number | null
  currency: string
  exchangeRate?: number | null
  amountCny?: number | null
  orderNo?: string | null
  purchaseUrl?: string | null
  notes?: string | null
  attachments?: MembershipAttachment[]
}

export interface MembershipOneTimeStats {
  quotaCount: number
  exhaustedCount: number
  activeQuotaCount: number
  avgExhaustDays?: number | null
  weightedMonthlySpendCny?: number | null
}

/** 列表项 DTO（严格不含 accountHint 与任何激活码字段） */
export interface MembershipListItem {
  id: number
  name: string
  categoryId?: number | null
  categoryName?: string | null
  categoryColor?: string | null
  billingType: MembershipBillingType
  billingCycle: MembershipBillingCycle
  status: MembershipStatus
  manualStatus?: MembershipManualStatus | null
  renewalIntent: MembershipRenewalIntent
  usePlatform?: string | null
  seatLimit?: string | null
  icon?: string | null
  iconUrl?: string | null
  firstPurchaseDate?: string | null
  currentExpireDate?: string | null
  longTermUntil?: string | null
  remainingBalance?: number | null
  balanceCurrency?: string | null
  balanceExchangeRate?: number | null
  daysRemaining?: number | null
  expireLevel: MembershipExpireLevel
  isRemindEligible: boolean
  remindEnabled: boolean
  effectiveRemindDays: number
  totalSpendCny: number
  recordCount: number
  pendingFxRecordCount: number
  missingAmountRecordCount: number
  useMonths?: number | null
  updatedAt?: string | null
}

export type MembershipQuickProvider = string
export type MembershipLoginPresetType = 'ACCOUNT' | 'EMAIL' | 'PHONE'

export interface MembershipQuickLogin {
  id: number
  code: string
  name: string
  icon?: string | null
  iconUrl?: string | null
  color?: string | null
  sort: number
}

export interface MembershipLoginPreset {
  id: number
  presetType: MembershipLoginPresetType
  label?: string | null
  value: string
  sort: number
}

export const QUICK_PROVIDER_OPTIONS: ReadonlyArray<{ value: string; label: string; color: string; icon: string }> = [
  { value: 'WECHAT', label: '微信', color: '#07C160', icon: 'preset:quick-login/wechat' },
  { value: 'ALIPAY', label: '支付宝', color: '#1677FF', icon: 'preset:quick-login/alipay' },
  { value: 'GOOGLE', label: 'Google', color: '#4285F4', icon: 'preset:quick-login/google' },
  { value: 'GITHUB', label: 'GitHub', color: '#171915', icon: 'preset:quick-login/github' },
  { value: 'TELEGRAM', label: 'Telegram', color: '#26A5E4', icon: 'preset:quick-login/telegram' },
  { value: 'OTHER', label: '其他', color: '#6B7280', icon: 'preset:quick-login/other' },
]

export const QUICK_PROVIDER_LABEL: Record<string, string> = {
  WECHAT: '微信',
  ALIPAY: '支付宝',
  GOOGLE: 'Google',
  GITHUB: 'GitHub',
  TELEGRAM: 'Telegram',
  OTHER: '其他',
}

export const LOGIN_PRESET_TYPE_LABEL: Record<MembershipLoginPresetType, string> = {
  ACCOUNT: '账号',
  EMAIL: '邮箱',
  PHONE: '手机',
}

export interface MembershipDetail extends MembershipListItem {
  cycleDays?: number | null
  accountHint?: string | null
  loginAccount?: string | null
  loginEmail?: string | null
  loginPhone?: string | null
  quickLoginProviders?: MembershipQuickProvider[]
  quickLoginOther?: string | null
  hasLicenseKey: boolean
  licenseKeyMasked?: string | null
  websiteUrl?: string | null
  externalNoteUrl?: string | null
  description?: string | null
  notes?: string | null
  legacyFirstPurchaseDate?: string | null
  legacyExpireDate?: string | null
  remindDays?: number | null
  oneTimeStats?: MembershipOneTimeStats | null
  records: MembershipRecordItem[]
}

export interface MembershipPage {
  asOfDate: string
  total: number
  page: number
  pageSize: number
  items: MembershipListItem[]
}

export interface MembershipExpiringItem {
  id: number
  name: string
  categoryName?: string | null
  billingCycle: MembershipBillingCycle
  renewalIntent: MembershipRenewalIntent
  icon?: string | null
  iconUrl?: string | null
  currentExpireDate?: string | null
  daysRemaining: number
  expireLevel: MembershipExpireLevel
  lastAmountCny?: number | null
  lastCurrency?: string | null
  lastOriginalAmount?: number | null
}

export interface MembershipExpiringResponse {
  asOfDate: string
  defaultRemindDays: number
  noticeCount: number
  overdueCount: number
  urgentCount: number
  within30Count: number
  within90Count: number
  autoRenewUrgentCount: number
  items: MembershipExpiringItem[]
}

export interface MembershipAnnualTopItem {
  id: number
  name: string
  icon?: string | null
  iconUrl?: string | null
  billingType: MembershipBillingType
  recordCount: number
  spendCny: number
}

export interface MembershipAnnualAnalysis {
  year: number
  availableYears: number[]
  totalSpendCny: number
  prevYearSpendCny: number
  yoyChangeRate?: number | null
  recordCount: number
  membershipCount: number
  newMembershipCount: number
  renewalSpendCny: number
  initialSpendCny: number
  renewalSharePercent: number
  avgMonthlySpendCny: number
  topMemberships: MembershipAnnualTopItem[]
}

export interface MembershipSummary {
  asOfDate: string
  totalSpendCny: number
  undatedSpendCny: number
  undatedRecordCount: number
  totalMembershipCount: number
  activeCount: number
  expiredCount: number
  exhaustedCount: number
  stoppedCount: number
  lostCount: number
  missingAmountRecordCount: number
  pendingFxRecordCount: number
  noRecordMembershipCount: number
  estimatedMonthlyRecurringCny: number
  estimatedYearlyRecurringCny: number
  activePricedRecurringCount: number
  noticeCount: number
  within30Count: number
  within90Count: number
  byBillingType: Array<{ billingType: MembershipBillingType; count: number; totalSpendCny: number }>
  byCategory: Array<{
    categoryId: number | null
    categoryCode: string
    categoryName: string
    color?: string | null
    membershipCount: number
    totalSpendCny: number
  }>
  trend: Array<{ bucket: string; amountCny: number; recordCount: number }>
  annualAnalysis?: MembershipAnnualAnalysis | null
}

export interface MembershipPatchSnapshot {
  id: number
  status: MembershipStatus
  manualStatus?: MembershipManualStatus | null
  renewalIntent: MembershipRenewalIntent
  currentExpireDate?: string | null
  remainingBalance?: number | null
  updatedAt?: string | null
}

export interface MembershipSetting {
  defaultRemindDays: number
}

export interface MembershipListQuery {
  q?: string
  categoryId?: number | null
  billingType?: MembershipBillingType | ''
  status?: MembershipStatus | ''
  statusIn?: string
  renewalIntent?: MembershipRenewalIntent | ''
  platformId?: number | null
  expireBucket?: MembershipExpireBucket | ''
  withinDays?: number | null
  noticeOnly?: boolean
  includeOverdue?: boolean
  includeMuted?: boolean
  sortBy?: 'expireDate' | 'totalSpend' | 'firstPurchaseDate' | 'updatedAt'
  sortOrder?: 'asc' | 'desc'
  page?: number
  pageSize?: number
}

export interface MembershipRecordPayload {
  clientRequestId?: string
  recordType: MembershipRecordType
  planName?: string | null
  platformId?: number | null
  purchaseDate?: string | null
  periodStart?: string | null
  periodEnd?: string | null
  periodDays?: number | null
  billingCycleSnapshot?: MembershipBillingCycle | null
  extendsPeriod?: boolean
  isEnabled?: boolean
  activatedDate?: string | null
  applyToExpireDate?: boolean
  exhaustedDate?: string | null
  originalAmount?: number | null
  currency?: string
  exchangeRate?: number | null
  amountCny?: number | null
  orderNo?: string | null
  purchaseUrl?: string | null
  notes?: string | null
  expectedCurrentExpireDate?: string | null
  resumeFromStopped?: boolean
  updateRenewalIntent?: MembershipRenewalIntent
  isCorrection?: boolean
}

export interface MembershipCreatePayload {
  clientRequestId?: string
  name: string
  categoryId?: number | null
  billingType: MembershipBillingType
  billingCycle: MembershipBillingCycle
  cycleDays?: number | null
  renewalIntent?: MembershipRenewalIntent
  usePlatform?: string | null
  accountHint?: string | null
  loginAccount?: string | null
  loginEmail?: string | null
  loginPhone?: string | null
  quickLoginProviders?: MembershipQuickProvider[]
  quickLoginOther?: string | null
  seatLimit?: string | null
  icon?: string | null
  licenseKey?: string | null
  websiteUrl?: string | null
  externalNoteUrl?: string | null
  description?: string | null
  notes?: string | null
  legacyFirstPurchaseDate?: string | null
  legacyExpireDate?: string | null
  longTermUntil?: string | null
  remainingBalance?: number | null
  remindEnabled?: boolean
  remindDays?: number | null
  initialRecord?: MembershipRecordPayload
}

export const BILLING_TYPE_LABEL: Record<MembershipBillingType, string> = {
  PERMANENT: '买断',
  RECURRING: '周期',
  ONE_TIME: '单次',
  RECHARGE: '充值',
}

export const BILLING_CYCLE_LABEL: Record<MembershipBillingCycle, string> = {
  NONE: '—',
  MONTHLY: '月付',
  QUARTERLY: '季付',
  YEARLY: '年付',
  CUSTOM: '自定义',
}

export const STATUS_LABEL: Record<MembershipStatus, string> = {
  ACTIVE: '使用中',
  EXPIRED: '已过期',
  EXHAUSTED: '已用完',
  STOPPED: '已停用',
  LOST: '已丢失',
}

export const INTENT_LABEL: Record<MembershipRenewalIntent, string> = {
  NONE: '不适用',
  AUTO_RENEW: '自动续费',
  PLANNED: '计划续费',
  DO_NOT_RENEW: '到期不续',
  STOPPED: '已停订',
}

export const RECORD_TYPE_LABEL: Record<MembershipRecordType, string> = {
  INITIAL: '首次购买',
  RENEWAL: '续费',
  UPGRADE: '升级/补差',
  TOPUP: '充值/额度',
  GIFT: '赠送/兑换',
}

export const newClientRequestId = () =>
  typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
    ? crypto.randomUUID()
    : `req-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
