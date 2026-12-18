<template>
  <section class="card predecessor-section" aria-labelledby="predecessor-heading">
    <header class="predecessor-heading">
      <div class="title-group">
        <h3 id="predecessor-heading">上代产品</h3>
        <span v-if="predecessor && !routeLinked" class="same-category">同类别</span>
        <RouterLink v-if="routeLinked" class="same-category" :to="upgradeRoute">
          {{ upgradeContext?.routeIds.length === 1 ? '来自升级路线 ↗' : '查看升级路线 ↗' }}
        </RouterLink>
        <span class="section-sub">对比同类别上代产品的购入价格与换机周期</span>
      </div>
      <button v-if="canManage" type="button" class="manage-link" @click="$emit('manage')">
        {{ predecessor ? '更换关联' : '关联上代产品' }}
      </button>
    </header>

    <div v-if="predecessor" class="predecessor-strip">
      <div class="product-summary">
        <button
          type="button"
          class="cover-button"
          :aria-label="`预览 ${predecessor.name}`"
          @click="$emit('preview', predecessor.id)"
        >
          <img v-if="predecessor.coverImageUrl" :src="predecessor.coverImageUrl" :alt="predecessor.name" />
          <img v-else class="empty-cover-icon" :src="assetIcon" alt="暂无封面" />
        </button>
        <div class="product-copy">
          <div class="product-title">
            <button type="button" @click="$emit('preview', predecessor.id)">{{ predecessor.name }}</button>
            <span class="status-tag">{{ predecessor.status }}</span>
          </div>
          <p>
            主商品 <strong>{{ nullableMoney(predecessor.primaryPrice) }}</strong>
            <span class="meta-dot">·</span>
            <span>购于 {{ predecessor.primaryPurchaseDate || '未填写' }}</span>
          </p>
        </div>
      </div>

      <div class="comparison-metric">
        <span>主商品差价</span>
        <div class="metric-val-row">
          <strong>{{ signedMoney(comparison.delta) }}</strong>
          <span v-if="deltaRateText" class="delta-badge" :class="deltaTone">{{ deltaRateText }}</span>
        </div>
        <small>{{ priceHint }}</small>
      </div>

      <div class="comparison-metric">
        <span>换机间隔</span>
        <div class="metric-val-row">
          <strong>{{ comparison.gap === null ? '暂无法计算' : `${Math.abs(comparison.gap)} 天` }}</strong>
        </div>
        <small :class="{ warning: comparison.gap !== null && comparison.gap < 0 }">{{ dateHint }}</small>
      </div>

      <div class="summary-actions">
        <button type="button" class="preview-button" @click="$emit('preview', predecessor.id)">快速预览</button>
        <RouterLink :to="`/assets/${predecessor.id}`">详情 →</RouterLink>
      </div>
    </div>

    <div v-else class="predecessor-empty">
      <span v-if="upgradeContext?.ambiguous">升级路线中的前代关系不唯一，请在路线图中选择要调整的关系。</span>
      <span v-else-if="routeLinked">升级路线中尚未关联同类别的上代物品。</span>
      <span v-else>尚未关联上代产品，关联后可自动对比两代购入价差与换机间隔。</span>
      <button v-if="canManage" type="button" class="preview-button" @click="$emit('manage')">关联上代产品</button>
    </div>

    <p v-if="predecessor" class="comparison-note">
      差价 = 当前主商品购入价 − 上代主商品购入价，不含运费、配件与服务。
    </p>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { AssetPredecessor, AssetUpgradeContext, PurchaseRecord } from '@/types'
import { nullableMoney, signedMoney } from '@/utils/predecessor'
import assetIcon from '@/assets/icons/assets.svg'

const props = defineProps<{ assetId: number; predecessor?: AssetPredecessor | null; currentPurchase?: PurchaseRecord; upgradeContext?: AssetUpgradeContext }>()
defineEmits<{ manage: []; preview: [id: number] }>()
const routeLinked = computed(() => Boolean(props.upgradeContext?.routeIds.length))
const canManage = computed(() => props.upgradeContext?.editable !== false)
const upgradeRoute = computed(() => ({
  name: 'upgrade-routes',
  query: props.upgradeContext?.routeIds.length === 1
    ? { routeId: props.upgradeContext.routeIds[0], assetId: props.assetId }
    : {}
}))

const comparison = computed(() => ({
  delta: props.predecessor?.primaryPriceDelta ?? null,
  gap: props.predecessor?.purchaseGapDays ?? null
}))

const deltaRateText = computed(() => {
  const delta = comparison.value.delta
  const base = props.predecessor?.primaryPrice
  if (delta === null || base === null || base === undefined || base <= 0 || delta === 0) return ''
  const pct = (delta / base) * 100
  return `${pct > 0 ? '+' : ''}${pct.toFixed(1)}%`
})

const deltaTone = computed(() => {
  const delta = comparison.value.delta
  if (delta === null || delta === 0) return 'neutral'
  return delta > 0 ? 'rise' : 'drop'
})

const priceHint = computed(() =>
  comparison.value.delta === null
    ? '缺少主商品购买价格'
    : comparison.value.delta > 0
      ? '当前比上代多支出'
      : comparison.value.delta < 0
        ? '当前比上代少支出'
        : '两代主商品价格相同'
)

