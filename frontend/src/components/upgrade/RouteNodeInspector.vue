<template>
  <aside class="dark-inspector-card" :class="{ empty: !node }" aria-label="节点遥测检查器">
    <template v-if="node">
      <div class="insp-top">
        <span class="mono">HUD // <b>{{ generationCode(nodeGeneration(node)) }}</b></span>
        <div class="insp-top-right">
          <span class="insp-status-pill" :class="statusPillClass">
            {{ nodeStatusLabel(node) }}
          </span>
          <button type="button" class="insp-close" aria-label="关闭检查器" @click="$emit('close')">×</button>
        </div>
      </div>

      <button
        type="button"
        class="insp-plinth"
        :class="{ dark: isPlannedNode(node) }"
        :aria-label="`放大查看${nodeName(node)}图片`"
        @click="$emit('preview-image', coverSrc)"
      >
        <img :src="coverSrc" :alt="nodeName(node)" />
        <span>点击放大</span>
      </button>

      <div class="insp-title-block">
        <button
          type="button"
          class="insp-name-btn"
          :disabled="!node.assetId"
          @click="$emit('open-asset', node)"
        >
          <strong>{{ nodeName(node) }}</strong>
          <span v-if="node.assetId">详情 ↗</span>
        </button>
        <p>{{ node.brandName || node.model || '未填写品牌 / 型号' }}<template v-if="isCurrentMain"> · ★ 当前主物品</template></p>
      </div>

      <div class="insp-metrics-grid">
        <div class="insp-stat">
          <span>购买日期</span>
          <strong class="mono">{{ formatFullDate(node.purchaseDate || node.periodLabel) }}</strong>
        </div>
        <div class="insp-stat">
          <span>主商品金额</span>
          <strong class="mono lime">{{ formatMoney(nodePrimaryAmount(node)) }}</strong>
        </div>
        <div class="insp-stat">
          <span>节点总投入</span>
          <strong class="mono">{{ formatMoney(node.totalInvest ?? node.plannedBudget) }}</strong>
        </div>
        <div class="insp-stat">
          <span>使用时长</span>
          <strong>{{ formatDuration(node.useDays) }}</strong>
        </div>
      </div>

      <div class="insp-sale-row">
        <span>主商品出售</span>
        <strong v-if="hasMainSale(node)" class="sold mono">
          {{ formatFullDate(node.mainSaleDate) }} · 净收 {{ formatMoney(node.mainSaleNetIncome ?? node.salePrice) }}
        </strong>
        <strong v-else>{{ isPlannedNode(node) ? '尚未购入' : '未出售' }}</strong>
      </div>

      <div v-for="{ link, name } in predecessors" :key="link.linkId" class="insp-delta-box">
        <div class="delta-title">前代 · {{ name }}</div>
        <div class="delta-row">
          <span>购买间隔</span>
          <b class="mono">{{ link.calculationStatus === 'DATE_ANOMALY' ? '请核对购买日期' : gapLabel(link) }}</b>
        </div>
        <div class="delta-row">
          <span>购买价差</span>
          <b class="mono">{{ priceDeltaLabel(link) }}</b>
        </div>
        <div class="delta-row">
          <span>实际升级补款</span>
          <b class="mono">{{ netOutflowLabel(link) }}</b>
        </div>
      </div>

      <div v-if="peers.length" class="insp-delta-box">
        <div class="delta-title">同级关系</div>
        <div v-for="{ link, name } in peers" :key="link.linkId" class="insp-peer">
          <strong>{{ name }}</strong>
          <button type="button" class="insp-dark-btn" @click="$emit('edit-relation', link, name)">
            {{ link.relationType === 'PARALLEL' ? '并行使用' : '备用／对比' }} · 修改
          </button>
        </div>
      </div>

      <!-- 节点备注 -->
      <div v-if="node.remark" class="insp-remark">
        <span>节点说明</span>
        <p>{{ node.remark }}</p>
      </div>

      <!-- 异常告警（07 暗黑高对比风格） -->
      <div v-if="node.dataWarnings?.length" class="insp-warn-box">
        <strong>⚠ 数据待补充</strong>
        <span v-for="w in node.dataWarnings" :key="w">{{ w }}</span>
      </div>

      <!-- 操作区 -->
      <div class="insp-actions-primary">
        <button type="button" class="insp-lime-btn" @click="$emit('add-relative', node, 'BEFORE')">{{ predecessors.length ? '插入一代（前）' : '添加前代' }}</button>
        <button type="button" class="insp-lime-btn" @click="$emit('add-relative', node, 'ALTERNATIVE')">添加同级</button>
        <button type="button" class="insp-lime-btn" @click="$emit('add-relative', node, 'AFTER')">{{ hasSuccessor ? '插入一代（后）' : '添加下一代' }}</button>
      </div>

      <div class="insp-actions-secondary">
        <button
          v-if="node.assetId && !isSoldNode(node)"
          type="button"
          class="insp-dark-btn"
          @click="$emit('sell', node)"
        >
          记录出售
        </button>
        <button type="button" class="insp-dark-btn" @click="$emit('edit', node)">编辑节点</button>
        <button
          v-if="node.assetId && !isCurrentMain"
          type="button"
          class="insp-dark-btn full"
          @click="$emit('set-main-asset', node)"
        >
          设为当前主物品
        </button>
        <button type="button" class="insp-dark-btn full" @click="$emit('change-predecessor', node)">更换前代</button>
      </div>

      <button type="button" class="insp-remove-btn" @click="$emit('remove', node)">从路线移除</button>
    </template>

    <template v-else>
      <div class="insp-empty-mark" aria-hidden="true">◎</div>
      <strong>选择一件物品</strong>
      <p>点击画布节点查看财务遥测、相邻代际补款与快捷挂载操作。</p>
    </template>
  </aside>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { UpgradeGraphLink, UpgradeGraphNode } from '@/types'
