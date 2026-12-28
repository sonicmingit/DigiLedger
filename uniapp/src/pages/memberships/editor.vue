<template>
  <view class="page m-editor-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/memberships/index" />
      <text class="top-title">{{ pageTitle }}</text>
      <view style="width: 44px" />
    </view>

    <!-- 流水新增 / 编辑模式 -->
    <template v-if="mode === 'record'">
      <view class="form-card">
        <text class="label">流水类型</text>
        <picker :range="recordTypeLabels" :value="recordTypeIdx" @change="onRecordTypeChange">
          <view class="picker-box"><text>{{ RECORD_TEXT[recForm.recordType] }}</text></view>
        </picker>

        <text class="label">购买平台</text>
        <picker :range="platformLabels" :value="platformIdx" @change="onPlatformChange">
          <view class="picker-box"><text>{{ selectedPlatformName }}</text></view>
        </picker>

        <text class="label">套餐 / 版本描述</text>
        <input v-model="recForm.planName" class="input-box" placeholder="如 续费 1 个月 / 50元 API 额度" />

        <view v-if="targetDetail?.billingType === 'RECURRING' && recForm.recordType === 'UPGRADE'" class="switch-row">
          <view class="switch-copy">
            <text class="switch-label">顺延有效期</text>
            <text class="switch-sub">开启后计入周期起止并顺延到期日</text>
          </view>
          <switch :checked="recForm.extendsPeriod" color="#0f100e" @change="onExtendsPeriodChange" />
        </view>

        <view v-if="isRecordRecurringPeriod" class="switch-row">
          <view class="switch-copy">
            <text class="switch-label">已启用</text>
            <text v-if="isEditRecord && !wasRecordUnactivated" class="switch-sub">已启用流水不可改回未启用</text>
            <text v-else-if="isTargetAutoRenew" class="switch-sub">已开启自动续费，不可登记未启用流水</text>
            <text v-else class="switch-sub">未启用时仅记录时长，不顺延到期日</text>
          </view>
          <switch
            :checked="recForm.isEnabled"
            :disabled="(isEditRecord && !wasRecordUnactivated) || (isTargetAutoRenew && recForm.isEnabled)"
            color="#0f100e"
            @change="onRecordEnabledChange"
          />
        </view>

        <text class="label">购买日期</text>
        <picker mode="date" :value="recForm.purchaseDate" @change="onPurchaseDateChange">
          <view class="picker-box"><text>{{ recForm.purchaseDate || "请选择" }}</text></view>
        </picker>

        <text class="label">实付金额</text>
        <input v-model="recForm.originalAmount" type="digit" class="input-box" placeholder="如 145.00" @input="recalcMobileCny" />

        <text class="label">币种</text>
        <picker :range="currencies" :value="currencyIdx" @change="onCurrencyChange">
          <view class="picker-box"><text>{{ recForm.currency }}</text></view>
        </picker>

        <template v-if="recForm.currency !== 'CNY'">
          <text class="label">汇率</text>
          <view class="fx-row">
            <input v-model="recForm.exchangeRate" type="digit" class="input-box" style="flex: 1" placeholder="如 7.2500" @input="recalcMobileCny" />
            <view class="fx-btn touch" @click="loadMobileFxRate(recForm.currency)">
              <text>{{ fxLoading ? "查询中" : "获取实时" }}</text>
            </view>
          </view>
          <text class="label">折算 CNY</text>
          <input v-model="recForm.amountCny" type="digit" class="input-box" placeholder="自动计算，可手动修改" />
        </template>

        <template v-if="isRecordRecurringPeriod && recForm.isEnabled">
          <text class="label">启用日期</text>
          <picker mode="date" :value="recForm.activatedDate" @change="onActivatedDateChange">
            <view class="picker-box"><text>{{ recForm.activatedDate || "请选择" }}</text></view>
          </picker>

          <text class="label">开始日期</text>
          <picker mode="date" :value="recForm.periodStart" @change="onPeriodStartChange">
            <view class="picker-box"><text>{{ recForm.periodStart || "请选择" }}</text></view>
          </picker>
        </template>

        <template v-if="isRecordRecurringPeriod">
          <text class="label">有效时间</text>
          <view class="dur-row">
            <input v-model="durationCount" type="number" class="input-box" style="flex: 1" @input="syncMobilePeriodEnd" />
            <picker :range="durationUnitLabels" :value="durationUnitIdx" @change="onDurationUnitChange">
              <view class="picker-box dur-unit"><text>{{ durationUnitLabels[durationUnitIdx] }}</text></view>
            </picker>
          </view>
          <text v-if="recForm.isEnabled && recForm.periodEnd" class="calc-hint">自动计算到期：{{ recForm.periodEnd }}</text>
          <text v-else-if="!recForm.isEnabled" class="calc-hint">待启用后按启用日顺延 {{ estimatedDurationDays }} 天</text>
        </template>

        <view
          v-if="!isEditRecord && targetDetail?.billingType === 'RECURRING' && (targetDetail.manualStatus === 'STOPPED' || targetDetail.renewalIntent === 'DO_NOT_RENEW' || targetDetail.renewalIntent === 'STOPPED')"
          class="switch-row"
        >
          <view class="switch-copy">
            <text class="switch-label">恢复为使用中 / 计划续费</text>
          </view>
          <switch :checked="recForm.resumeFromStopped" color="#0f100e" @change="(e: any) => (recForm.resumeFromStopped = Boolean(e?.detail?.value))" />
        </view>

        <text class="label">订单号</text>
        <input v-model="recForm.orderNo" class="input-box" placeholder="可选" />

        <text class="label">购买链接</text>
        <input v-model="recForm.purchaseUrl" class="input-box" placeholder="https://..." />

        <text class="label">备注</text>
        <textarea v-model="recForm.notes" class="textarea-box" placeholder="流水备注（可选）" />
      </view>
    </template>

    <!-- 新建/编辑主档模式 -->
    <template v-else>
      <view class="form-card">
        <view class="type-seg">
          <view
            v-for="opt in billingTypes"
            :key="opt.value"
            class="seg-item touch"
            :class="{ active: form.billingType === opt.value }"
            @click="switchBillingType(opt.value)"
          >
            <text>{{ opt.label }}</text>
          </view>
        </view>
        <text v-if="mode === 'edit' && targetDetail && form.billingType !== targetDetail.billingType" class="warn-hint">
          切换计费类型后将自动重算到期日与状态，历史流水完整保留。
        </text>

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

        <text class="label">分类</text>
        <picker :range="catNames" :value="catIdx" @change="onCategoryChange">
          <view class="picker-box">
            <view class="cat-picker-inline">
              <view v-if="selectedCatColor" class="cat-dot-mobile" :style="{ background: selectedCatColor }" />
              <text>{{ selectedCatName }}</text>
            </view>
          </view>
        </picker>

        <template v-if="form.billingType === 'RECURRING'">
          <text class="label">计费周期</text>
          <picker :range="cycleLabels" :value="cycleIdx" @change="onCycleChange">
            <view class="picker-box"><text>{{ CYCLE_TEXT[form.billingCycle] }}</text></view>
          </picker>

          <template v-if="form.billingCycle === 'CUSTOM'">
            <text class="label">自定义周期天数 <text class="req">*</text></text>
            <input v-model="form.cycleDays" type="number" class="input-box" placeholder="1 ~ 3650，如 45" @input="onCycleDaysInput" />
          </template>

          <text class="label">续费意向</text>
          <picker :range="intentLabels" :value="intentIdx" @change="onIntentChange">
            <view class="picker-box"><text>{{ INTENT_TEXT[form.renewalIntent] }}</text></view>
          </picker>
          <text v-if="autoRenewBlocked" class="warn-hint">存在未启用流水，暂不可选择自动续费</text>

          <view class="switch-row">
            <text class="switch-label">到期提醒</text>
            <switch :checked="form.remindEnabled" color="#0f100e" @change="(e: any) => (form.remindEnabled = Boolean(e?.detail?.value))" />
          </view>

          <text class="label">单独提醒天数</text>
          <input v-model="form.remindDays" type="number" class="input-box" placeholder="留空跟随全局设置（1~365）" />
        </template>

        <template v-if="mode === 'edit'">
          <text class="label">使用状态</text>
          <picker :range="statusLabels" :value="statusIdx" @change="onStatusChange">
            <view class="picker-box"><text>{{ statusLabels[statusIdx] }}</text></view>
          </picker>

          <template v-if="form.billingType === 'RECURRING'">
            <text class="label">最后有效期</text>
            <view class="fx-row">
              <picker mode="date" :value="form.currentExpireDate || todayLocalIso()" style="flex: 1" @change="(e: any) => (form.currentExpireDate = e.detail.value)">
                <view class="picker-box"><text>{{ form.currentExpireDate || "未设置（点击选择）" }}</text></view>
              </picker>
              <view v-if="form.currentExpireDate" class="clear-btn touch" @click="form.currentExpireDate = ''">
                <text>清空</text>
              </view>
            </view>
          </template>
        </template>

        <template v-if="form.billingType === 'PERMANENT'">
          <text class="label">长效有效期备注</text>
          <view class="fx-row">
            <picker mode="date" :value="form.longTermUntil || todayLocalIso()" style="flex: 1" @change="(e: any) => (form.longTermUntil = e.detail.value)">
              <view class="picker-box"><text>{{ form.longTermUntil || "可选，如 2035-01-01" }}</text></view>
            </picker>
            <view v-if="form.longTermUntil" class="clear-btn touch" @click="form.longTermUntil = ''">
              <text>清空</text>
            </view>
          </view>
        </template>

        <template v-if="form.billingType === 'RECHARGE'">
          <text class="label">当前剩余余额（CNY，最低 0）</text>
          <input
            v-model="form.remainingBalance"
            type="digit"
            class="input-box"
            :placeholder="mode === 'edit' ? '0.00' : '留空自动按首笔充值金额'"
          />
        </template>

        <text class="label">使用平台（可多选）</text>
        <view class="chip-row">
          <view
            v-for="name in allUsePlatformChoices"
            :key="name"
            class="mode-chip touch"
            :class="{ active: selectedUsePlatforms.includes(name) }"
            @click="toggleUsePlatform(name)"
          >
            <text>{{ name }}</text>
          </view>
        </view>

        <text class="label">设备 / 席位限制</text>
        <input v-model="form.seatLimit" class="input-box" placeholder="如 1 / 3 台 / 无" />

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
              v-for="opt in quickLoginOptions"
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

        <template v-if="mode === 'edit' && (targetDetail?.accountHint || form.accountHint)">
          <text class="label">历史账号提示（清空即移除）</text>
          <input v-model="form.accountHint" class="input-box" placeholder="留空即清除历史账号提示" />
        </template>

        <text class="label">{{ mode === "edit" ? "更新激活码" : "授权激活码" }}</text>
        <input
          v-model="form.licenseKey"
          :disabled="clearLicense"
          password
          class="input-box"
          :placeholder="mode === 'edit' ? '留空保留原值' : '服务端加密保存'"
        />
        <view v-if="mode === 'edit' && targetDetail?.hasLicenseKey" class="switch-row">
          <text class="switch-label">清空已有激活码</text>
          <switch :checked="clearLicense" color="#d94b4b" @change="(e: any) => (clearLicense = Boolean(e?.detail?.value))" />
        </view>

        <text class="label">官网 / 购买网址</text>
        <input v-model="form.websiteUrl" class="input-box" placeholder="https://..." />

        <text class="label">外部笔记链接</text>
        <input v-model="form.externalNoteUrl" class="input-box" placeholder="https://..." />

        <text class="label">简介</text>
        <input v-model="form.description" class="input-box" placeholder="简要说明用途" />

        <text class="label">备注</text>
        <textarea v-model="form.notes" class="textarea-box" placeholder="支持 Markdown（可选）" />

        <!-- 新建时可选携带首笔购买流水 -->
        <template v-if="mode === 'create'">
          <view class="switch-row" style="margin-top: 16px">
            <view class="switch-copy">
              <text class="switch-label">同时记录首笔购买</text>
              <text class="switch-sub">关闭时可填写历史首次购入日 / 到期日</text>
            </view>
            <switch :checked="includeInitial" color="#0f100e" @change="(e: any) => (includeInitial = Boolean(e?.detail?.value))" />
          </view>

          <template v-if="includeInitial">
            <text class="label">购买平台</text>
            <picker :range="platformLabels" :value="platformIdx" @change="onPlatformChange">
              <view class="picker-box"><text>{{ selectedPlatformName }}</text></view>
            </picker>

            <text class="label">套餐 / 版本描述</text>
            <input v-model="recForm.planName" class="input-box" placeholder="如 月付 Plus / 50元 API 额度" />

            <view v-if="form.billingType === 'RECURRING'" class="switch-row">
              <view class="switch-copy">
                <text class="switch-label">首笔已启用</text>
                <text v-if="form.renewalIntent === 'AUTO_RENEW'" class="switch-sub">已选自动续费，不可登记未启用流水</text>
                <text v-else class="switch-sub">未启用时仅记录时长，不顺延到期日</text>
              </view>
              <switch
                :checked="recForm.isEnabled"
                :disabled="form.renewalIntent === 'AUTO_RENEW' && recForm.isEnabled"
                color="#0f100e"
                @change="onInitialEnabledChange"
              />
            </view>

            <text class="label">首笔购买日期</text>
            <picker mode="date" :value="recForm.purchaseDate" @change="onPurchaseDateChange">
              <view class="picker-box"><text>{{ recForm.purchaseDate }}</text></view>
            </picker>

            <text class="label">首笔实付金额</text>
            <input v-model="recForm.originalAmount" type="digit" class="input-box" placeholder="如 50.00" @input="recalcMobileCny" />

            <text class="label">币种</text>
            <picker :range="currencies" :value="currencyIdx" @change="onCurrencyChange">
              <view class="picker-box"><text>{{ recForm.currency }}</text></view>
            </picker>

            <template v-if="recForm.currency !== 'CNY'">
              <text class="label">汇率</text>
              <view class="fx-row">
                <input v-model="recForm.exchangeRate" type="digit" class="input-box" style="flex: 1" placeholder="如 7.2500" @input="recalcMobileCny" />
                <view class="fx-btn touch" @click="loadMobileFxRate(recForm.currency)">
                  <text>{{ fxLoading ? "查询中" : "获取实时" }}</text>
                </view>
              </view>
              <text class="label">折算 CNY</text>
              <input v-model="recForm.amountCny" type="digit" class="input-box" placeholder="自动计算，可手动修改" />
            </template>

            <template v-if="form.billingType === 'RECURRING' && recForm.isEnabled">
              <text class="label">启用日期</text>
              <picker mode="date" :value="recForm.activatedDate" @change="onActivatedDateChange">
                <view class="picker-box"><text>{{ recForm.activatedDate || "请选择" }}</text></view>
              </picker>

              <text class="label">权益开始日</text>
              <picker mode="date" :value="recForm.periodStart" @change="onPeriodStartChange">
                <view class="picker-box"><text>{{ recForm.periodStart || "请选择" }}</text></view>
              </picker>
            </template>

            <template v-if="form.billingType === 'RECURRING'">
              <text class="label">有效时间</text>
              <view class="dur-row">
                <input v-model="durationCount" type="number" class="input-box" style="flex: 1" @input="syncMobilePeriodEnd" />
                <picker :range="durationUnitLabels" :value="durationUnitIdx" @change="onDurationUnitChange">
                  <view class="picker-box dur-unit"><text>{{ durationUnitLabels[durationUnitIdx] }}</text></view>
                </picker>
              </view>
              <text v-if="recForm.isEnabled && recForm.periodEnd" class="calc-hint">自动计算到期：{{ recForm.periodEnd }}</text>
              <text v-else-if="!recForm.isEnabled" class="calc-hint">待启用后按启用日顺延 {{ estimatedDurationDays }} 天</text>
            </template>

            <text class="label">订单号</text>
            <input v-model="recForm.orderNo" class="input-box" placeholder="可选" />

            <text class="label">购买链接</text>
            <input v-model="recForm.purchaseUrl" class="input-box" placeholder="https://..." />

            <text class="label">首笔备注</text>
            <textarea v-model="recForm.notes" class="textarea-box" placeholder="可选" />
          </template>

          <template v-else>
            <text class="label">历史首次购入日</text>
            <view class="fx-row">
              <picker mode="date" :value="form.legacyFirstPurchaseDate || todayLocalIso()" style="flex: 1" @change="(e: any) => (form.legacyFirstPurchaseDate = e.detail.value)">
                <view class="picker-box"><text>{{ form.legacyFirstPurchaseDate || "可选" }}</text></view>
              </picker>
              <view v-if="form.legacyFirstPurchaseDate" class="clear-btn touch" @click="form.legacyFirstPurchaseDate = ''">
                <text>清空</text>
              </view>
            </view>

            <template v-if="form.billingType === 'RECURRING'">
              <text class="label">历史到期日</text>
              <view class="fx-row">
                <picker mode="date" :value="form.legacyExpireDate || todayLocalIso()" style="flex: 1" @change="(e: any) => (form.legacyExpireDate = e.detail.value)">
                  <view class="picker-box"><text>{{ form.legacyExpireDate || "可选" }}</text></view>
                </picker>
                <view v-if="form.legacyExpireDate" class="clear-btn touch" @click="form.legacyExpireDate = ''">
                  <text>清空</text>
                </view>
              </view>
            </template>
          </template>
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
import { addDaysLocal, calcExpireByDuration, todayLocalIso, type DurationUnit } from "@/utils/date";
import {
  CYCLE_TEXT,
  INTENT_TEXT,
  QUICK_PROVIDER_OPTIONS,
  RECORD_TEXT,
  makeReqId,
  membershipApi,
  type MembershipBillingCycle,
  type MembershipBillingType,
  type MembershipCategory,
  type MembershipDetail,
  type MembershipLoginPreset,
  type MembershipPlatformItem,
  type MembershipQuickLogin,
  type MembershipQuickProvider,
  type MembershipRecordItem,
  type MembershipRecordType,
  type MembershipRenewalIntent,
  type MembershipUsePlatform,
} from "@/services/memberships";
import { MEMBERSHIP_ICON_PRESETS } from "@/utils/membershipIcons";

