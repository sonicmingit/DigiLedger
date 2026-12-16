<template>
  <section class="dark-topology-card" aria-label="升级路线拓扑图">
    <div class="topo-header">
      <div class="topo-title-group">
        <h2>暗核电路拓扑</h2>
        <span class="topo-count mono">{{ layout.epochs.length }} 代 · {{ nodes.length }} 节点</span>
      </div>
      <div class="topo-legend">
        <span><i class="line-main" />主线迭代</span>
        <span><i class="line-dash" />同级备用 / 心愿规划</span>
        <button v-if="selectedNodeId" type="button" class="topo-clear-btn" @click="$emit('select', undefined)">取消选中</button>
      </div>
    </div>

    <!-- 空画布暗黑状态（07 暗黑精简风格） -->
    <div v-if="nodes.length === 0" class="topo-empty">
      <div class="topo-empty-icon" aria-hidden="true">☍</div>
      <strong>暂无可展示的路线节点</strong>
      <p>{{ isFiltered ? '当前筛选条件下没有匹配节点。' : '选择首件物品或心愿，开始构建升级拓扑。' }}</p>
      <div class="topo-empty-actions">
        <button v-if="isFiltered" type="button" class="topo-ghost-btn" @click="$emit('reset-filters')">清空筛选</button>
        <PrimaryButton v-else label="添加第一件物品" :icon="plusIcon" @click="$emit('add-first')" />
      </div>
    </div>

    <!-- 暗核十字栅格拓扑画布 + 百分比缩放 -->
    <div v-else class="pcb-stage-frame">
      <div ref="viewportRef" class="pcb-viewport">
      <div class="pcb-canvas-sizer" :style="sizerStyle">
        <div class="pcb-zoom-layer" :style="zoomLayerStyle">
          <!-- 顶部代际刻度轨（与每列节点严格左对齐） -->
          <div class="epoch-rail" :style="{ width: `${layout.width}px` }">
            <div
              v-for="epoch in layout.epochs"
              :key="epoch.generation"
              class="epoch-col"
              :style="{ left: `${epoch.x}px`, width: `${epoch.width}px` }"
            >
              <span class="epoch-tag mono" :class="{ live: epoch.isCurrent }">
                <i class="epoch-dot" :class="{ live: epoch.isCurrent, wish: epoch.isPlannedOnly }" />
                {{ epoch.code }}
              </span>
              <span class="epoch-period mono">{{ epoch.period }}</span>
            </div>
          </div>

          <!-- SVG 激光连线 + 遥测芯片 + 碳纤节点卡 -->
          <div class="pcb-board" :style="{ width: `${layout.width}px`, height: `${layout.height}px` }">
            <svg class="pcb-svg" :viewBox="`0 0 ${layout.width} ${layout.height}`" aria-hidden="true">
              <template v-for="edge in layout.edges" :key="edge.id">
                <template v-if="edge.type === 'SEQUENCE'">
                  <path
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    :stroke="edge.isPlanned ? 'rgba(183, 255, 60, 0.58)' : '#424c3a'"
                    :stroke-width="edge.isPlanned ? 2 : 3.5"
                    :stroke-dasharray="edge.isPlanned ? '5 4' : undefined"
                    fill="none"
                  />
                  <path
                    v-if="!edge.isPlanned"
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    stroke="#b7ff3c"
                    stroke-width="2"
                    fill="none"
                    class="laser-run"
                  />
                  <!-- 引出虚线指向顶部遥测芯片 -->
                  <path
                    v-if="edge.tickTopY !== undefined"
                    :d="`M ${edge.chipX} ${edge.tickTopY} L ${edge.chipX} ${edge.fromY}`"
                    stroke="rgba(183, 255, 60, 0.34)"
                    stroke-width="1.2"
                    stroke-dasharray="3 3"
                  />
                  <circle :cx="edge.chipX" :cy="edge.fromY" r="3" fill="#b7ff3c" />
                  <circle :cx="edge.fromX" :cy="edge.fromY" r="4" fill="#0d0f0c" stroke="#b7ff3c" stroke-width="1.8" />
                  <circle :cx="edge.toX" :cy="edge.toY" r="4.2" fill="#b7ff3c" />
                </template>
                <template v-else>
                  <path
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    stroke="#6a7562"
                    stroke-width="2"
                    stroke-dasharray="4 3"
                    fill="none"
                  />
                  <circle :cx="edge.fromX" :cy="edge.fromY" r="3.5" fill="#0d0f0c" stroke="#8c9684" stroke-width="1.5" />
                  <circle :cx="edge.toX" :cy="edge.toY" r="3.5" fill="#0d0f0c" stroke="#8c9684" stroke-width="1.5" />
                </template>
              </template>
            </svg>

            <!-- 遥测差值芯片 -->
            <div
              v-for="edge in layout.edges"
              :key="`chip-${edge.id}`"
              class="pcb-chip"
              :class="{ wish: edge.isPlanned, alt: edge.type === 'ALTERNATIVE' }"
              :style="{ left: `${edge.chipX}px`, top: `${edge.chipY}px` }"
            >
              <span class="chip-gap mono">{{ edge.gapText }}</span>
              <span class="chip-delta mono">{{ edge.deltaText }}</span>
              <span v-if="edge.outflowText" class="chip-outflow mono">{{ edge.outflowText }}</span>
            </div>

            <!-- 节点卡片 -->
            <div
              v-for="item in layout.nodes"
              :key="item.node.nodeId"
              class="node-anchor-wrap"
              :style="{ left: `${item.x}px`, top: `${item.y}px`, width: `${item.width}px` }"
            >
              <button
                type="button"
                class="pcb-node-card"
                :class="nodeClassList(item)"
                :style="{ height: `${item.height}px` }"
                @click="$emit('select', item.node.nodeId)"
              >
                <!-- 首行主线节点卡 -->
                <template v-if="item.isMainRow">
                  <div class="node-card-top">
                    <span class="node-badge" :class="badgeClass(item.node)">
                      {{ item.node.assetId && item.node.assetId === mainAssetId ? '★ 当前主力' : nodeStatusLabel(item.node) }}
                    </span>
                    <span class="node-role-code mono">{{ roleCode(item.node) }}</span>
                  </div>
                  <div class="node-plinth" :class="{ dark: isPlannedNode(item.node) }">
                    <img
                      :src="item.node.coverImageUrl || fallbackCoverSvg(item.generation, isPlannedNode(item.node))"
                      :alt="nodeName(item.node)"
                    />
                  </div>
                  <div class="node-title" :title="nodeName(item.node)">{{ nodeName(item.node) }}</div>
                  <div class="node-brand">{{ item.node.brandName || item.node.model || '未填写品牌 / 型号' }}</div>
                  <div class="node-price-row">
                    <strong class="node-price mono">{{ formatMoney(nodePrimaryAmount(item.node)) }}</strong>
                    <span class="node-use">{{ formatCompactDuration(item.node.useDays) }}</span>
                  </div>
                  <div class="node-foot">
                    <span class="mono">{{ formatYearMonth(item.node.purchaseDate || item.node.periodLabel) }}</span>
                    <span v-if="hasMainSale(item.node)" class="sold-tag mono">售 {{ formatMoney(item.node.mainSaleNetIncome ?? item.node.salePrice) }}</span>
                    <span v-else :class="{ active: item.node.assetStatus === '使用中' }">{{ isPlannedNode(item.node) ? '不计实支' : '未出售' }}</span>
                  </div>
                </template>

                <!-- 纵向同级备用紧凑卡 -->
                <template v-else>
                  <div class="node-card-top compact">
                    <span class="node-badge muted">同级备用</span>
                    <span class="alt-state" :class="{ live: item.node.assetStatus === '使用中' }">{{ nodeStatusLabel(item.node) }}</span>
                  </div>
                  <div class="alt-body">
                    <div class="alt-thumb">
                      <img
                        :src="item.node.coverImageUrl || fallbackCoverSvg(item.generation, false)"
                        :alt="nodeName(item.node)"
                      />
                    </div>
                    <div class="alt-info">
                      <div class="node-title" :title="nodeName(item.node)">{{ nodeName(item.node) }}</div>
                      <div class="node-brand mono">{{ formatYearMonth(item.node.purchaseDate || item.node.periodLabel) }}</div>
                      <strong class="node-price mono">{{ formatMoney(nodePrimaryAmount(item.node)) }}</strong>
                    </div>
                  </div>
                </template>
              </button>

              <!-- 选中节点底部停靠快捷挂载栏（居中防重叠） -->
              <div v-if="selectedNodeId === item.node.nodeId" class="node-quick-dock" @click.stop>
                <button type="button" @click="$emit('quick-add', item.node, 'BEFORE')">＋上级</button>
                <button type="button" class="secondary" @click="$emit('quick-add', item.node, 'ALTERNATIVE')">＋同级</button>
                <button type="button" @click="$emit('quick-add', item.node, 'AFTER')">＋下级</button>
              </div>
            </div>
          </div>
        </div>
      </div>
      </div>

      <!-- 方案 A 百分比缩放 + 适应画布控制 HUD（固定停靠于画布视口右下角） -->
      <div class="zoom-hud" aria-label="画布缩放控制">
        <button type="button" title="缩小" :disabled="zoomPercent <= 55" @click="stepZoom(-10)">−</button>
        <button type="button" class="pct mono" title="重置为 100%" @click="setZoom(100)">{{ zoomPercent }}%</button>
        <button type="button" title="放大" :disabled="zoomPercent >= 140" @click="stepZoom(10)">＋</button>
        <button type="button" class="fit-btn" @click="fitToCanvas">适应画布</button>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { UpgradeGraphLink, UpgradeGraphNode } from '@/types'