import {
  fallbackCoverSvg,
  formatDuration,
  formatFullDate,
  formatMoney,
  gapLabel,
  generationCode,
  hasMainSale,
  isPlannedNode,
  isSoldNode,
  netOutflowLabel,
  nodeGeneration,
  nodeName,
  nodePrimaryAmount,
  nodeStatusLabel,
  priceDeltaLabel,
  type NodePosition
} from '@/utils/upgradeRoute'

const props = defineProps<{
  node?: UpgradeGraphNode
  predecessors: { link: UpgradeGraphLink; name: string }[]
  peers: { link: UpgradeGraphLink; name: string }[]
  hasSuccessor: boolean
  mainAssetId?: number | null
}>()

defineEmits<{
  close: []
  'preview-image': [url: string]
  'open-asset': [node: UpgradeGraphNode]
  'add-relative': [node: UpgradeGraphNode, pos: NodePosition]
  'set-main-asset': [node: UpgradeGraphNode]
  'change-predecessor': [node: UpgradeGraphNode]
  'edit-relation': [link: UpgradeGraphLink, name: string]
  edit: [node: UpgradeGraphNode]
  sell: [node: UpgradeGraphNode]
  remove: [node: UpgradeGraphNode]
}>()

const isCurrentMain = computed(() => Boolean(props.node?.assetId && props.mainAssetId && props.node.assetId === props.mainAssetId))

const coverSrc = computed(() => {
  if (!props.node) return ''
  return props.node.coverImageUrl || fallbackCoverSvg(nodeGeneration(props.node), isPlannedNode(props.node))
})

const statusPillClass = computed(() => {
  if (!props.node) return 'muted'
  if (isCurrentMain.value) return 'lime'
  if (isPlannedNode(props.node)) return 'wish'
  if (isSoldNode(props.node)) return 'sold'
  return 'muted'
})
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.insp-peer { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 6px; margin-top: 6px; font-size: 12px; }