const dateHint = computed(() =>
  comparison.value.gap === null
    ? '缺少主商品购买日期'
    : comparison.value.gap < 0
      ? '当前购买日期早于上代，请核对'
      : comparison.value.gap === 0
        ? '两件主商品在同一天购买'
        : `${props.predecessor?.primaryPurchaseDate} → ${props.currentPurchase?.purchaseDate}`
)
</script>

<style scoped>
.predecessor-section {
  container-type: inline-size;
  margin-top: 18px;
  padding: 20px 22px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
}
.predecessor-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}
.title-group {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.predecessor-heading h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.01em;
}
.same-category {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  background: var(--dl-accent-soft);
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 700;
}
.section-sub {
  color: var(--dl-muted);
  font-size: 12px;
}
.manage-link {
  padding: 4px 2px;
  border: 0;
  background: none;
  color: #46691b;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.manage-link:hover {
  text-decoration: underline;
}

.predecessor-strip {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(0, 0.9fr) minmax(0, 1fr) auto;
  gap: 18px;
  align-items: center;
  padding: 14px 18px;
  border-radius: 16px;
  background: #f6f7f4;
  border: 1px solid #eef0ea;
}
.product-summary {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}
.cover-button {
  flex: none;
  display: grid;
  place-items: center;
  width: 60px;
  height: 60px;
  padding: 0;
  border: 1px solid #e5e8e0;
  border-radius: 14px;
  overflow: hidden;
  background: #ecefe8;
  cursor: zoom-in;
}
.cover-button img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.cover-button .empty-cover-icon {
  width: 24px;
  height: 24px;
  object-fit: contain;
  opacity: 0.4;
}
.product-copy {
  min-width: 0;
}
.product-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
}
.product-title button {
  max-width: 100%;
  padding: 0;
  border: 0;
  background: none;
  text-align: left;
  overflow-wrap: anywhere;
  font-size: 14.5px;
  line-height: 1.4;
  font-weight: 700;
  color: var(--dl-text);
  cursor: pointer;
}
.product-title button:hover {
  text-decoration: underline;
}
.status-tag {
  flex: none;
  padding: 2px 8px;
  border-radius: 999px;
  background: #e8ebe4;
  color: #555c50;
  font-size: 10.5px;
  font-weight: 600;
}
.product-copy p {
  margin: 5px 0 0;
  color: var(--dl-muted);
  font-size: 12px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
}
.product-copy p strong {
  color: var(--dl-text);
  font-size: 13px;
  font-weight: 700;
}
.meta-dot {
  color: #c2c8bc;
}

.comparison-metric {
  min-width: 0;
  padding-left: 18px;
  border-left: 1px solid #e2e6dd;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.comparison-metric > span {
  color: var(--dl-muted);
  font-size: 11px;
}
.metric-val-row {
  display: flex;
  align-items: baseline;
  gap: 6px;
  flex-wrap: wrap;
}
.comparison-metric strong {
  font-size: 20px;
  line-height: 1.25;
  white-space: nowrap;
  letter-spacing: -0.025em;
  color: var(--dl-text);
}
.delta-badge {
  padding: 1.5px 7px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 700;
}
.delta-badge.rise {
  background: #fff3e3;
  color: #c46d11;
}
.delta-badge.drop {
  background: #e7f7ee;
  color: #1f9d60;
}
.delta-badge.neutral {
  background: #e8ebe4;
  color: var(--dl-text-secondary);
}
.comparison-metric small {
  color: var(--dl-muted);
  font-size: 11px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.comparison-metric small.warning {
  color: #b57214;
}

.summary-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-left: 18px;
  border-left: 1px solid #e2e6dd;
}
.preview-button {
  height: 32px;
  padding: 0 13px;
  border: 1px solid #dce0d6;
  border-radius: 999px;
  background: #fff;
  color: var(--dl-text);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  transition: background 0.15s, border-color 0.15s;
}
.preview-button:hover {
  background: #eef2e9;
  border-color: #ced5c6;
}
.summary-actions a {
  color: #46691b;
  font-size: 12px;
  font-weight: 700;
  text-decoration: none;
  white-space: nowrap;
}
.summary-actions a:hover {
  text-decoration: underline;
}

.comparison-note {
  margin: 10px 0 0;
  color: var(--dl-muted);
  font-size: 11px;
  line-height: 1.5;
}
.predecessor-empty {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  padding: 14px 16px;
  border-radius: 14px;
  background: #f6f7f4;
  border: 1px dashed #d6ddd0;
  color: var(--dl-muted);
  font-size: 12px;
}

@container (max-width: 860px) {
  .predecessor-strip {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: 14px;
  }
  .product-summary,
  .summary-actions {
    grid-column: 1 / -1;
  }
  .comparison-metric {
    padding-left: 14px;
  }
  .summary-actions {
    justify-content: flex-end;
    border-left: 0;
    padding-left: 0;
  }
}
@container (max-width: 480px) {
  .predecessor-strip {
    grid-template-columns: 1fr;
  }
  .comparison-metric {
    border-left: 0;
    padding-left: 0;
    padding-top: 10px;
    border-top: 1px solid #e5e8e0;
  }
}
</style>