import PrimaryButton from '@/components/PrimaryButton.vue'
import plusIcon from '@/assets/icons/plus.svg'
import {
  computeTopologyLayout,
  fallbackCoverSvg,
  formatCompactDuration,
  formatMoney,
  formatYearMonth,
  hasMainSale,
  isPlannedNode,
  isSoldNode,
  nodeName,
  nodePrimaryAmount,
  nodeStatusLabel,
  type NodePosition,
  type PositionedNode
} from '@/utils/upgradeRoute'

const props = defineProps<{
  nodes: UpgradeGraphNode[]
  links: UpgradeGraphLink[]
  selectedNodeId?: number
  mainAssetId?: number | null
  isFiltered?: boolean
}>()

defineEmits<{
  select: [nodeId: number | undefined]
  'quick-add': [node: UpgradeGraphNode, pos: NodePosition]
  'add-first': []
  'reset-filters': []
}>()

const viewportRef = ref<HTMLElement>()
const zoomPercent = ref(100)
const userLockedZoom = ref(false)
let observer: ResizeObserver | undefined

const layout = computed(() => computeTopologyLayout(props.nodes, props.links, props.mainAssetId))

const scale = computed(() => zoomPercent.value / 100)

const sizerStyle = computed(() => ({
  width: `${Math.ceil(layout.value.width * scale.value)}px`,
  height: `${Math.ceil((layout.value.height + 34) * scale.value)}px`
}))

