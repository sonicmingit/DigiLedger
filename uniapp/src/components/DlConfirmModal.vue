<template>
  <view v-if="visible" class="dl-confirm-mask" @click="onCancel">
    <view class="dl-confirm-shell" @click.stop>
      <view class="dl-confirm-head">
        <view class="dl-confirm-head-left">
          <view class="dl-confirm-badge" :class="tone">
            <text>{{ badgeText }}</text>
          </view>
          <text class="dl-confirm-title">{{ title }}</text>
        </view>
        <view class="dl-confirm-close touch" role="button" aria-label="关闭" @click="onCancel">
          <text>×</text>
        </view>
      </view>
      <view class="dl-confirm-body">
        <text class="dl-confirm-msg">{{ message }}</text>
        <view class="dl-confirm-actions">
          <view v-if="showCancel" class="dl-confirm-btn cancel touch" role="button" @click="onCancel">
            <text>{{ cancelText }}</text>
          </view>
          <view
            class="dl-confirm-btn ok touch"
            :class="[tone, { disabled: loading }]"
            role="button"
            @click="onConfirm"
          >
            <text>{{ loading ? "处理中…" : confirmText }}</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = withDefaults(
  defineProps<{
    visible: boolean;
    title: string;
    message: string;
    tone?: "danger" | "warning" | "info";
    confirmText?: string;
    cancelText?: string;
    showCancel?: boolean;
    loading?: boolean;
  }>(),
  {
    tone: "danger",
    confirmText: "确认",
    cancelText: "取消",
    showCancel: true,
    loading: false,
  },
);

const emit = defineEmits<{
  (e: "cancel"): void;
  (e: "confirm"): void;
}>();

const badgeText = computed(() => {
  if (props.tone === "danger") return "危险操作";
  if (props.tone === "warning") return "注意确认";
  return "操作确认";
});

function onCancel() {
  if (props.loading) return;
  emit("cancel");
}

function onConfirm() {
  if (props.loading) return;
  emit("confirm");
}
</script>

<style scoped>
.dl-confirm-mask {
  position: fixed;
  inset: 0;
  z-index: var(--z-modal, 400);
  background: rgba(15, 16, 14, 0.56);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}

.dl-confirm-shell {
  width: 100%;
  max-width: 368px;
  border-radius: 24px;
  background: #0f100e;
  padding: 16px;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.34);
}

.dl-confirm-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 2px 4px 14px;
}

.dl-confirm-head-left {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  min-width: 0;
}

.dl-confirm-badge {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  line-height: 1.2;
}

.dl-confirm-badge.danger {
  background: #dc2626;
  color: #ffffff;
}

.dl-confirm-badge.warning {
  background: #f5a623;
  color: #0f100e;
}

.dl-confirm-badge.info {
  background: #b7ff3c;
  color: #0f100e;
}

.dl-confirm-title {
  color: #ffffff;
  font-size: 18px;
  font-weight: 700;
  line-height: 1.3;
}

.dl-confirm-close {
  width: 34px;
  min-width: 34px;
  height: 34px;
  min-height: 34px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
  font-size: 20px;
  line-height: 1;
}

.dl-confirm-body {
  border-radius: 18px;
  background: #ffffff;
  padding: 18px 16px 16px;
}

.dl-confirm-msg {
  display: block;
  color: #4e534b;
  font-size: 14px;
  line-height: 1.55;
  word-break: break-word;
}

.dl-confirm-actions {
  margin-top: 18px;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.dl-confirm-btn {
  min-height: 40px;
  padding: 0 18px;
  border-radius: 999px;
  font-size: 13.5px;
  font-weight: 700;
}

.dl-confirm-btn.cancel {
  background: #eef0eb;
  color: #171915;
}

.dl-confirm-btn.ok.danger {
  background: #dc2626;
  color: #ffffff;
}

.dl-confirm-btn.ok.warning {
  background: #f5a623;
  color: #0f100e;
}

.dl-confirm-btn.ok.info {
  background: #0f100e;
  color: #b7ff3c;
}

.dl-confirm-btn.disabled {
  opacity: 0.5;
}
</style>