const mode = ref<"create" | "edit" | "record">("create");
const id = ref(0);
const recordId = ref(0);
const editingRecord = ref<MembershipRecordItem | null>(null);
const saving = ref(false);
const uploadingIcon = ref(false);
const fxLoading = ref(false);
const includeInitial = ref(true);
const clearLicense = ref(false);
const activatedDateTouched = ref(false);
const periodStartTouched = ref(false);

const durationCount = ref("1");
const durationUnitValues: readonly DurationUnit[] = ["DAY", "MONTH", "YEAR"];
const durationUnitLabels = ["日", "月", "年"];
const durationUnitIdx = ref(1);

const categories = ref<MembershipCategory[]>([]);
const platforms = ref<MembershipPlatformItem[]>([]);
const usePlatformsDict = ref<MembershipUsePlatform[]>([]);
const quickLoginsDict = ref<MembershipQuickLogin[]>([]);
const loginPresets = ref<MembershipLoginPreset[]>([]);

const selectedUsePlatforms = ref<string[]>(["全平台"]);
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
  { value: "ONE_TIME", label: "单次" },
  { value: "RECHARGE", label: "充值" },
];
const cycleValues: MembershipBillingCycle[] = ["MONTHLY", "QUARTERLY", "YEARLY", "CUSTOM"];
const cycleLabels = cycleValues.map((k) => CYCLE_TEXT[k]);
const intentValues: MembershipRenewalIntent[] = ["PLANNED", "AUTO_RENEW", "DO_NOT_RENEW", "STOPPED"];
const intentLabels = intentValues.map((k) => INTENT_TEXT[k]);

