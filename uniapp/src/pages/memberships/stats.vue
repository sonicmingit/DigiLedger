<template>
  <view class="page m-stats-page">
    <view class="top-bar">
      <PageBackButton fallback="/pages/memberships/index" />
      <text class="top-title">会员统计</text>
      <view style="width: 44px" />
    </view>

    <view v-if="loading" class="state-txt">加载中…</view>
    <view v-else-if="error" class="state-txt err touch" @click="load">{{ error }}，点击重试</view>

    <template v-else-if="summary">
      <view class="hero-card">
        <text class="hero-lbl">全时段总支出（独立于硬件）</text>
        <text class="hero-val">¥{{ Number(summary.totalSpendCny || 0).toFixed(2) }}</text>
        <text class="hero-sub">
          预估月均 ¥{{ Number(summary.estimatedMonthlyRecurringCny || 0).toFixed(2) }}
          <template v-if="summary.undatedSpendCny > 0"> · 未定日 ¥{{ summary.undatedSpendCny.toFixed(0) }}</template>
        </text>
      </view>

      <view class="card-block">
        <text class="block-title">分类总支出</text>
        <view v-for="c in summary.byCategory" :key="c.categoryCode" class="cat-row">
          <view class="cat-top">
            <text class="cat-name">{{ c.categoryName }} ({{ c.membershipCount }})</text>
            <text class="cat-amt">¥{{ Number(c.totalSpendCny || 0).toFixed(2) }}</text>
          </view>
          <view class="track">
            <view
              class="fill"
              :style="{
                width: `${c.totalSpendCny > 0 ? Math.max(4, (c.totalSpendCny / maxCat) * 100) : 0}%`,
                background: c.color || '#b7ff3c',
              }"
            />
          </view>
        </view>
      </view>

      <view class="note-card">
        <text class="note-txt">
          数据提示：缺原价 {{ summary.missingAmountRecordCount }} · 待折算外币 {{ summary.pendingFxRecordCount }} · 无流水 {{ summary.noRecordMembershipCount }}
        </text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import { membershipApi, type MembershipSummary } from "@/services/memberships";

const loading = ref(false);
const error = ref("");
const summary = ref<MembershipSummary>();
const maxCat = computed(() => Math.max(1, ...(summary.value?.byCategory.map((c) => c.totalSpendCny) || [1])));

async function load() {
  loading.value = true;
  error.value = "";
  try {
    summary.value = await membershipApi.summary("year");
  } catch (e) {
    error.value = (e as Error).message || "加载失败";
  } finally {
    loading.value = false;
  }
}

onShow(() => { load(); });
</script>

<style scoped>
.m-stats-page { padding: calc(max(var(--status-bar-height, 0px), 12px) + 10px) 16px 40px; background: #f5f6f3; min-height: 100vh; }
.top-bar { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
.top-title { font-size: 17px; font-weight: 700; color: #171915; }
.state-txt { padding: 48px 0; text-align: center; font-size: 13px; color: #7a8075; }
.state-txt.err { color: #d94b4b; }
.hero-card { padding: 20px; border-radius: 22px; background: #0f100e; margin-bottom: 12px; }
.hero-lbl { display: block; font-size: 12px; color: rgba(255,255,255,0.65); }
.hero-val { display: block; margin-top: 6px; font-size: 30px; font-weight: 800; color: #fff; }
.hero-sub { display: block; margin-top: 6px; font-size: 12px; color: #b7ff3c; }
.card-block { padding: 16px; border-radius: 18px; background: #fff; border: 1px solid #ecefe8; margin-bottom: 12px; }
.block-title { display: block; font-size: 14px; font-weight: 700; margin-bottom: 12px; }
.cat-row { margin-bottom: 12px; }
.cat-top { display: flex; justify-content: space-between; font-size: 12.5px; margin-bottom: 5px; }
.cat-name { color: #4e534b; }
.cat-amt { font-weight: 700; color: #171915; }
.track { height: 8px; border-radius: 999px; background: #eef0eb; overflow: hidden; }
.fill { height: 100%; border-radius: 999px; }
.note-card { padding: 12px 14px; border-radius: 14px; background: #fff3d9; }
.note-txt { font-size: 11.5px; color: #a6670b; }
</style>
