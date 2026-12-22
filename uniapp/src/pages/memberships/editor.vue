<template>
  <view class="page m-editor-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/memberships/index" />
      <text class="top-title">{{ pageTitle }}</text>
      <view style="width: 44px" />
    </view>

    <!-- 仅记一笔续费/充值模式 -->
    <template v-if="mode === 'record'">
      <view class="form-card">
        <text class="label">流水类型</text>
        <picker :range="recordTypeLabels" @change="(e: any) => (recForm.recordType = recordTypeValues[Number(e.detail.value)])">
          <view class="picker-box"><text>{{ RECORD_TEXT[recForm.recordType] }}</text></view>
        </picker>

        <text class="label">购买日期</text>
        <picker mode="date" :value="recForm.purchaseDate" @change="(e: any) => (recForm.purchaseDate = e.detail.value)">
          <view class="picker-box"><text>{{ recForm.purchaseDate || "请选择" }}</text></view>
        </picker>

        <text class="label">实付金额</text>
        <input v-model="recForm.originalAmount" type="digit" class="input-box" placeholder="如 145.00" @input="recalcMobileCny" />

        <text class="label">币种</text>
        <picker :range="currencies" @change="onCurrencyChange">
          <view class="picker-box"><text>{{ recForm.currency }}</text></view>
        </picker>

        <template v-if="recForm.currency !== 'CNY'">
          <text class="label">汇率</text>
          <view class="fx-row">
            <input v-model="recForm.exchangeRate" type="digit" class="input-box" style="flex: 1" placeholder="如 6.71" @input="recalcMobileCny" />
            <view class="fx-btn touch" @click="loadMobileFxRate(recForm.currency)">
              <text>{{ fxLoading ? "查询中" : "获取实时" }}</text>
            </view>
          </view>
          <text class="label">折算 CNY</text>
          <input v-model="recForm.amountCny" type="digit" class="input-box" placeholder="自动计算，可手动修改" />
        </template>

        <template v-if="targetDetail?.billingType === 'RECURRING' && recForm.recordType !== 'UPGRADE'">
          <text class="label">开始日期</text>
          <picker mode="date" :value="recForm.periodStart" @change="(e: any) => (recForm.periodStart = e.detail.value)">
            <view class="picker-box"><text>{{ recForm.periodStart || "请选择" }}</text></view>
          </picker>

          <text class="label">有效时间</text>
          <view class="dur-row">
            <input v-model="durationCount" type="number" class="input-box" style="flex: 1" @input="syncMobilePeriodEnd" />
            <picker :range="durationUnitLabels" :value="durationUnitIdx" @change="onDurationUnitChange">
              <view class="picker-box dur-unit"><text>{{ durationUnitLabels[durationUnitIdx] }}</text></view>
            </picker>
          </view>
          <text v-if="recForm.periodEnd" class="calc-hint">自动计算到期：{{ recForm.periodEnd }}</text>
        </template>

        <text class="label">套餐/备注</text>
        <input v-model="recForm.planName" class="input-box" placeholder="如 续费 1 个月 / 50元 API 额度" />
      </view>
    </template>

    <!-- 新建/编辑主档模式 -->
    <template v-else>
      <view class="form-card">
        <view v-if="mode === 'create'" class="type-seg">
          <view
            v-for="opt in billingTypes"
            :key="opt.value"
            class="seg-item touch"
            :class="{ active: form.billingType === opt.value }"
            @click="form.billingType = opt.value"
          >
            <text>{{ opt.label }}</text>
          </view>
        </view>

        <text class="label">软件图标</text>
        <scroll-view scroll-x class="icon-scroll" :show-scrollbar="false">
          <view class="icon-row">
            <view
              v-for="p in MEMBERSHIP_ICON_PRESETS"
              :key="p.key"
              class="icon-pick touch"
              :class="{ selected: form.icon === p.key }"
              @click="form.icon = p.key"
            >
              <MembershipIconBadge :icon="p.key" :name="p.label" size="sm" />
            </view>
            <view class="upload-chip touch" @click="uploadCustomIcon">
              <text>{{ uploadingIcon ? "上传中" : "+ 上传" }}</text>
            </view>
          </view>
        </scroll-view>

        <text class="label">会员 / 软件名称 <text class="req">*</text></text>
        <input v-model="form.name" class="input-box" placeholder="如 GPT Plus、DeepSeek API、Quicker" />

        <text class="label">独立分类</text>
        <picker :range="catNames" @change="(e: any) => (form.categoryId = categories[Number(e.detail.value)]?.id ?? null)">
          <view class="picker-box"><text>{{ selectedCatName }}</text></view>
        </picker>

        <template v-if="form.billingType === 'RECURRING'">
          <text class="label">计费周期</text>
          <picker :range="cycleLabels" @change="(e: any) => (form.billingCycle = cycleValues[Number(e.detail.value)])">
            <view class="picker-box"><text>{{ CYCLE_TEXT[form.billingCycle] }}</text></view>
          </picker>

          <view class="switch-row">
            <text class="switch-label">自动续费</text>
            <switch :checked="form.autoRenew" color="#0f100e" @change="(e: any) => (form.autoRenew = Boolean(e?.detail?.value))" />
          </view>
        </template>

        <text class="label">登录方式</text>
        <view class="chip-row">
          <view class="mode-chip touch" :class="{ active: useAccount }" @click="toggleMode('account')"><text>账号</text></view>
          <view class="mode-chip touch" :class="{ active: useEmail }" @click="toggleMode('email')"><text>邮箱</text></view>
          <view class="mode-chip touch" :class="{ active: usePhone }" @click="toggleMode('phone')"><text>手机</text></view>
          <view class="mode-chip touch" :class="{ active: useQuick }" @click="toggleMode('quick')"><text>快捷登录</text></view>
        </view>

        <template v-if="useAccount">
          <text class="label">登录账号</text>
          <input v-model="form.loginAccount" class="input-box" placeholder="输入或点选常用账号" />
          <scroll-view v-if="accountPresets.length" scroll-x class="quick-preset-scroll" :show-scrollbar="false">
            <view class="chip-row compact">
              <view v-for="p in accountPresets" :key="p.id" class="preset-chip touch" @click="form.loginAccount = p.value">
                <text>{{ p.label || p.value }}</text>
              </view>
            </view>
          </scroll-view>
        </template>

        <template v-if="useEmail">
          <text class="label">绑定邮箱</text>
          <input v-model="form.loginEmail" class="input-box" placeholder="输入或点选常用邮箱" />
          <scroll-view v-if="emailPresets.length" scroll-x class="quick-preset-scroll" :show-scrollbar="false">
            <view class="chip-row compact">
              <view v-for="p in emailPresets" :key="p.id" class="preset-chip touch" @click="form.loginEmail = p.value">
                <text>{{ p.label || p.value }}</text>
              </view>
            </view>
          </scroll-view>
        </template>

        <template v-if="usePhone">
          <text class="label">绑定手机</text>
          <input v-model="form.loginPhone" type="number" class="input-box" placeholder="输入或点选常用手机" />
          <scroll-view v-if="phonePresets.length" scroll-x class="quick-preset-scroll" :show-scrollbar="false">
            <view class="chip-row compact">
              <view v-for="p in phonePresets" :key="p.id" class="preset-chip touch" @click="form.loginPhone = p.value">
                <text>{{ p.label || p.value }}</text>
              </view>
            </view>
          </scroll-view>
        </template>

        <template v-if="useQuick">
          <text class="label">快捷登录渠道</text>
          <view class="chip-row">
            <view
              v-for="opt in QUICK_PROVIDER_OPTIONS"
              :key="opt.value"
              class="mode-chip touch"
              :class="{ active: form.quickLoginProviders.includes(opt.value) }"
              @click="toggleQuickProvider(opt.value)"
            >
              <text>{{ opt.label }}</text>
            </view>
          </view>
          <template v-if="form.quickLoginProviders.includes('OTHER')">
            <text class="label">其他快捷方式</text>
            <input v-model="form.quickLoginOther" class="input-box" placeholder="如 Apple ID、QQ" />
          </template>
        </template>

        <template v-if="mode === 'create'">
          <text class="label">首笔金额</text>
          <input v-model="recForm.originalAmount" type="digit" class="input-box" placeholder="如 50.00" />
          <text class="label">首笔购买日期</text>
          <picker mode="date" :value="recForm.purchaseDate" @change="(e: any) => (recForm.purchaseDate = e.detail.value)">
            <view class="picker-box"><text>{{ recForm.purchaseDate }}</text></view>
          </picker>
        </template>
      </view>
    </template>

    <view class="bottom-bar">
      <view class="pri-btn touch" @click="submit">
        <text>{{ saving ? "保存中…" : "确认保存" }}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MembershipIconBadge from "@/components/MembershipIconBadge.vue";