const zoomLayerStyle = computed(() => ({
  width: `${layout.value.width}px`,
  transform: `scale(${scale.value})`
}))

function setZoom(val: number) {
  userLockedZoom.value = true
  zoomPercent.value = Math.min(140, Math.max(55, Math.round(val)))
}

function stepZoom(delta: number) {
  setZoom(zoomPercent.value + delta)
}

function fitToCanvas() {
  userLockedZoom.value = false
  const el = viewportRef.value
  if (!el || layout.value.width <= 0) {
    zoomPercent.value = 100
    return
  }
  const available = Math.max(280, el.clientWidth - 28)
  const rawPct = Math.floor((available / layout.value.width) * 100)
  zoomPercent.value = Math.min(100, Math.max(55, rawPct))
}

function nodeClassList(item: PositionedNode) {
  const n = item.node
  return {
    selected: props.selectedNodeId === n.nodeId,
    mainProduct: Boolean(props.mainAssetId && n.assetId === props.mainAssetId),
    planned: isPlannedNode(n),
    alt: !item.isMainRow,
    warning: Boolean(n.dataWarnings?.length)
  }
}

function badgeClass(node: UpgradeGraphNode): string {
  if (props.mainAssetId && node.assetId === props.mainAssetId) return 'lime'
  if (node.dataWarnings?.length) return 'warn'
  if (isPlannedNode(node)) return 'wish'
  if (isSoldNode(node)) return 'sold'
  if (node.assetStatus === '使用中') return 'active'
  return 'muted'
}

