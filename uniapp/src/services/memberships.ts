import { apiRequest } from "./http";

export type MembershipBillingType = "PERMANENT" | "RECURRING" | "ONE_TIME" | "RECHARGE";
export type MembershipBillingCycle = "NONE" | "MONTHLY" | "QUARTERLY" | "YEARLY" | "CUSTOM";
export type MembershipStatus = "ACTIVE" | "EXPIRED" | "EXHAUSTED" | "STOPPED" | "LOST";
export type MembershipRenewalIntent = "NONE" | "AUTO_RENEW" | "PLANNED" | "DO_NOT_RENEW" | "STOPPED";
export type MembershipRecordType = "INITIAL" | "RENEWAL" | "UPGRADE" | "TOPUP" | "GIFT";

export type MembershipCategory = {
  id: number;
  code: string;
  name: string;
  color?: string | null;
  sort: number;
};

export type MembershipUsePlatform = {
  id: number;
  code: string;
  name: string;
  icon?: string | null;
  iconUrl?: string | null;
  sort: number;
};

export type MembershipQuickLogin = {
  id: number;
  code: string;
  name: string;
  icon?: string | null;
  iconUrl?: string | null;
  color?: string | null;
  sort: number;
};

export type MembershipPlatformItem = {
  id: number;
  name: string;
  icon?: string | null;
};

export type MembershipListItem = {
  id: number;
  name: string;
  categoryId?: number | null;
  categoryName?: string | null;
  categoryColor?: string | null;
  billingType: MembershipBillingType;
  billingCycle: MembershipBillingCycle;
  status: MembershipStatus;
  manualStatus?: "STOPPED" | "LOST" | null;
  renewalIntent: MembershipRenewalIntent;
  usePlatform?: string | null;
  icon?: string | null;
  iconUrl?: string | null;
  firstPurchaseDate?: string | null;
  currentExpireDate?: string | null;
  longTermUntil?: string | null;
  remainingBalance?: number | null;
  balanceCurrency?: string | null;
  balanceExchangeRate?: number | null;
  daysRemaining?: number | null;
  expireLevel: "OVERDUE" | "URGENT" | "SOON_30" | "SOON_90" | "NORMAL" | "MUTED";
  remindEnabled: boolean;
  effectiveRemindDays?: number;
  totalSpendCny: number;
  recordCount: number;
  pendingFxRecordCount: number;
  useMonths?: number | null;
};

export type MembershipRecordItem = {
  id: number;
  membershipId: number;
  recordType: MembershipRecordType;
  planName?: string | null;
  platformId?: number | null;
  platformName?: string | null;
  purchaseDate?: string | null;
  periodStart?: string | null;
  periodEnd?: string | null;
  periodDays?: number | null;
  billingCycleSnapshot?: MembershipBillingCycle | null;
  extendsPeriod?: boolean;
  isEnabled?: boolean;
  activatedDate?: string | null;
  exhaustedDate?: string | null;
  isOngoing?: boolean | null;
  durationDays?: number | null;
  avgDailySpendCny?: number | null;
  avgMonthlySpendCny?: number | null;
  originalAmount?: number | null;
  currency: string;
  exchangeRate?: number | null;
  amountCny?: number | null;
  orderNo?: string | null;
  purchaseUrl?: string | null;
  notes?: string | null;
};

export type MembershipQuickProvider = string;
export type MembershipLoginPresetType = "ACCOUNT" | "EMAIL" | "PHONE";

export type MembershipLoginPreset = {
  id: number;
  presetType: MembershipLoginPresetType;
  label?: string | null;
  value: string;
  sort: number;
};

export const QUICK_PROVIDER_OPTIONS: Array<{ value: MembershipQuickProvider; label: string }> = [
  { value: "WECHAT", label: "微信" },
  { value: "ALIPAY", label: "支付宝" },
  { value: "GOOGLE", label: "Google" },
  { value: "GITHUB", label: "GitHub" },
  { value: "TELEGRAM", label: "Telegram" },
  { value: "OTHER", label: "其他" },
];

