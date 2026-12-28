import { http } from './http'
import type {
  MembershipCategory,
  MembershipCreatePayload,
  MembershipDetail,
  MembershipExpiringResponse,
  MembershipListQuery,
  MembershipLoginPreset,
  MembershipLoginPresetType,
  MembershipPage,
  MembershipPatchSnapshot,
  MembershipQuickLogin,
  MembershipRecordPayload,
  MembershipRenewalIntent,
  MembershipSetting,
  MembershipSummary,
  MembershipUsePlatform,
} from '@/types/membership'

export const fetchMembershipCategories = (includeStats = false) =>
  http.get<MembershipCategory[]>('/membership-categories', { params: { includeStats } })

export const createMembershipCategory = (payload: {
  code: string
  name: string
  color?: string | null
  sort?: number
}) => http.post<number>('/membership-categories', payload)

export const updateMembershipCategory = (
  id: number,
  payload: { code?: string; name: string; color?: string | null; sort?: number },
) => http.put<void>(`/membership-categories/${id}`, payload)

export const deleteMembershipCategory = (id: number) =>
  http.delete<void>(`/membership-categories/${id}`)

export const fetchMembershipUsePlatforms = () =>
  http.get<MembershipUsePlatform[]>('/membership-use-platforms')

export const createMembershipUsePlatform = (payload: {
  code: string
  name: string
  icon?: string | null
  sort?: number
}) => http.post<number>('/membership-use-platforms', payload)

export const updateMembershipUsePlatform = (
  id: number,
  payload: { code: string; name: string; icon?: string | null; sort?: number },
) => http.put<void>(`/membership-use-platforms/${id}`, payload)

export const deleteMembershipUsePlatform = (id: number) =>
  http.delete<void>(`/membership-use-platforms/${id}`)

export const fetchMembershipQuickLogins = () =>
  http.get<MembershipQuickLogin[]>('/membership-quick-logins')

export const createMembershipQuickLogin = (payload: {
  code: string
  name: string
  icon?: string | null
  color?: string | null
  sort?: number
}) => http.post<number>('/membership-quick-logins', payload)

export const updateMembershipQuickLogin = (
  id: number,
  payload: { code: string; name: string; icon?: string | null; color?: string | null; sort?: number },
) => http.put<void>(`/membership-quick-logins/${id}`, payload)

export const deleteMembershipQuickLogin = (id: number) =>
  http.delete<void>(`/membership-quick-logins/${id}`)

export const fetchMemberships = (params: MembershipListQuery = {}) =>
  http.get<MembershipPage>('/memberships', { params })

export const fetchExpiringMemberships = (params?: {
  withinDays?: number
  includeOverdue?: boolean
  includeMuted?: boolean
  limit?: number
}) => http.get<MembershipExpiringResponse>('/memberships/expiring', { params })

export const fetchMembershipDetail = (id: number) =>
  http.get<MembershipDetail>(`/memberships/${id}`)

/** 显式 POST 揭示激活码明文（复用会话 CSRF + no-store + 服务端限流与审计） */
export const revealMembershipLicenseKey = (id: number) =>
  http.post<{ licenseKey: string | null }>(`/memberships/${id}/license-key/reveal`, {})

export const createMembership = (payload: MembershipCreatePayload) =>
  http.post<number>('/memberships', payload)

/** 局部/完整更新主档（三态清空；不可传入 billingType / manualStatus / renewalIntent） */
export const updateMembership = (id: number, payload: Record<string, unknown>) =>
  http.put<void>(`/memberships/${id}`, payload)

export const updateMembershipIntent = (id: number, renewalIntent: MembershipRenewalIntent) =>
  http.patch<MembershipPatchSnapshot>(`/memberships/${id}/intent`, { renewalIntent })

export const updateMembershipStatus = (id: number, status: 'ACTIVE' | 'STOPPED' | 'LOST') =>
  http.patch<MembershipPatchSnapshot>(`/memberships/${id}/status`, { status })