const form = reactive({
  name: "",
  categoryId: null as number | null,
  billingType: "RECURRING" as MembershipBillingType,
  billingCycle: "MONTHLY" as MembershipBillingCycle,
  cycleDays: "",
  renewalIntent: "PLANNED" as MembershipRenewalIntent,
  statusChoice: "ACTIVE" as "ACTIVE" | "STOPPED" | "LOST",
  currentExpireDate: "",
  longTermUntil: "",
  remainingBalance: "",
  legacyFirstPurchaseDate: "",
  legacyExpireDate: "",
  remindEnabled: true,
  remindDays: "",
  seatLimit: "",
  icon: null as string | null,
  accountHint: "",
  loginAccount: "",
  loginEmail: "",
  loginPhone: "",
  quickLoginProviders: [] as MembershipQuickProvider[],
  quickLoginOther: "",
  licenseKey: "",
  websiteUrl: "",
  externalNoteUrl: "",
  description: "",
  notes: "",
});

const recForm = reactive({
  recordType: "RENEWAL" as MembershipRecordType,
  platformId: null as number | null,
  planName: "",
  purchaseDate: todayLocalIso(),
  activatedDate: todayLocalIso(),
  extendsPeriod: false,
  isEnabled: true,
  periodStart: todayLocalIso(),
  periodEnd: calcExpireByDuration(todayLocalIso(), 1, "MONTH") || "",
  originalAmount: "",
  currency: "CNY",
  exchangeRate: "",
  amountCny: "",
  orderNo: "",
  purchaseUrl: "",
  notes: "",
  resumeFromStopped: false,
});