.dark-inspector-card {
  position: sticky;
  top: 20px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 13px;
  min-height: 540px;
  box-shadow: 0 12px 30px rgba(15, 16, 14, .12);
}
.dark-inspector-card.empty {
  align-items: center;
  justify-content: center;
  text-align: center;
}
.insp-empty-mark {
  width: 58px;
  height: 58px;
  border-radius: 999px;
  border: 1.5px dashed rgba(183, 255, 60, .6);
  background: rgba(183, 255, 60, .08);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 22px;
}
.dark-inspector-card.empty strong { margin-top: 6px; font-size: 16px; }
.dark-inspector-card.empty p { margin: 0; max-width: 220px; font-size: 12px; color: #9ea598; line-height: 1.6; }

.insp-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11px;
  color: #9ea598;
}
.insp-top b { color: var(--dl-lime); }
.insp-top-right { display: flex; align-items: center; gap: 6px; }
.insp-status-pill {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 800;
  white-space: nowrap;
}
.insp-status-pill.lime { background: var(--dl-lime); color: var(--dl-black); }
.insp-status-pill.wish { background: rgba(183, 255, 60, .14); color: var(--dl-lime); border: 1px solid rgba(183, 255, 60, .35); }
.insp-status-pill.sold { background: rgba(41, 196, 119, .16); color: #5ce69d; border: 1px solid rgba(41, 196, 119, .35); }
.insp-status-pill.muted { background: #22261f; color: #b5bcb0; border: 1px solid #32382d; }
.insp-close {
  width: 26px;
  height: 26px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #d0d6cc;
  font-size: 15px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
}
.insp-close:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.insp-plinth {
  position: relative;
  width: 100%;
  height: 124px;
  padding: 0;
  border: 0;
  border-radius: 16px;
  overflow: hidden;
  background: #f5f6f3;
  cursor: zoom-in;
}
.insp-plinth.dark { background: #1a2116; border: 1px dashed rgba(183, 255, 60, .35); }
.insp-plinth img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform .2s ease;
}
.insp-plinth:hover img { transform: scale(1.03); }
.insp-plinth span {
  position: absolute;
  right: 8px;
  bottom: 8px;
  padding: 3px 8px;
  border-radius: 999px;
  background: rgba(15, 16, 14, .78);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
}

.insp-title-block p {
  margin: 3px 0 0;
  font-size: 11px;
  color: #959c8f;
}
.insp-name-btn {
  width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  text-align: left;
  cursor: pointer;
}
.insp-name-btn strong {
  font-size: 18px;
  font-weight: 800;
  line-height: 1.3;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.insp-name-btn span {
  flex: none;
  font-size: 12px;
  font-weight: 700;
  color: var(--dl-lime);
}
.insp-name-btn:disabled { cursor: default; }

.insp-metrics-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.insp-stat {
  padding: 9px 10px;
  border-radius: 12px;
  background: #191d17;
  border: 1px solid #2a3026;
  min-width: 0;
}
.insp-stat span { display: block; font-size: 11px; color: #8c9386; }
.insp-stat strong {
  display: block;
  margin-top: 4px;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.insp-stat strong.lime { color: var(--dl-lime); }

.insp-sale-row {
  padding: 9px 11px;
  border-radius: 12px;
  background: #191d17;
  border: 1px solid #2a3026;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11px;
}
.insp-sale-row span { color: #8c9386; flex: none; }
.insp-sale-row strong { color: #fff; text-align: right; font-size: 11px; }
.insp-sale-row strong.sold { color: #5ce69d; }

.insp-delta-box {
  padding: 10px 12px;
  border-radius: 14px;
  background: rgba(183, 255, 60, .08);
  border: 1px solid rgba(183, 255, 60, .3);
  display: grid;
  gap: 5px;
}
.delta-title { font-size: 12px; font-weight: 700; color: #fff; }
.delta-row { display: flex; justify-content: space-between; gap: 8px; font-size: 12px; color: #c4cbc0; }
.delta-row b { color: var(--dl-lime); }

.insp-remark {
  padding: 9px 11px;
  border-radius: 12px;
  background: #171b14;
  border: 1px solid #282e24;
}
.insp-remark span { display: block; font-size: 10px; color: #8c9386; margin-bottom: 3px; }
.insp-remark p { margin: 0; font-size: 11px; color: #d0d6cc; line-height: 1.5; }

.insp-warn-box {
  padding: 9px 11px;
  border-radius: 12px;
  background: rgba(245, 166, 35, .12);
  border: 1px solid rgba(245, 166, 35, .45);
  color: #ffd588;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 11px;
}
.insp-warn-box strong { color: #ffbe4d; }

.insp-actions-primary {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
}
.insp-lime-btn {
  height: 32px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 11.5px;
  font-weight: 800;
  cursor: pointer;
  transition: transform .12s, box-shadow .15s;
}
.insp-lime-btn:hover { transform: translateY(-1px); box-shadow: 0 5px 12px rgba(183, 255, 60, .26); }

.insp-actions-secondary {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.insp-dark-btn {
  height: 34px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #e4e7e0;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.insp-dark-btn.full { grid-column: 1 / -1; }
.insp-dark-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.insp-remove-btn {
  margin-top: auto;
  padding: 6px;
  border: 0;
  background: transparent;
  color: #ef6a6a;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.insp-remove-btn:hover { color: #ff8e8e; text-decoration: underline; }
</style>