export const updateMembershipBalance = (
  id: number,
  remainingBalance: number,
  exhaustActiveRecords = false,
) =>
  http.patch<MembershipPatchSnapshot>(`/memberships/${id}/balance`, {
    remainingBalance,
    exhaustActiveRecords,
  })

export const deleteMembership = (id: number) =>
  http.delete<void>(`/memberships/${id}`)

export const createMembershipRecord = (membershipId: number, payload: MembershipRecordPayload) =>
  http.post<number>(`/memberships/${membershipId}/records`, payload)

export const updateMembershipRecord = (
  membershipId: number,
  recordId: number,
  payload: Record<string, unknown>,
) => http.put<void>(`/memberships/${membershipId}/records/${recordId}`, payload)

export const activateMembershipRecord = (
  membershipId: number,
  recordId: number,
  payload: {
    activatedDate: string
    periodDays?: number | null
    billingCycleSnapshot?: string | null
    periodEnd?: string | null
  },
) =>
  http.patch<MembershipPatchSnapshot>(
    `/memberships/${membershipId}/records/${recordId}/activate`,
    payload,
  )

export const exhaustMembershipRecord = (
  membershipId: number,
  recordId: number,
  exhaustedDate: string | null,
  remainingBalance?: number | null,
) => {
  const payload: Record<string, unknown> = { exhaustedDate }
  if (remainingBalance !== undefined) {
    payload.remainingBalance = remainingBalance
  }
  return http.patch<MembershipPatchSnapshot>(
    `/memberships/${membershipId}/records/${recordId}/exhaust`,
    payload,
  )
}

export const deleteMembershipRecord = (membershipId: number, recordId: number) =>
  http.delete<void>(`/memberships/${membershipId}/records/${recordId}`)

export const fetchMembershipSummary = (params?: {
  dateFrom?: string
  dateTo?: string
  categoryId?: number | null
  billingType?: string
  granularity?: 'month' | 'year'
  analysisYear?: number
}) => http.get<MembershipSummary>('/memberships/summary', { params })

export interface ExchangeRateResult {
  currency: string
  rate: number
  source: string
  updatedAt: string
}

export const fetchExchangeRate = (currency: string) =>
  http.get<ExchangeRateResult>('/memberships/exchange-rate', { params: { currency } })

export const fetchMembershipSettings = () =>
  http.get<MembershipSetting>('/settings/membership')

export const saveMembershipSettings = (payload: MembershipSetting) =>
  http.put<void>('/settings/membership', payload)

export const fetchMembershipLoginPresets = (type?: MembershipLoginPresetType) =>
  http.get<MembershipLoginPreset[]>('/settings/membership/login-presets', { params: type ? { type } : undefined })

export const createMembershipLoginPreset = (payload: {
  presetType: MembershipLoginPresetType
  label?: string | null
  value: string
  sort?: number
}) => http.post<number>('/settings/membership/login-presets', payload)

export const updateMembershipLoginPreset = (
  id: number,
  payload: {
    presetType: MembershipLoginPresetType
    label?: string | null
    value: string
    sort?: number
  },
) => http.put<void>(`/settings/membership/login-presets/${id}`, payload)

export const deleteMembershipLoginPreset = (id: number) =>
  http.delete<void>(`/settings/membership/login-presets/${id}`)

export interface DataExportPayload {
  format: string
  filename: string
  contentType: string
  content: unknown
}

export const exportMemberships = (
  format: 'json' | 'csv' = 'csv',
  scope: 'memberships' | 'records' = 'memberships',
) => http.get<DataExportPayload>('/memberships/export', { params: { format, scope } })

export const membershipExportUrl = (
  format: 'json' | 'csv' = 'csv',
  scope: 'memberships' | 'records' = 'memberships',
) => `${import.meta.env.VITE_API_BASE || '/api'}/memberships/export?format=${format}&scope=${scope}`