export type MembershipDetail = MembershipListItem & {
  cycleDays?: number | null;
  accountHint?: string | null;
  loginAccount?: string | null;
  loginEmail?: string | null;
  loginPhone?: string | null;
  quickLoginProviders?: MembershipQuickProvider[];
  quickLoginOther?: string | null;
  hasLicenseKey: boolean;
  licenseKeyMasked?: string | null;
  seatLimit?: string | null;
  websiteUrl?: string | null;
  externalNoteUrl?: string | null;
  description?: string | null;
  notes?: string | null;
  remindDays?: number | null;
  oneTimeStats?: {
    quotaCount: number;
    exhaustedCount: number;
    activeQuotaCount: number;
    avgExhaustDays?: number | null;
    weightedMonthlySpendCny?: number | null;
  } | null;
  records: MembershipRecordItem[];
};

export type MembershipPage = {
  asOfDate: string;
  total: number;
  page: number;
  pageSize: number;
  items: MembershipListItem[];
};

export type MembershipExpiringResponse = {
  asOfDate: string;
  defaultRemindDays: number;
  noticeCount: number;
  overdueCount: number;
  urgentCount: number;
  within30Count: number;
  within90Count: number;
  autoRenewUrgentCount: number;
  items: Array<{
    id: number;
    name: string;
    renewalIntent: MembershipRenewalIntent;
    currentExpireDate?: string | null;
    daysRemaining: number;
    expireLevel: string;
  }>;
};

export type MembershipAnnualTopItem = {
  id: number;
  name: string;
  icon?: string | null;
  iconUrl?: string | null;
  billingType: MembershipBillingType;
  recordCount: number;
  spendCny: number;
};

export type MembershipAnnualAnalysis = {
  year: number;
  availableYears: number[];
  totalSpendCny: number;
  prevYearSpendCny: number;
  yoyChangeRate?: number | null;
  recordCount: number;
  membershipCount: number;
  newMembershipCount: number;
  renewalSpendCny: number;
  initialSpendCny: number;
  renewalSharePercent: number;
  avgMonthlySpendCny: number;
  topMemberships: MembershipAnnualTopItem[];
};

export type MembershipSummary = {
  asOfDate: string;
  totalSpendCny: number;
  undatedSpendCny: number;
  undatedRecordCount: number;
  totalMembershipCount: number;
  activeCount: number;
  expiredCount: number;
  exhaustedCount: number;
  stoppedCount: number;
  lostCount: number;
  missingAmountRecordCount: number;
  pendingFxRecordCount: number;
  noRecordMembershipCount: number;
  estimatedMonthlyRecurringCny: number;
  estimatedYearlyRecurringCny: number;
  noticeCount: number;
  byBillingType: Array<{ billingType: MembershipBillingType; count: number; totalSpendCny: number }>;
  byCategory: Array<{
    categoryId: number | null;
    categoryCode: string;
    categoryName: string;
    color?: string | null;
    membershipCount: number;
    totalSpendCny: number;
  }>;
  trend: Array<{ bucket: string; amountCny: number; recordCount: number }>;
  annualAnalysis?: MembershipAnnualAnalysis | null;
};

const qs = (params: Record<string, unknown>) => {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== "");
  return entries.length
    ? `?${entries.map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(String(v))}`).join("&")}`
    : "";
};

export const makeReqId = () => `m-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;