const isEditRecord = computed(() => mode.value === "record" && Boolean(recordId.value && editingRecord.value));
const wasRecordUnactivated = computed(() => Boolean(isEditRecord.value && editingRecord.value?.isEnabled === false));
const isTargetAutoRenew = computed(() => targetDetail.value?.renewalIntent === "AUTO_RENEW");
const hasUnactivatedRecords = computed(() =>
  Boolean(mode.value === "edit" && targetDetail.value?.records?.some((r) => r.isEnabled === false)),
);
const autoRenewBlocked = computed(() =>
  mode.value === "edit"
    ? hasUnactivatedRecords.value
    : form.billingType === "RECURRING" && includeInitial.value && !recForm.isEnabled,
);

const isRecordRecurringPeriod = computed(
  () =>
    targetDetail.value?.billingType === "RECURRING" &&
    (recForm.recordType !== "UPGRADE" || recForm.extendsPeriod),
);

const quickLoginOptions = computed(() => {
  if (quickLoginsDict.value.length) {
    return quickLoginsDict.value.map((q) => ({ value: q.code, label: q.name }));
  }
  return QUICK_PROVIDER_OPTIONS;
});

const allUsePlatformChoices = computed(() => {
  const names = usePlatformsDict.value.length
    ? usePlatformsDict.value.map((u) => u.name)
    : ["全平台", "iOS", "macOS", "Windows", "Android", "Web"];
  const set = new Set<string>(names);
  for (const s of selectedUsePlatforms.value) {
    if (s) set.add(s);
  }
  return Array.from(set);
});

const statusValues = computed<Array<"ACTIVE" | "STOPPED" | "LOST">>(() =>
  form.billingType === "PERMANENT" ? ["ACTIVE", "STOPPED", "LOST"] : ["ACTIVE", "STOPPED"],
);
const statusLabels = computed(() =>
  statusValues.value.map((v) => (v === "ACTIVE" ? "使用中" : v === "STOPPED" ? "已停用" : "丢失")),
);
const statusIdx = computed(() => Math.max(0, statusValues.value.indexOf(form.statusChoice)));

const catNames = computed(() => ["未分类", ...categories.value.map((c) => c.name)]);
const catIdx = computed(() => {
  if (form.categoryId == null) return 0;
  const idx = categories.value.findIndex((c) => c.id === form.categoryId);
  return idx >= 0 ? idx + 1 : 0;
});
const selectedCatName = computed(() => catNames.value[catIdx.value] || "未分类");
const selectedCatColor = computed(() => {
  if (form.categoryId == null) return "";
  return categories.value.find((c) => c.id === form.categoryId)?.color || "";
});

const platformLabels = computed(() => ["不选择", ...platforms.value.map((p) => p.name)]);
const platformIdx = computed(() => {
  if (recForm.platformId == null) return 0;
  const idx = platforms.value.findIndex((p) => p.id === recForm.platformId);
  return idx >= 0 ? idx + 1 : 0;
});
const selectedPlatformName = computed(() => platformLabels.value[platformIdx.value] || "不选择");

const cycleIdx = computed(() => Math.max(0, cycleValues.indexOf(form.billingCycle)));
const intentIdx = computed(() => Math.max(0, intentValues.indexOf(form.renewalIntent)));
const currencyIdx = computed(() => Math.max(0, currencies.indexOf(recForm.currency)));

const recordTypeValues = computed<MembershipRecordType[]>(() => {
  const bt = targetDetail.value?.billingType;
  let opts: MembershipRecordType[];
  if (bt === "RECHARGE") opts = ["TOPUP", "GIFT"];
  else if (bt === "ONE_TIME") opts = ["INITIAL", "UPGRADE", "GIFT"];
  else if (bt === "PERMANENT") opts = ["UPGRADE", "GIFT"];
  else opts = ["RENEWAL", "UPGRADE", "GIFT"];
  if (isEditRecord.value && editingRecord.value?.recordType === "INITIAL" && !opts.includes("INITIAL")) {
    return ["INITIAL", ...opts];
  }
  return opts;
});
const recordTypeLabels = computed(() => recordTypeValues.value.map((k) => RECORD_TEXT[k]));
const recordTypeIdx = computed(() => Math.max(0, recordTypeValues.value.indexOf(recForm.recordType)));

const estimatedDurationDays = computed(() => {
  const n = Math.max(1, Number(durationCount.value) || 1);
  const u = durationUnitValues[durationUnitIdx.value] || "MONTH";
  if (u === "YEAR") return n * 365;
  if (u === "MONTH") return n * 30;
  return n;
});

const currentCycleSnapshot = computed<MembershipBillingCycle>(() => {
  const n = Math.max(1, Number(durationCount.value) || 1);
  const u = durationUnitValues[durationUnitIdx.value] || "MONTH";
  if (u === "YEAR" && n === 1) return "YEARLY";
  if (u === "MONTH" && n === 3) return "QUARTERLY";
  if (u === "MONTH" && n === 1) return "MONTHLY";
  return "CUSTOM";
});

const pageTitle = computed(() => {
  if (mode.value === "record") return isEditRecord.value ? "编辑流水" : "记录续费 / 充值";
  return mode.value === "edit" ? "编辑会员" : "新建数字会员";
});

function parseUsePlatforms(raw?: string | null): string[] {
  if (!raw) return [];
  return Array.from(new Set(raw.split(/[,，/]+/).map((s) => s.trim()).filter(Boolean)));
}

function serializeUsePlatforms(list: string[]): string | null {
  const cleaned = Array.from(new Set(list.map((s) => s.trim()).filter(Boolean)));
  return cleaned.length ? cleaned.join(", ").slice(0, 128) : null;
}

function toggleUsePlatform(name: string) {
  const idx = selectedUsePlatforms.value.indexOf(name);
  if (idx >= 0) selectedUsePlatforms.value.splice(idx, 1);
  else selectedUsePlatforms.value.push(name);
}

function switchBillingType(next: MembershipBillingType) {
  form.billingType = next;
  if (next === "RECURRING") {
    if (form.billingCycle === "NONE") form.billingCycle = "MONTHLY";
    if (form.renewalIntent === "NONE") form.renewalIntent = "PLANNED";
    if (form.statusChoice === "LOST") form.statusChoice = "ACTIVE";
    initDurationFromCycle(form.billingCycle, Number(form.cycleDays) || null);
    syncMobilePeriodEnd();
  } else {
    if ((next === "ONE_TIME" || next === "RECHARGE") && form.statusChoice === "LOST") form.statusChoice = "ACTIVE";
  }
  if (next !== "PERMANENT") {
    form.longTermUntil = "";
  }
  if (next !== "RECHARGE") {
    form.remainingBalance = "";
  }
}