import { uploadFile } from "@/services/http";
import {
  CYCLE_TEXT,
  QUICK_PROVIDER_OPTIONS,
  RECORD_TEXT,
  makeReqId,
  membershipApi,
  type MembershipBillingCycle,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipLoginPreset,
  type MembershipQuickProvider,
  type MembershipRecordType,
} from "@/services/memberships";
import { MEMBERSHIP_ICON_PRESETS } from "@/utils/membershipIcons";

const mode = ref<"create" | "edit" | "record">("create");
const id = ref(0);
const saving = ref(false);
const uploadingIcon = ref(false);
const fxLoading = ref(false);
const durationCount = ref("1");
const durationUnitValues = ["DAY", "MONTH", "YEAR"] as const;
const durationUnitLabels = ["日", "月", "年"];
const durationUnitIdx = ref(1);
const categories = ref<MembershipCategory[]>([]);
const loginPresets = ref<MembershipLoginPreset[]>([]);
const useAccount = ref(false);
const useEmail = ref(false);
const usePhone = ref(false);
const useQuick = ref(false);
const accountPresets = computed(() => loginPresets.value.filter((p) => p.presetType === "ACCOUNT"));
const emailPresets = computed(() => loginPresets.value.filter((p) => p.presetType === "EMAIL"));
const phonePresets = computed(() => loginPresets.value.filter((p) => p.presetType === "PHONE"));
const targetDetail = ref<MembershipDetail>();
const currencies = ["CNY", "USD", "HKD", "EUR", "JPY", "GBP", "SGD", "TWD"];
const billingTypes: Array<{ value: MembershipBillingType; label: string }> = [
  { value: "PERMANENT", label: "买断" },
  { value: "RECURRING", label: "周期" },
  { value: "ONE_TIME", label: "单购" },
];
const cycleValues: MembershipBillingCycle[] = ["MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM"];
const cycleLabels = cycleValues.map((k) => CYCLE_TEXT[k]);
const todayIso = () => new Date().toISOString().slice(0, 10);
const addDays = (iso: string, days: number) => {
  const d = new Date(`${iso}T00:00:00`);
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

const form = reactive({
  name: "",
  categoryId: null as number | null,
  billingType: "RECURRING" as MembershipBillingType,
  billingCycle: "MONTHLY" as MembershipBillingCycle,
  autoRenew: false,
  icon: null as string | null,
  accountHint: "",
  loginAccount: "",
  loginEmail: "",
  loginPhone: "",
  quickLoginProviders: [] as MembershipQuickProvider[],
  quickLoginOther: "",
});

function toggleMode(modeKey: "account" | "email" | "phone" | "quick") {
  if (modeKey === "account") {
    useAccount.value = !useAccount.value;
    if (!useAccount.value) form.loginAccount = "";
  } else if (modeKey === "email") {
    useEmail.value = !useEmail.value;
    if (!useEmail.value) form.loginEmail = "";
  } else if (modeKey === "phone") {
    usePhone.value = !usePhone.value;
    if (!usePhone.value) form.loginPhone = "";
  } else {
    useQuick.value = !useQuick.value;
    if (!useQuick.value) {
      form.quickLoginProviders = [];
      form.quickLoginOther = "";
    }
  }
}

function toggleQuickProvider(code: MembershipQuickProvider) {
  const idx = form.quickLoginProviders.indexOf(code);
  if (idx >= 0) {
    form.quickLoginProviders.splice(idx, 1);
    if (code === "OTHER") form.quickLoginOther = "";
  } else {
    form.quickLoginProviders.push(code);
  }
}

const recForm = reactive({
  recordType: "RENEWAL" as MembershipRecordType,
  planName: "",
  purchaseDate: todayIso(),
  periodStart: todayIso(),
  periodEnd: addDays(todayIso(), 29),
  originalAmount: "",
  currency: "CNY",
  exchangeRate: "",
  amountCny: "",
});

function calcEndByDuration(startIso: string, count: number, unit: "DAY" | "MONTH" | "YEAR") {
  if (!startIso || count < 1) return "";
  const d = new Date(`${startIso}T00:00:00`);
  if (Number.isNaN(d.getTime())) return "";
  if (unit === "DAY") {
    d.setDate(d.getDate() + count - 1);
  } else if (unit === "MONTH") {
    const day = d.getDate();
    d.setDate(1);
    d.setMonth(d.getMonth() + count);
    const last = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
    d.setDate(Math.min(day, last) - 1);
  } else {
    const day = d.getDate();
    d.setDate(1);
    d.setFullYear(d.getFullYear() + count);
    const last = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
    d.setDate(Math.min(day, last) - 1);
  }
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

function syncMobilePeriodEnd() {
  const n = Math.max(1, Number(durationCount.value) || 1);
  const unit = durationUnitValues[durationUnitIdx.value] || "MONTH";
  recForm.periodEnd = calcEndByDuration(recForm.periodStart, n, unit);
}

function onDurationUnitChange(e: any) {
  durationUnitIdx.value = Number(e?.detail?.value || 0);
  syncMobilePeriodEnd();
}

function recalcMobileCny() {
  if (recForm.currency === "CNY") return;
  const amt = Number(recForm.originalAmount);
  const rate = Number(recForm.exchangeRate);
  if (Number.isFinite(amt) && amt >= 0 && Number.isFinite(rate) && rate > 0) {
    recForm.amountCny = (amt * rate).toFixed(2);
  }
}

async function loadMobileFxRate(cur: string) {
  if (!cur || cur === "CNY") return;
  fxLoading.value = true;
  try {
    const res = await membershipApi.exchangeRate(cur);
    recForm.exchangeRate = Number(res.rate).toFixed(2);
    recalcMobileCny();
  } catch {
    uni.showToast({ title: "汇率暂不可用，请手填", icon: "none" });
  } finally {
    fxLoading.value = false;
  }
}

function onCurrencyChange(e: any) {
  recForm.currency = currencies[Number(e?.detail?.value || 0)];
  if (recForm.currency === "CNY") {
    recForm.exchangeRate = "";
    recForm.amountCny = "";
  } else {
    void loadMobileFxRate(recForm.currency);
  }
}

const pageTitle = computed(() =>
  mode.value === "record" ? "记录续费 / 充值" : mode.value === "edit" ? "编辑会员" : "新建数字会员",
);
const catNames = computed(() => categories.value.map((c) => c.name));
const selectedCatName = computed(
  () => categories.value.find((c) => c.id === form.categoryId)?.name || "选择分类",
);
const recordTypeValues = computed<MembershipRecordType[]>(() => {
  const bt = targetDetail.value?.billingType;
  if (bt === "ONE_TIME") return ["TOPUP", "GIFT"];
  if (bt === "PERMANENT") return ["UPGRADE", "GIFT"];
  return ["RENEWAL", "UPGRADE", "GIFT"];
});
const recordTypeLabels = computed(() => recordTypeValues.value.map((k) => RECORD_TEXT[k]));

async function uploadCustomIcon() {
  try {
    const res = await uni.chooseImage({ count: 1, sizeType: ["compressed"] });
    const path = Array.isArray(res.tempFilePaths) ? res.tempFilePaths[0] : res.tempFilePaths;
    if (!path) return;
    uploadingIcon.value = true;
    const uploaded = await uploadFile(path);
    form.icon = uploaded.url;
    uni.showToast({ title: "图标已上传", icon: "success" });
  } catch (e) {
    if (!String((e as Error).message).includes("cancel")) {
      uni.showToast({ title: (e as Error).message, icon: "none" });
    }
  } finally {
    uploadingIcon.value = false;
  }
}

async function submit() {
  if (saving.value) return;
  saving.value = true;
  try {
    if (mode.value === "record" && id.value) {
      await membershipApi.createRecord(id.value, {
        clientRequestId: makeReqId(),
        recordType: recForm.recordType,
        planName: recForm.planName || null,
        purchaseDate: recForm.purchaseDate || null,
        periodStart: targetDetail.value?.billingType === "RECURRING" && recForm.recordType !== "UPGRADE" ? recForm.periodStart : null,
        periodEnd: targetDetail.value?.billingType === "RECURRING" && recForm.recordType !== "UPGRADE" ? recForm.periodEnd : null,
        originalAmount: recForm.originalAmount ? Number(recForm.originalAmount) : null,
        currency: recForm.currency,
        exchangeRate: recForm.currency !== "CNY" && recForm.exchangeRate ? Number(Number(recForm.exchangeRate).toFixed(2)) : undefined,
        amountCny: recForm.currency !== "CNY" && recForm.amountCny ? Number(recForm.amountCny) : undefined,
        expectedCurrentExpireDate: recForm.recordType === "RENEWAL" ? (targetDetail.value?.currentExpireDate ?? null) : undefined,
      });
      uni.showToast({ title: "已保存", icon: "success" });
      setTimeout(() => uni.navigateBack(), 400);
    } else if (mode.value === "edit" && id.value) {
      await membershipApi.update(id.value, {
        name: form.name.trim(),
        categoryId: form.categoryId,
        icon: form.icon,
        accountHint: form.accountHint || null,
        loginAccount: useAccount.value ? (form.loginAccount.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes("OTHER") ? (form.quickLoginOther.trim() || null) : null,
        billingCycle: form.billingType === "RECURRING" ? form.billingCycle : undefined,
      });
      if (form.billingType === "RECURRING" && targetDetail.value?.manualStatus !== "STOPPED") {
        const wasAuto = targetDetail.value?.renewalIntent === "AUTO_RENEW";
        if (form.autoRenew !== wasAuto) {
          await membershipApi.updateIntent(id.value, form.autoRenew ? "AUTO_RENEW" : "PLANNED");
        }
      }
      uni.showToast({ title: "已更新", icon: "success" });
      setTimeout(() => uni.navigateBack(), 400);
    } else {
      if (!form.name.trim()) {
        uni.showToast({ title: "请填写名称", icon: "none" });
        saving.value = false;
        return;
      }
      const newId = await membershipApi.create({
        clientRequestId: makeReqId(),
        name: form.name.trim(),
        categoryId: form.categoryId,
        billingType: form.billingType,
        billingCycle: form.billingType === "RECURRING" ? form.billingCycle : "NONE",
        renewalIntent: form.billingType === "RECURRING" ? (form.autoRenew ? "AUTO_RENEW" : "PLANNED") : "NONE",
        icon: form.icon,
        accountHint: form.accountHint || null,
        loginAccount: useAccount.value ? (form.loginAccount.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes("OTHER") ? (form.quickLoginOther.trim() || null) : null,
        initialRecord: recForm.originalAmount
          ? {
              clientRequestId: makeReqId(),
              recordType: "INITIAL",
              purchaseDate: recForm.purchaseDate,
              originalAmount: Number(recForm.originalAmount),
              currency: "CNY",
            }
          : undefined,
      });
      uni.showToast({ title: "已创建", icon: "success" });
      uni.redirectTo({ url: `/pages/memberships/detail?id=${newId}` });
    }
  } catch (e) {
    uni.showToast({ title: (e as Error).message, icon: "none" });
  } finally {
    saving.value = false;
  }
}

onLoad(async (q) => {
  if (q?.mode === "edit" || q?.mode === "record") mode.value = q.mode;
  id.value = Number(q?.id || 0);
  categories.value = await membershipApi.categories().catch(() => []);
  loginPresets.value = await membershipApi.loginPresets().catch(() => []);
  if (!form.categoryId && categories.value.length) form.categoryId = categories.value[0].id;
  if (id.value) {
    const d = await membershipApi.detail(id.value).catch(() => undefined);
    if (d) {
      targetDetail.value = d;
      form.name = d.name;
      form.categoryId = d.categoryId ?? null;
      form.billingType = d.billingType;
      form.billingCycle = d.billingCycle;
      form.autoRenew = d.renewalIntent === "AUTO_RENEW";
      form.icon = d.icon ?? null;
      form.accountHint = d.accountHint || "";
      form.loginAccount = d.loginAccount || "";
      form.loginEmail = d.loginEmail || "";
      form.loginPhone = d.loginPhone || "";
      form.quickLoginProviders = [...(d.quickLoginProviders || [])];
      form.quickLoginOther = d.quickLoginOther || "";
      useAccount.value = Boolean(d.loginAccount);
      useEmail.value = Boolean(d.loginEmail);
      usePhone.value = Boolean(d.loginPhone);
      useQuick.value = form.quickLoginProviders.length > 0;
      if (mode.value === "record") {
        recForm.recordType = d.billingType === "ONE_TIME" ? "TOPUP" : d.billingType === "PERMANENT" ? "UPGRADE" : "RENEWAL";
        const today = todayIso();
        const start = d.currentExpireDate && d.currentExpireDate >= today ? addDays(d.currentExpireDate, 1) : today;
        recForm.periodStart = start;
        recForm.periodEnd = addDays(start, d.billingCycle === "YEARLY" ? 364 : d.billingCycle === "QUARTERLY" ? 89 : 29);
        const last = d.records?.[0];
        if (last?.originalAmount != null) recForm.originalAmount = String(last.originalAmount);
        if (last?.currency) recForm.currency = last.currency;
      }
    }
  }
});
</script>

<style scoped>
.m-editor-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 96px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 17px; font-weight: 700; color: #171915; }
.form-card { padding: 16px; border-radius: 20px; background: #fff; border: 1px solid #ecefe8; }
.type-seg { display: flex; gap: 6px; padding: 4px; border-radius: 12px; background: #eef0eb; margin-bottom: 12px; }
.seg-item { flex: 1; height: 34px; border-radius: 9px; display: flex; align-items: center; justify-content: center; font-size: 12.5px; font-weight: 600; color: #4e534b; }
.seg-item.active { background: #0f100e; color: #b7ff3c; }
.label { display: block; margin: 12px 0 6px; font-size: 12px; font-weight: 600; color: #4e534b; }
.req { color: #d94b4b; }
.fx-row, .dur-row { display: flex; align-items: center; gap: 8px; }
.fx-btn { height: 42px; padding: 0 14px; border-radius: 12px; background: #0f100e; color: #b7ff3c; display: flex; align-items: center; font-size: 12px; font-weight: 600; flex: 0 0 auto; }
.dur-unit { min-width: 72px; justify-content: center; }
.calc-hint { display: block; margin-top: 6px; font-size: 11.5px; color: #4e534b; }
.switch-row { display: flex; align-items: center; justify-content: space-between; margin-top: 12px; padding: 8px 12px; border-radius: 12px; background: #f5f6f3; }
.switch-label { font-size: 13px; font-weight: 600; color: #171915; }
.chip-row { display: flex; flex-wrap: wrap; gap: 8px; }
.chip-row.compact { display: inline-flex; flex-wrap: nowrap; padding-top: 6px; }
.mode-chip { height: 32px; padding: 0 13px; border-radius: 999px; background: #f5f6f3; border: 1px solid #e2e6dd; display: flex; align-items: center; font-size: 12px; font-weight: 600; color: #4e534b; }
.mode-chip.active { background: #0f100e; border-color: #0f100e; color: #b7ff3c; }
.quick-preset-scroll { width: 100%; white-space: nowrap; }
.preset-chip { height: 28px; padding: 0 11px; border-radius: 999px; background: #ecffc9; color: #365200; display: flex; align-items: center; font-size: 11.5px; font-weight: 600; }
.input-box, .picker-box { height: 42px; padding: 0 12px; border-radius: 12px; background: #f5f6f3; display: flex; align-items: center; font-size: 13.5px; color: #171915; }
.icon-scroll { width: 100%; white-space: nowrap; }
.icon-row { display: inline-flex; align-items: center; gap: 8px; padding: 2px 0; }
.icon-pick { padding: 3px; border-radius: 10px; border: 2px solid transparent; }
.icon-pick.selected { border-color: #b7ff3c; }
.upload-chip { height: 34px; padding: 0 12px; border-radius: 10px; background: #eef0eb; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 600; color: #171915; }
.bottom-bar { position: fixed; left: 0; right: 0; bottom: 0; padding: 12px 16px calc(16px + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #ecefe8; }
.pri-btn { height: 48px; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 15px; font-weight: 700; display: flex; align-items: center; justify-content: center; }
</style>