export const membershipApi = {
  categories: () => apiRequest<MembershipCategory[]>("/membership-categories"),
  usePlatforms: () => apiRequest<MembershipUsePlatform[]>("/membership-use-platforms"),
  quickLogins: () => apiRequest<MembershipQuickLogin[]>("/membership-quick-logins"),
  platforms: () => apiRequest<MembershipPlatformItem[]>("/dict/platforms"),
  list: (params: Record<string, unknown> = {}) =>
    apiRequest<MembershipPage>(`/memberships${qs(params)}`),
  expiring: (limit = 5) =>
    apiRequest<MembershipExpiringResponse>(`/memberships/expiring${qs({ limit })}`),
  detail: (id: number) => apiRequest<MembershipDetail>(`/memberships/${id}`),
  revealLicenseKey: (id: number) =>
    apiRequest<{ licenseKey: string | null }>(`/memberships/${id}/license-key/reveal`, {
      method: "POST",
      data: {},
    }),
  create: (data: Record<string, unknown>) =>
    apiRequest<number>("/memberships", { method: "POST", data }),
  update: (id: number, data: Record<string, unknown>) =>
    apiRequest<void>(`/memberships/${id}`, { method: "PUT", data }),
  deleteMembership: (id: number) =>
    apiRequest<void>(`/memberships/${id}`, { method: "DELETE" }),
  updateIntent: (id: number, renewalIntent: MembershipRenewalIntent) =>
    apiRequest<unknown>(`/memberships/${id}/intent`, { method: "PATCH", data: { renewalIntent } }),
  updateStatus: (id: number, status: "ACTIVE" | "STOPPED" | "LOST") =>
    apiRequest<unknown>(`/memberships/${id}/status`, { method: "PATCH", data: { status } }),
  updateBalance: (id: number, remainingBalance: number, exhaustActiveRecords = false) =>
    apiRequest<unknown>(`/memberships/${id}/balance`, {
      method: "PATCH",
      data: { remainingBalance, exhaustActiveRecords },
    }),
  createRecord: (id: number, data: Record<string, unknown>) =>
    apiRequest<number>(`/memberships/${id}/records`, { method: "POST", data }),
  updateRecord: (id: number, recordId: number, data: Record<string, unknown>) =>
    apiRequest<void>(`/memberships/${id}/records/${recordId}`, { method: "PUT", data }),
  activateRecord: (
    id: number,
    recordId: number,
    data: {
      activatedDate: string;
      periodDays?: number | null;
      billingCycleSnapshot?: string | null;
      periodEnd?: string | null;
    },
  ) =>
    apiRequest<unknown>(`/memberships/${id}/records/${recordId}/activate`, {
      method: "PATCH",
      data,
    }),
  exhaustRecord: (
    id: number,
    recordId: number,
    exhaustedDate: string | null,
    remainingBalance?: number | null,
  ) => {
    const data: Record<string, unknown> = { exhaustedDate };
    if (remainingBalance !== undefined) data.remainingBalance = remainingBalance;
    return apiRequest<unknown>(`/memberships/${id}/records/${recordId}/exhaust`, {
      method: "PATCH",
      data,
    });
  },
  deleteRecord: (id: number, recordId: number) =>
    apiRequest<void>(`/memberships/${id}/records/${recordId}`, { method: "DELETE" }),
  summary: (
    params:
      | "year"
      | "month"
      | {
          dateFrom?: string;
          dateTo?: string;
          granularity?: "year" | "month";
          analysisYear?: number;
          categoryId?: number | null;
          billingType?: string;
        } = "year",
  ) => {
    const queryObj = typeof params === "string" ? { granularity: params } : params;
    return apiRequest<MembershipSummary>(`/memberships/summary${qs(queryObj)}`);
  },
  exchangeRate: (currency: string) =>
    apiRequest<{ currency: string; rate: number; source: string; updatedAt: string }>(
      `/memberships/exchange-rate${qs({ currency })}`,
    ),
  loginPresets: (type?: MembershipLoginPresetType) =>
    apiRequest<MembershipLoginPreset[]>(`/settings/membership/login-presets${qs({ type })}`),
};

export const TYPE_TEXT: Record<MembershipBillingType, string> = {
  PERMANENT: "买断",
  RECURRING: "周期",
  ONE_TIME: "单次",
  RECHARGE: "充值",
};

export const CYCLE_TEXT: Record<MembershipBillingCycle, string> = {
  NONE: "—",
  MONTHLY: "月付",
  QUARTERLY: "季付",
  YEARLY: "年付",
  CUSTOM: "自定义",
};

export const STATUS_TEXT: Record<MembershipStatus, string> = {
  ACTIVE: "使用中",
  EXPIRED: "已过期",
  EXHAUSTED: "已用完",
  STOPPED: "已停用",
  LOST: "已丢失",
};

export const RECORD_TEXT: Record<MembershipRecordType, string> = {
  INITIAL: "首次购买",
  RENEWAL: "续费",
  UPGRADE: "升级",
  TOPUP: "充值",
  GIFT: "赠送",
};

export const INTENT_TEXT: Record<MembershipRenewalIntent, string> = {
  NONE: "不适用",
  AUTO_RENEW: "自动续费",
  PLANNED: "计划续费",
  DO_NOT_RENEW: "到期不续",
  STOPPED: "已停订",
};