function initDurationFromCycle(cycle: MembershipBillingCycle | null | undefined, cycleDays?: number | null) {
  if (cycle === "YEARLY") {
    durationCount.value = "1";
    durationUnitIdx.value = 2;
  } else if (cycle === "QUARTERLY") {
    durationCount.value = "3";
    durationUnitIdx.value = 1;
  } else if (cycle === "CUSTOM") {
    durationCount.value = String(Math.max(1, cycleDays || 30));
    durationUnitIdx.value = 0;
  } else {
    durationCount.value = "1";
    durationUnitIdx.value = 1;
  }
}

function inferDuration(startIso?: string | null, endIso?: string | null): { count: number; unitIdx: number } {
  if (!startIso || !endIso) return { count: 1, unitIdx: 1 };
  const s = new Date(`${startIso}T00:00:00`);
  const e = new Date(`${endIso}T00:00:00`);
  if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime()) || e < s) return { count: 1, unitIdx: 1 };
  for (let y = 1; y <= 10; y++) {
    if (calcExpireByDuration(startIso, y, "YEAR") === endIso) return { count: y, unitIdx: 2 };
  }
  for (let m = 1; m <= 36; m++) {
    if (calcExpireByDuration(startIso, m, "MONTH") === endIso) return { count: m, unitIdx: 1 };
  }
  const diffDays = Math.round((e.getTime() - s.getTime()) / 86_400_000) + 1;
  return { count: Math.max(1, diffDays), unitIdx: 0 };
}

function syncMobilePeriodEnd() {
  const needPeriod = mode.value === "record"
    ? isRecordRecurringPeriod.value && recForm.isEnabled
    : form.billingType === "RECURRING" && recForm.isEnabled;
  if (!needPeriod) {
    recForm.periodEnd = "";
    return;
  }
  const n = Math.max(1, Number(durationCount.value) || 1);
  const unit = durationUnitValues[durationUnitIdx.value] || "MONTH";
  recForm.periodEnd = calcExpireByDuration(recForm.periodStart, n, unit) || "";
}

function onCategoryChange(e: any) {
  const idx = Number(e?.detail?.value || 0);
  form.categoryId = idx === 0 ? null : (categories.value[idx - 1]?.id ?? null);
}

function onPlatformChange(e: any) {
  const idx = Number(e?.detail?.value || 0);
  recForm.platformId = idx === 0 ? null : (platforms.value[idx - 1]?.id ?? null);
}

function onCycleChange(e: any) {
  const next = cycleValues[Number(e?.detail?.value || 0)] || "MONTHLY";
  form.billingCycle = next;
  if (mode.value === "create") {
    initDurationFromCycle(next, Number(form.cycleDays) || null);
    syncMobilePeriodEnd();
  }
}

function onCycleDaysInput() {
  if (mode.value === "create" && form.billingCycle === "CUSTOM") {
    const days = Number(form.cycleDays);
    if (Number.isFinite(days) && days >= 1) {
      durationCount.value = String(Math.floor(days));
      durationUnitIdx.value = 0;
      syncMobilePeriodEnd();
    }
  }
}

function onIntentChange(e: any) {
  const next = intentValues[Number(e?.detail?.value || 0)] || "PLANNED";
  if (next === "AUTO_RENEW" && autoRenewBlocked.value && form.renewalIntent !== "AUTO_RENEW") {
    uni.showToast({ title: "存在未启用流水，暂不可开启自动续费", icon: "none" });
    return;
  }
  form.renewalIntent = next;
}

function onStatusChange(e: any) {
  const next = statusValues.value[Number(e?.detail?.value || 0)] || "ACTIVE";
  form.statusChoice = next;
}

function onRecordTypeChange(e: any) {
  recForm.recordType = recordTypeValues.value[Number(e?.detail?.value || 0)] || "RENEWAL";
  if (recForm.recordType !== "UPGRADE") recForm.extendsPeriod = false;
  syncMobilePeriodEnd();
}

function onExtendsPeriodChange(e: any) {
  recForm.extendsPeriod = Boolean(e?.detail?.value);
  if (recForm.extendsPeriod && recForm.isEnabled) {
    const today = todayLocalIso();
    if (!recForm.activatedDate) recForm.activatedDate = recForm.purchaseDate || today;
    if (!recForm.periodStart) {
      recForm.periodStart =
        targetDetail.value?.currentExpireDate && targetDetail.value.currentExpireDate >= recForm.activatedDate
          ? addDaysLocal(targetDetail.value.currentExpireDate, 1)
          : recForm.activatedDate;
    }
  }
  syncMobilePeriodEnd();
}

function onRecordEnabledChange(e: any) {
  recForm.isEnabled = Boolean(e?.detail?.value);
  if (recForm.isEnabled) {
    const today = todayLocalIso();
    if (!recForm.activatedDate) recForm.activatedDate = recForm.purchaseDate || today;
    recForm.periodStart =
      targetDetail.value?.currentExpireDate && targetDetail.value.currentExpireDate >= recForm.activatedDate
        ? addDaysLocal(targetDetail.value.currentExpireDate, 1)
        : recForm.activatedDate;
    syncMobilePeriodEnd();
  } else {
    recForm.activatedDate = "";
    recForm.periodStart = "";
    recForm.periodEnd = "";
  }
}

function onInitialEnabledChange(e: any) {
  recForm.isEnabled = Boolean(e?.detail?.value);
  if (recForm.isEnabled) {
    const today = todayLocalIso();
    if (!recForm.activatedDate) recForm.activatedDate = recForm.purchaseDate || today;
    if (!recForm.periodStart) recForm.periodStart = recForm.activatedDate;
    syncMobilePeriodEnd();
  } else {
    recForm.activatedDate = "";
    recForm.periodStart = "";
    recForm.periodEnd = "";
    if (form.renewalIntent === "AUTO_RENEW") {
      form.renewalIntent = "PLANNED";
    }
  }
}

function onPurchaseDateChange(e: any) {
  const val = String(e?.detail?.value || "");
  recForm.purchaseDate = val;
  if (!isEditRecord.value && recForm.isEnabled) {
    if (!activatedDateTouched.value) {
      recForm.activatedDate = val;
    }
    if (!periodStartTouched.value && val) {
      recForm.periodStart = val;
      syncMobilePeriodEnd();
    }
  }
}

function onActivatedDateChange(e: any) {
  activatedDateTouched.value = true;
  const val = String(e?.detail?.value || "");
  recForm.activatedDate = val;
  if (val) {
    recForm.periodStart = val;
    syncMobilePeriodEnd();
  }
}

function onPeriodStartChange(e: any) {
  periodStartTouched.value = true;
  recForm.periodStart = String(e?.detail?.value || "");
  syncMobilePeriodEnd();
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
    const rawRate = Number(res.rate);
    recForm.exchangeRate = Number(rawRate.toFixed(rawRate < 1 ? 6 : 4)).toString();
    recalcMobileCny();
  } catch {
    uni.showToast({ title: "汇率暂不可用，请手填", icon: "none" });
  } finally {
    fxLoading.value = false;
  }
}

function onCurrencyChange(e: any) {
  recForm.currency = currencies[Number(e?.detail?.value || 0)] || "CNY";
  if (recForm.currency === "CNY") {
    recForm.exchangeRate = "";
    recForm.amountCny = "";
  } else {
    void loadMobileFxRate(recForm.currency);
  }
}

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