function roleCode(node: UpgradeGraphNode): string {
  if (isPlannedNode(node)) return 'PLAN'
  if (props.mainAssetId && node.assetId === props.mainAssetId) return 'ACTIVE'
  return node.mainline ? 'MAIN' : 'ALT'
}

watch(
  () => layout.value.width,
  async () => {
    await nextTick()
    if (!userLockedZoom.value) fitToCanvas()
  }
)

onMounted(async () => {
  await nextTick()
  fitToCanvas()
  if (typeof ResizeObserver !== 'undefined' && viewportRef.value) {
    observer = new ResizeObserver(() => {
      if (!userLockedZoom.value) fitToCanvas()
    })
    observer.observe(viewportRef.value)
  }
})

onBeforeUnmount(() => {
  observer?.disconnect()
})
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }

.dark-topology-card {
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  padding: 18px 20px 20px;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 580px;
  box-shadow: 0 12px 30px rgba(15, 16, 14, .12);
}

.topo-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.topo-title-group { display: flex; align-items: center; gap: 10px; }
.topo-title-group h2 { margin: 0; font-size: 16px; font-weight: 800; color: #fff; }
.topo-count {
  padding: 3px 10px;
  border-radius: 999px;
  background: #22261f;
  border: 1px solid #32382d;
  color: #b5bcb0;
  font-size: 11px;
  font-weight: 700;
}
.topo-legend {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 11px;
  color: #9ea598;
  font-weight: 600;
}
.topo-legend span { display: inline-flex; align-items: center; gap: 6px; }
.line-main { display: inline-block; width: 16px; height: 2px; background: var(--dl-lime); }
.line-dash { display: inline-block; width: 16px; height: 0; border-top: 2px dashed #8c9684; }
.topo-clear-btn {
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1d211a;
  color: #d0d6cc;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.topo-clear-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.topo-empty {
  flex: 1;
  min-height: 440px;
  border-radius: 16px;
  border: 1px solid #23281f;
  background: #0d0f0c;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 32px;
  text-align: center;
}
.topo-empty-icon {
  width: 62px;
  height: 62px;
  border-radius: 18px;
  background: rgba(183, 255, 60, .09);
  border: 1.5px dashed rgba(183, 255, 60, .6);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 24px;
}
.topo-empty strong { font-size: 16px; color: #fff; }
.topo-empty p { margin: 0; font-size: 12px; color: #9ea598; max-width: 280px; }
.topo-empty-actions { margin-top: 6px; }
.topo-ghost-btn {
  height: 36px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1c2019;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.topo-ghost-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 十字坐标栅格视口外框（承托固定定位的缩放 HUD） */
.pcb-stage-frame {
  position: relative;
  flex: 1;
  min-height: 480px;
  border-radius: 16px;
  border: 1px solid #23281f;
  background-color: #0d0f0c;
  background-image:
    linear-gradient(rgba(183, 255, 60, .045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(183, 255, 60, .045) 1px, transparent 1px);
  background-size: 26px 26px;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}
.pcb-viewport {
  position: relative;
  flex: 1;
  padding: 14px 14px 56px;
  overflow: auto;
}
.pcb-canvas-sizer {
  margin: 0 auto;
  position: relative;
}
.pcb-zoom-layer {
  transform-origin: top left;
  transition: transform .18s ease;
}

.epoch-rail {
  position: relative;
  height: 28px;
  margin-bottom: 6px;
  border-bottom: 1px solid #23281f;
}
.epoch-col {
  position: absolute;
  top: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.epoch-tag {
  font-size: 10.5px;
  font-weight: 700;
  color: #aeb6a8;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.epoch-tag.live { color: var(--dl-lime); }
.epoch-dot {
  width: 6px;
  height: 6px;
  border-radius: 999px;
  background: #5a6154;
}
.epoch-dot.live { background: var(--dl-lime); box-shadow: 0 0 8px var(--dl-lime); }
.epoch-dot.wish { background: transparent; border: 1.5px solid var(--dl-lime); }
.epoch-period { font-size: 10px; color: #7a8174; }

.pcb-board { position: relative; }
.pcb-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 1;
}
@keyframes laserFlow {
  from { stroke-dashoffset: 36; }
  to { stroke-dashoffset: 0; }
}
.laser-run {
  stroke-dasharray: 7 11;
  animation: laserFlow 1.4s linear infinite;
}

/* 连线遥测芯片 */
.pcb-chip {
  position: absolute;
  z-index: 3;
  transform: translate(-50%, -50%);
  padding: 5px 8px;
  border-radius: 10px;
  background: #171b14;
  border: 1px solid rgba(183, 255, 60, .44);
  box-shadow: 0 6px 14px rgba(0, 0, 0, .45);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 1px;
  min-width: 108px;
  max-width: 152px;
  text-align: center;
  pointer-events: none;
}
.pcb-chip.wish { border-style: dashed; background: #141a10; }
.pcb-chip.alt {
  border-style: dashed;
  border-color: #4a5244;
  background: #151813;
  min-width: 82px;
}
.chip-gap { font-size: 9px; color: #9ea598; white-space: nowrap; }
.chip-delta { font-size: 10px; font-weight: 800; color: #fff; white-space: nowrap; }
.chip-outflow { font-size: 9.5px; font-weight: 700; color: var(--dl-lime); white-space: nowrap; }

/* 节点卡 */
.node-anchor-wrap { position: absolute; z-index: 4; }
.pcb-node-card {
  width: 100%;
  padding: 10px;
  border-radius: 18px;
  background: #191d17;
  border: 1.5px solid #2e342a;
  color: #fff;
  cursor: pointer;
  text-align: left;
  display: flex;
  flex-direction: column;
  transition: transform .15s, border-color .15s, box-shadow .15s;
}
.pcb-node-card:hover { transform: translateY(-2px); border-color: #6a7562; }
.pcb-node-card.mainProduct { border-color: rgba(183, 255, 60, .7); }
.pcb-node-card.planned { border: 1.5px dashed rgba(183, 255, 60, .65); background: #141911; }
.pcb-node-card.alt { border: 1.5px dashed #454d3f; background: #161914; padding: 9px; }
.pcb-node-card.warning { border-color: var(--dl-warning); }
.pcb-node-card.selected {
  border: 2px solid var(--dl-lime);
  background: #1d2219;
  box-shadow: 0 0 0 3px rgba(183, 255, 60, .24), 0 12px 24px rgba(0, 0, 0, .45);
}

.node-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}
.node-card-top.compact { margin-bottom: 6px; }
.node-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 9.5px;
  font-weight: 800;
  white-space: nowrap;
}
.node-badge.lime { background: var(--dl-lime); color: var(--dl-black); }
.node-badge.active { background: rgba(183, 255, 60, .2); color: var(--dl-lime); }
.node-badge.wish { background: rgba(183, 255, 60, .14); color: var(--dl-lime); border: 1px solid rgba(183, 255, 60, .35); }
.node-badge.sold { background: rgba(41, 196, 119, .16); color: #5ce69d; border: 1px solid rgba(41, 196, 119, .35); }
.node-badge.warn { background: rgba(245, 166, 35, .18); color: #ffbe4d; border: 1px solid rgba(245, 166, 35, .4); }
.node-badge.muted { background: #232720; color: #b5bcb0; border: 1px solid #32382d; }
.node-role-code { font-size: 9px; color: #8c9386; font-weight: 700; }

.node-plinth {
  height: 76px;
  margin: 8px 0;
  border-radius: 12px;
  overflow: hidden;
  background: #f5f6f3;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
}
.node-plinth.dark { background: #1d2418; border: 1px dashed rgba(183, 255, 60, .35); }
.node-plinth img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.node-title {
  font-size: 12.5px;
  font-weight: 800;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.node-brand {
  margin-top: 2px;
  font-size: 10px;
  color: #959c8f;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.node-price-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 6px;
  margin-top: auto;
  padding-top: 7px;
  border-top: 1px solid #292f25;
}
.node-price { font-size: 12.5px; font-weight: 800; color: #fff; }
.pcb-node-card.selected .node-price { color: var(--dl-lime); }
.node-use { font-size: 9.5px; color: #a7aea1; white-space: nowrap; }
.node-foot {
  margin-top: 3px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 9.5px;
  color: #7f867a;
}
.node-foot .sold-tag { color: #5ce69d; font-weight: 700; }
.node-foot .active { color: var(--dl-lime); }

.alt-state { font-size: 9.5px; color: #9ea598; font-weight: 700; }
.alt-state.live { color: var(--dl-lime); }
.alt-body { display: flex; align-items: center; gap: 9px; min-width: 0; }
.alt-thumb {
  width: 44px;
  height: 52px;
  border-radius: 10px;
  overflow: hidden;
  background: #f5f6f3;
  flex: none;
}
.alt-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.alt-info { min-width: 0; display: flex; flex-direction: column; gap: 2px; }

/* 底部停靠快捷挂载栏 */
.node-quick-dock {
  position: absolute;
  left: 50%;
  bottom: -14px;
  transform: translate(-50%, 50%);
  z-index: 8;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 5px;
  border-radius: 999px;
  background: #0f100e;
  border: 1px solid var(--dl-lime);
  box-shadow: 0 6px 16px rgba(0, 0, 0, .55);
  white-space: nowrap;
}
.node-quick-dock button {
  height: 22px;
  padding: 0 8px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 10px;
  font-weight: 800;
  cursor: pointer;
}
.node-quick-dock button.secondary { background: #22271e; color: var(--dl-lime); }
.node-quick-dock button:hover { opacity: .9; }

/* 方案 A 百分比缩放 HUD（始终固定右下角，不随滚动漂移） */
.zoom-hud {
  position: absolute;
  right: 14px;
  bottom: 12px;
  z-index: 9;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 999px;
  background: #171b14;
  border: 1px solid #31382c;
  color: #fff;
  box-shadow: 0 6px 16px rgba(0, 0, 0, .45);
}
.zoom-hud button {
  height: 24px;
  min-width: 24px;
  padding: 0 7px;
  border: 0;
  border-radius: 999px;
  background: #252b21;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.zoom-hud button:hover:not(:disabled) { background: var(--dl-lime); color: var(--dl-black); }
.zoom-hud button:disabled { opacity: .4; cursor: not-allowed; }
.zoom-hud .pct { background: transparent; color: var(--dl-lime); min-width: 44px; }
.zoom-hud .fit-btn { padding: 0 10px; }
</style>