function parseOptionalInt(raw: string): number | null {
  const t = raw.trim();
  if (!t) return null;
  const n = Number(t);
  return Number.isInteger(n) ? n : NaN;
}

async function submit() {
  if (saving.value) return;
  saving.value = true;
  try {
    if (mode.value === "record" && id.value) {
      syncMobilePeriodEnd();
      const showPeriod = isRecordRecurringPeriod.value && recForm.isEnabled;
      const basePayload: Record<string, unknown> = {
        recordType: recForm.recordType,
        planName: recForm.planName.trim() || null,
        platformId: recForm.platformId ?? null,
        purchaseDate: recForm.purchaseDate || null,
        extendsPeriod: targetDetail.value?.billingType === "RECURRING" && recForm.recordType === "UPGRADE" ? recForm.extendsPeriod : false,
        isEnabled: isRecordRecurringPeriod.value ? recForm.isEnabled : true,
        activatedDate: showPeriod ? (recForm.activatedDate || recForm.purchaseDate || null) : null,
        billingCycleSnapshot: isRecordRecurringPeriod.value ? currentCycleSnapshot.value : null,
        periodDays: isRecordRecurringPeriod.value && !recForm.isEnabled ? estimatedDurationDays.value : undefined,
        periodStart: showPeriod ? (recForm.periodStart || null) : null,
        periodEnd: showPeriod ? (recForm.periodEnd || null) : null,
        originalAmount: recForm.originalAmount !== "" ? Number(recForm.originalAmount) : null,
        currency: recForm.currency,
        exchangeRate: recForm.currency === "CNY" ? null : (recForm.exchangeRate !== "" ? Number(recForm.exchangeRate) : null),
        amountCny: recForm.currency === "CNY" ? null : (recForm.amountCny !== "" ? Number(recForm.amountCny) : null),
        orderNo: recForm.orderNo.trim() || null,
        purchaseUrl: recForm.purchaseUrl.trim() || null,
        notes: recForm.notes.trim() || null,
      };
      if (isEditRecord.value && editingRecord.value) {
        await membershipApi.updateRecord(id.value, editingRecord.value.id, basePayload);
        uni.showToast({ title: "流水已更新", icon: "success" });
      } else {
        await membershipApi.createRecord(id.value, {
          ...basePayload,
          clientRequestId: makeReqId(),
          expectedCurrentExpireDate:
            recForm.recordType === "RENEWAL" && recForm.isEnabled
              ? (targetDetail.value?.currentExpireDate ?? null)
              : undefined,
          resumeFromStopped: recForm.resumeFromStopped || undefined,
          updateRenewalIntent: recForm.resumeFromStopped ? "PLANNED" : undefined,
        });
        uni.showToast({ title: "已保存", icon: "success" });
      }
      setTimeout(() => uni.navigateBack(), 400);
      return;
    }

    if (!form.name.trim()) {
      uni.showToast({ title: "请填写会员名称", icon: "none" });
      return;
    }
    let parsedCycleDays: number | null = null;
    if (form.billingType === "RECURRING" && form.billingCycle === "CUSTOM") {
      parsedCycleDays = parseOptionalInt(form.cycleDays);
      if (parsedCycleDays == null || Number.isNaN(parsedCycleDays) || parsedCycleDays < 1 || parsedCycleDays > 3650) {
        uni.showToast({ title: "自定义周期天数须在 1~3650 之间", icon: "none" });
        return;
      }
    }
    const parsedRemindDays = form.billingType === "RECURRING" ? parseOptionalInt(form.remindDays) : null;
    if (parsedRemindDays != null && (Number.isNaN(parsedRemindDays) || parsedRemindDays < 1 || parsedRemindDays > 365)) {
      uni.showToast({ title: "提醒天数须在 1~365 之间", icon: "none" });
      return;
    }

    if (mode.value === "edit" && id.value) {
      const payload: Record<string, unknown> = {
        name: form.name.trim(),
        categoryId: form.categoryId ?? null,
        billingType: form.billingType,
        billingCycle: form.billingType === "RECURRING" ? (form.billingCycle === "NONE" ? "MONTHLY" : form.billingCycle) : "NONE",
        cycleDays: form.billingType === "RECURRING" && form.billingCycle === "CUSTOM" ? parsedCycleDays : null,
        usePlatform: serializeUsePlatforms(selectedUsePlatforms.value),
        seatLimit: form.seatLimit.trim() || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint.trim() || null,
        loginAccount: useAccount.value ? (form.loginAccount.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes("OTHER") ? (form.quickLoginOther.trim() || null) : null,
        websiteUrl: form.websiteUrl.trim() || null,
        externalNoteUrl: form.externalNoteUrl.trim() || null,
        description: form.description.trim() || null,
        notes: form.notes || null,
        currentExpireDate: form.billingType === "RECURRING" ? (form.currentExpireDate || null) : null,
        longTermUntil: form.billingType === "PERMANENT" ? (form.longTermUntil || null) : null,
        ...(form.billingType === "RECHARGE" && form.remainingBalance.trim() !== ""
          ? { remainingBalance: Math.max(0, Number(form.remainingBalance)) }
          : {}),
        remindEnabled: form.billingType === "RECURRING" ? form.remindEnabled : false,
        remindDays: form.billingType === "RECURRING" ? parsedRemindDays : null,
      };
      if (clearLicense.value) {
        payload.licenseKey = null;
      } else if (form.licenseKey.trim()) {
        payload.licenseKey = form.licenseKey.trim();
      }
      await membershipApi.update(id.value, payload);

      const prevStatus: "ACTIVE" | "STOPPED" | "LOST" =
        targetDetail.value?.manualStatus === "STOPPED"
          ? "STOPPED"
          : targetDetail.value?.manualStatus === "LOST"
            ? "LOST"
            : "ACTIVE";
      if (form.statusChoice !== prevStatus) {
        await membershipApi.updateStatus(id.value, form.statusChoice);
      }
      if (
        form.billingType === "RECURRING" &&
        form.renewalIntent !== "NONE" &&
        form.renewalIntent !== targetDetail.value?.renewalIntent
      ) {
        await membershipApi.updateIntent(id.value, form.renewalIntent);
      }
      uni.showToast({ title: "已更新", icon: "success" });
      setTimeout(() => uni.navigateBack(), 400);
    } else {
      syncMobilePeriodEnd();
      const initialRecord = includeInitial.value
        ? {
            clientRequestId: makeReqId(),
            recordType: "INITIAL",
            planName: recForm.planName.trim() || null,
            platformId: recForm.platformId ?? null,
            purchaseDate: recForm.purchaseDate || null,
            isEnabled: form.billingType === "RECURRING" ? recForm.isEnabled : true,
            activatedDate: form.billingType === "RECURRING" && recForm.isEnabled ? (recForm.activatedDate || recForm.purchaseDate || null) : null,
            billingCycleSnapshot: form.billingType === "RECURRING" ? currentCycleSnapshot.value : null,
            periodDays: form.billingType === "RECURRING" && !recForm.isEnabled ? estimatedDurationDays.value : null,
            periodStart: form.billingType === "RECURRING" && recForm.isEnabled ? (recForm.periodStart || null) : null,
            periodEnd: form.billingType === "RECURRING" && recForm.isEnabled ? (recForm.periodEnd || null) : null,
            originalAmount: recForm.originalAmount !== "" ? Number(recForm.originalAmount) : null,
            currency: recForm.currency,
            exchangeRate: recForm.currency === "CNY" ? undefined : (recForm.exchangeRate !== "" ? Number(recForm.exchangeRate) : null),
            amountCny: recForm.currency === "CNY" ? undefined : (recForm.amountCny !== "" ? Number(recForm.amountCny) : null),
            orderNo: recForm.orderNo.trim() || null,
            purchaseUrl: recForm.purchaseUrl.trim() || null,
            notes: recForm.notes.trim() || null,
          }
        : undefined;

      const newId = await membershipApi.create({
        clientRequestId: makeReqId(),
        name: form.name.trim(),
        categoryId: form.categoryId ?? null,
        billingType: form.billingType,
        billingCycle: form.billingType === "RECURRING" ? form.billingCycle : "NONE",
        cycleDays: form.billingType === "RECURRING" && form.billingCycle === "CUSTOM" ? parsedCycleDays : null,
        renewalIntent: form.billingType === "RECURRING" ? (form.renewalIntent === "NONE" ? "PLANNED" : form.renewalIntent) : "NONE",
        usePlatform: serializeUsePlatforms(selectedUsePlatforms.value),
        seatLimit: form.seatLimit.trim() || null,
        icon: form.icon ?? null,
        accountHint: form.accountHint.trim() || null,
        loginAccount: useAccount.value ? (form.loginAccount.trim() || null) : null,
        loginEmail: useEmail.value ? (form.loginEmail.trim() || null) : null,
        loginPhone: usePhone.value ? (form.loginPhone.trim() || null) : null,
        quickLoginProviders: useQuick.value ? [...form.quickLoginProviders] : [],
        quickLoginOther: useQuick.value && form.quickLoginProviders.includes("OTHER") ? (form.quickLoginOther.trim() || null) : null,
        licenseKey: form.licenseKey.trim() || null,
        websiteUrl: form.websiteUrl.trim() || null,
        externalNoteUrl: form.externalNoteUrl.trim() || null,
        description: form.description.trim() || null,
        notes: form.notes || null,
        legacyFirstPurchaseDate: !includeInitial.value ? (form.legacyFirstPurchaseDate || null) : null,
        legacyExpireDate: !includeInitial.value && form.billingType === "RECURRING" ? (form.legacyExpireDate || null) : null,
        longTermUntil: form.billingType === "PERMANENT" ? (form.longTermUntil || null) : null,
        remainingBalance: form.billingType === "RECHARGE" && form.remainingBalance.trim() !== ""
          ? Math.max(0, Number(form.remainingBalance))
          : null,
        remindEnabled: form.billingType === "RECURRING" ? form.remindEnabled : false,
        remindDays: form.billingType === "RECURRING" ? parsedRemindDays : null,
        initialRecord,
      });
      uni.showToast({ title: "已创建", icon: "success" });
      uni.redirectTo({ url: `/pages/memberships/detail?id=${newId}` });
    }
  } catch (e) {
    uni.showToast({ title: (e as Error).message || "保存失败", icon: "none" });
  } finally {
    saving.value = false;
  }
}

onLoad(async (q) => {
  if (q?.mode === "edit" || q?.mode === "record") mode.value = q.mode;
  id.value = Number(q?.id || 0);
  recordId.value = Number(q?.recordId || 0);

  const [cats, plats, ups, qls, presets] = await Promise.all([
    membershipApi.categories().catch(() => []),
    membershipApi.platforms().catch(() => []),
    membershipApi.usePlatforms().catch(() => []),
    membershipApi.quickLogins().catch(() => []),
    membershipApi.loginPresets().catch(() => []),
  ]);
  categories.value = cats;
  platforms.value = plats;
  usePlatformsDict.value = ups;
  quickLoginsDict.value = qls;
  loginPresets.value = presets;

  if (mode.value === "create" && !form.categoryId && categories.value.length) {
    form.categoryId = categories.value[0].id;
  }

  if (id.value) {
    const d = await membershipApi.detail(id.value).catch(() => undefined);
    if (d) {
      targetDetail.value = d;
      form.name = d.name;
      form.categoryId = d.categoryId ?? null;
      form.billingType = d.billingType;
      form.billingCycle = d.billingCycle;
      form.cycleDays = d.cycleDays != null ? String(d.cycleDays) : "";
      form.renewalIntent = d.renewalIntent === "NONE" ? "PLANNED" : d.renewalIntent;
      form.statusChoice = d.manualStatus === "STOPPED" ? "STOPPED" : d.manualStatus === "LOST" ? "LOST" : "ACTIVE";
      form.currentExpireDate = d.currentExpireDate || "";
      form.longTermUntil = d.longTermUntil || "";
      form.remainingBalance = d.billingType === "RECHARGE" && d.remainingBalance != null ? String(d.remainingBalance) : "";
      form.remindEnabled = d.remindEnabled;
      form.remindDays = d.remindDays != null ? String(d.remindDays) : "";
      form.seatLimit = d.seatLimit || "";
      selectedUsePlatforms.value = parseUsePlatforms(d.usePlatform);
      form.icon = d.icon ?? null;
      form.accountHint = d.accountHint || "";
      form.loginAccount = d.loginAccount || "";
      form.loginEmail = d.loginEmail || "";
      form.loginPhone = d.loginPhone || "";
      form.quickLoginProviders = [...(d.quickLoginProviders || [])];
      form.quickLoginOther = d.quickLoginOther || "";
      form.websiteUrl = d.websiteUrl || "";
      form.externalNoteUrl = d.externalNoteUrl || "";
      form.description = d.description || "";
      form.notes = d.notes || "";
      useAccount.value = Boolean(d.loginAccount);
      useEmail.value = Boolean(d.loginEmail);
      usePhone.value = Boolean(d.loginPhone);
      useQuick.value = form.quickLoginProviders.length > 0;

      if (mode.value === "record") {
        const targetRec = recordId.value ? d.records?.find((item) => item.id === recordId.value) || null : null;
        if (targetRec) {
          editingRecord.value = targetRec;
          const rEnabled = targetRec.isEnabled !== false;
          recForm.recordType = targetRec.recordType;
          recForm.platformId = targetRec.platformId ?? null;
          recForm.planName = targetRec.planName || "";
          recForm.purchaseDate = targetRec.purchaseDate || "";
          recForm.activatedDate = targetRec.activatedDate || (rEnabled ? (targetRec.purchaseDate || "") : "");
          recForm.extendsPeriod = Boolean(targetRec.extendsPeriod);
          recForm.isEnabled = rEnabled;
          recForm.periodStart = targetRec.periodStart || "";
          recForm.periodEnd = targetRec.periodEnd || "";
          recForm.originalAmount = targetRec.originalAmount != null ? String(targetRec.originalAmount) : "";
          recForm.currency = targetRec.currency || "CNY";
          recForm.exchangeRate = recForm.currency !== "CNY" && targetRec.exchangeRate != null ? String(targetRec.exchangeRate) : "";
          recForm.amountCny = recForm.currency !== "CNY" && targetRec.amountCny != null ? String(targetRec.amountCny) : "";
          recForm.orderNo = targetRec.orderNo || "";
          recForm.purchaseUrl = targetRec.purchaseUrl || "";
          recForm.notes = targetRec.notes || "";
          activatedDateTouched.value = true;
          if (!rEnabled && targetRec.periodDays && targetRec.periodDays > 0) {
            if (targetRec.billingCycleSnapshot === "YEARLY") {
              durationCount.value = "1";
              durationUnitIdx.value = 2;
            } else if (targetRec.billingCycleSnapshot === "QUARTERLY") {
              durationCount.value = "3";
              durationUnitIdx.value = 1;
            } else if (targetRec.billingCycleSnapshot === "MONTHLY") {
              durationCount.value = "1";
              durationUnitIdx.value = 1;
            } else {
              durationCount.value = String(targetRec.periodDays);
              durationUnitIdx.value = 0;
            }
          } else {
            const inf = inferDuration(targetRec.periodStart, targetRec.periodEnd);
            durationCount.value = String(inf.count);
            durationUnitIdx.value = inf.unitIdx;
          }
        } else {
          recForm.recordType = d.billingType === "RECHARGE" ? "TOPUP" : d.billingType === "ONE_TIME" ? "INITIAL" : d.billingType === "PERMANENT" ? "UPGRADE" : "RENEWAL";
          const today = todayLocalIso();
          const start = d.currentExpireDate && d.currentExpireDate >= today ? addDaysLocal(d.currentExpireDate, 1) : today;
          initDurationFromCycle(d.billingCycle, d.cycleDays);
          recForm.purchaseDate = today;
          recForm.activatedDate = today;
          recForm.isEnabled = true;
          recForm.extendsPeriod = false;
          recForm.periodStart = start;
          recForm.resumeFromStopped = d.manualStatus === "STOPPED";
          syncMobilePeriodEnd();

          const last = d.records?.[0];
          if (last) {
            recForm.planName = last.planName || "";
            recForm.platformId = last.platformId ?? null;
            if (last.originalAmount != null) recForm.originalAmount = String(last.originalAmount);
            const nextCur = last.currency || "CNY";
            recForm.currency = nextCur;
            if (nextCur !== "CNY") {
              if (last.exchangeRate != null) {
                recForm.exchangeRate = String(last.exchangeRate);
                recForm.amountCny = last.amountCny != null ? String(last.amountCny) : "";
                if (!recForm.amountCny) recalcMobileCny();
              } else {
                void loadMobileFxRate(nextCur);
              }
            }
          }
        }
      }
    }
  }
});
</script>

<style scoped>
.m-editor-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 104px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 17px; font-weight: 700; color: #171915; }
.form-card { padding: 16px; border-radius: 20px; background: #fff; border: 1px solid #ecefe8; }
.type-seg { display: flex; gap: 6px; padding: 4px; border-radius: 12px; background: #eef0eb; margin-bottom: 8px; }
.seg-item { flex: 1; height: 34px; border-radius: 9px; display: flex; align-items: center; justify-content: center; font-size: 12.5px; font-weight: 600; color: #4e534b; }
.seg-item.active { background: #0f100e; color: #b7ff3c; }
.label { display: block; margin: 12px 0 6px; font-size: 12px; font-weight: 600; color: #4e534b; }
.req { color: #d94b4b; }
.warn-hint { display: block; margin-top: 6px; font-size: 11px; color: #a6670b; }
.fx-row, .dur-row { display: flex; align-items: center; gap: 8px; }
.fx-btn { height: 42px; padding: 0 14px; border-radius: 12px; background: #0f100e; color: #b7ff3c; display: flex; align-items: center; font-size: 12px; font-weight: 600; flex: 0 0 auto; }
.clear-btn { height: 42px; padding: 0 12px; border-radius: 12px; background: #eef0eb; color: #4e534b; display: flex; align-items: center; font-size: 12px; font-weight: 600; flex: 0 0 auto; }
.dur-unit { min-width: 72px; justify-content: center; }
.calc-hint { display: block; margin-top: 6px; font-size: 11.5px; color: #4e534b; }
.cat-picker-inline { display: flex; align-items: center; gap: 8px; }
.cat-dot-mobile { width: 8px; height: 8px; border-radius: 999px; flex: 0 0 8px; }
.switch-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 12px; padding: 8px 12px; border-radius: 12px; background: #f5f6f3; }
.switch-copy { flex: 1; min-width: 0; }
.switch-label { display: block; font-size: 13px; font-weight: 600; color: #171915; }
.switch-sub { display: block; margin-top: 2px; font-size: 11px; color: #7a8075; }
.chip-row { display: flex; flex-wrap: wrap; gap: 8px; }
.chip-row.compact { display: inline-flex; flex-wrap: nowrap; padding-top: 6px; }
.mode-chip { height: 32px; padding: 0 13px; border-radius: 999px; background: #f5f6f3; border: 1px solid #e2e6dd; display: flex; align-items: center; font-size: 12px; font-weight: 600; color: #4e534b; }
.mode-chip.active { background: #0f100e; border-color: #0f100e; color: #b7ff3c; }
.quick-preset-scroll { width: 100%; white-space: nowrap; }
.preset-chip { height: 28px; padding: 0 11px; border-radius: 999px; background: #ecffc9; color: #365200; display: flex; align-items: center; font-size: 11.5px; font-weight: 600; }
.input-box, .picker-box { height: 42px; padding: 0 12px; border-radius: 12px; background: #f5f6f3; display: flex; align-items: center; font-size: 13.5px; color: #171915; }
.textarea-box { width: 100%; min-height: 76px; padding: 10px 12px; border-radius: 12px; background: #f5f6f3; font-size: 13px; color: #171915; box-sizing: border-box; }
.icon-scroll { width: 100%; white-space: nowrap; }
.icon-row { display: inline-flex; align-items: center; gap: 8px; padding: 2px 0; }
.icon-pick { padding: 3px; border-radius: 10px; border: 2px solid transparent; }
.icon-pick.selected { border-color: #b7ff3c; }
.upload-chip { height: 34px; padding: 0 12px; border-radius: 10px; background: #eef0eb; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 600; color: #171915; }
.bottom-bar { position: fixed; left: 0; right: 0; bottom: 0; padding: 12px 16px calc(16px + env(safe-area-inset-bottom)); background: #fff; border-top: 1px solid #ecefe8; z-index: var(--z-sticky, 200); }
.pri-btn { height: 48px; max-width: var(--app-control-max, 680px); margin: 0 auto; border-radius: 999px; background: #b7ff3c; color: #0f100e; font-size: 15px; font-weight: 700; display: flex; align-items: center; justify-content: center; }

/* 小米 18 Fold 展开内屏：表单卡片居中阅读宽度，避免单列输入框过度拉伸 */
@media (min-width: 580px) {
  .m-editor-page {
    padding-left: 24px;
    padding-right: 24px;
  }
  .top-bar,
  .form-card {
    max-width: var(--app-control-max, 720px);
    margin-left: auto;
    margin-right: auto;
  }
  .form-card {
    padding: 20px 24px;
  }
}
</style>
