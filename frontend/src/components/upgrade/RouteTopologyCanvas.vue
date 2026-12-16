<template>
  <section class="dark-roadmap-card" aria-label="升级路线图">
    <!-- 顶部标题栏 + 图例 + 百分比缩放控制（随顶栏常驻，长链路无需翻到底部） -->
    <div class="roadmap-header">
      <div class="roadmap-title-group">
        <h2>升级路线图</h2>
        <span class="roadmap-count mono">{{ layout.epochs.length }} 代 · {{ nodes.length }} 节点</span>
      </div>
      <div class="roadmap-controls">
        <div class="roadmap-legend">
          <span><i class="line-main" />主线迭代</span>
          <span><i class="line-dash" />同级备用 / 心愿规划</span>
        </div>
        <div class="zoom-hud" aria-label="画布缩放控制">
          <button type="button" title="缩小" :disabled="zoomPercent <= 60" @click="stepZoom(-10)">−</button>
          <button type="button" class="pct mono" title="重置为 100%" @click="setZoom(100)">{{ zoomPercent }}%</button>
          <button type="button" title="放大" :disabled="zoomPercent >= 140" @click="stepZoom(10)">＋</button>
          <button type="button" class="fit-btn" @click="fitToWidth">适应画布</button>
        </div>
        <button v-if="selectedNodeId" type="button" class="roadmap-clear-btn" @click="$emit('select', undefined)">取消选中</button>
      </div>
    </div>

    <!-- 空画布暗黑状态（07 暗黑精简风格） -->
    <div v-if="nodes.length === 0" class="roadmap-empty">
      <div class="roadmap-empty-icon" aria-hidden="true">☍</div>
      <strong>暂无可展示的路线节点</strong>
      <p>{{ isFiltered ? '当前筛选条件下没有匹配节点。' : '选择首件物品或心愿，开始构建升级路线图。' }}</p>
      <div class="roadmap-empty-actions">
        <button v-if="isFiltered" type="button" class="roadmap-ghost-btn" @click="$emit('reset-filters')">清空筛选</button>
        <PrimaryButton v-else label="添加第一件物品" :icon="plusIcon" @click="$emit('add-first')" />
      </div>
    </div>

    <!-- 纵向暗核坐标栅格画布（向下自然延伸，横向按需滚动） -->
    <div v-else ref="viewportRef" class="roadmap-viewport">
      <div class="roadmap-sizer" :style="sizerStyle">
        <div class="roadmap-zoom-layer" :style="zoomLayerStyle">
          <div class="roadmap-board" :style="{ width: `${layout.width}px`, height: `${layout.height}px` }">
            <!-- SVG：左侧代际时间轨 + 纵向主线激光总线 + 横向同级虚线分支 -->
            <svg class="roadmap-svg" :viewBox="`0 0 ${layout.width} ${layout.height}`" aria-hidden="true">
              <!-- 左侧代际纵轴主轨 -->
              <line
                v-if="layout.epochs.length > 1"
                :x1="layout.epochRailX"
                :y1="layout.epochs[0].centerY"
                :x2="layout.epochRailX"
                :y2="layout.epochs[layout.epochs.length - 1].centerY"
                stroke="#2b3126"
                stroke-width="2"
              />
              <g v-for="epoch in layout.epochs" :key="`rail-${epoch.generation}`">
                <line
                  :x1="layout.epochRailX + 6"
                  :y1="epoch.centerY"
                  :x2="layout.epochRailX + 26"
                  :y2="epoch.centerY"
                  :stroke="epoch.isCurrent ? '#b7ff3c' : '#2d3328'"
                  stroke-width="1.5"
                  stroke-dasharray="3 3"
                />
                <circle
                  :cx="layout.epochRailX"
                  :cy="epoch.centerY"
                  :r="epoch.isCurrent ? 6 : 4.5"
                  :fill="epoch.isCurrent ? '#b7ff3c' : epoch.isPlannedOnly ? '#0d0f0c' : '#4a5343'"
                  :stroke="epoch.isCurrent ? '#0d0f0c' : epoch.isPlannedOnly ? '#b7ff3c' : '#0d0f0c'"
                  stroke-width="2"
                />
              </g>

              <!-- 节点间主线与同级连线 -->
              <template v-for="edge in layout.edges" :key="edge.id">
                <template v-if="edge.type === 'SEQUENCE'">
                  <path
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    :stroke="edge.isPlanned ? 'rgba(183, 255, 60, 0.55)' : '#3d4736'"
                    :stroke-width="edge.isPlanned ? 2.2 : 4"
                    :stroke-dasharray="edge.isPlanned ? '6 5' : undefined"
                    fill="none"
                  />
                  <path
                    v-if="!edge.isPlanned"
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    stroke="#b7ff3c"
                    stroke-width="2.2"
                    fill="none"
                    class="laser-run"
                  />
                  <circle :cx="edge.fromX" :cy="edge.fromY" r="4.5" fill="#0d0f0c" stroke="#b7ff3c" stroke-width="2" />
                  <circle :cx="edge.toX" :cy="edge.toY" r="5" fill="#b7ff3c" />
                </template>
                <template v-else>
                  <path
                    :d="`M ${edge.fromX} ${edge.fromY} L ${edge.toX} ${edge.toY}`"
                    stroke="#6a7562"
                    stroke-width="2"
                    stroke-dasharray="5 4"
                    fill="none"
                  />
                  <circle :cx="edge.fromX" :cy="edge.fromY" r="4" fill="#0d0f0c" stroke="#8c9684" stroke-width="1.8" />
                  <circle :cx="edge.toX" :cy="edge.toY" r="4" fill="#0d0f0c" stroke="#8c9684" stroke-width="1.8" />
                </template>
              </template>
            </svg>

            <!-- 左侧代际标签（与每行卡片垂直居中对齐） -->
            <div
              v-for="epoch in layout.epochs"
              :key="`epoch-${epoch.generation}`"
              class="epoch-row-label"
              :style="{ top: `${epoch.centerY}px` }"
            >
              <strong class="epoch-code mono" :class="{ live: epoch.isCurrent }">{{ epoch.code }}</strong>
              <span class="epoch-period mono">{{ epoch.period }}</span>
            </div>

            <!-- 连线遥测胶囊（大字号横排，一目了然） -->
            <div
              v-for="edge in layout.edges"
              :key="`chip-${edge.id}`"
              class="edge-telemetry-pill"
              :class="{ wish: edge.isPlanned, alt: edge.type === 'ALTERNATIVE' }"
              :style="{ left: `${edge.chipX}px`, top: `${edge.chipY}px` }"
            >
              <template v-if="edge.type === 'SEQUENCE'">
                <span class="tp-gap mono">{{ edge.gapText }}</span>
                <i class="tp-sep" />
                <span class="tp-delta mono">{{ edge.deltaText }}</span>
                <i v-if="edge.outflowText" class="tp-sep" />
                <span v-if="edge.outflowText" class="tp-outflow mono">{{ edge.outflowText }}</span>
              </template>
              <template v-else>
                <span class="tp-gap">{{ edge.gapText }}</span>
                <span class="tp-delta mono">{{ edge.deltaText }}</span>
              </template>
            </div>

            <!-- 硬件节点卡片 -->
            <div
              v-for="item in layout.nodes"
              :key="item.node.nodeId"
              class="node-anchor-wrap"
              :style="{ left: `${item.x}px`, top: `${item.y}px`, width: `${item.width}px` }"
            >
              <button
                type="button"
                class="roadmap-node-card"
                :class="nodeClassList(item)"
                :style="{ height: `${item.height}px` }"
                @click="$emit('select', item.node.nodeId)"
              >
                <!-- 主线大号横排卡片 -->
                <template v-if="item.isMainNode">
                  <div class="main-node-plinth" :class="{ dark: isPlannedNode(item.node) }">
                    <img
                      :src="item.node.coverImageUrl || fallbackCoverSvg(item.generation, isPlannedNode(item.node))"
                      :alt="nodeName(item.node)"
                    />
                  </div>
                  <div class="main-node-body">
                    <div class="node-card-top">
                      <span class="node-badge" :class="badgeClass(item.node)">
                        {{ item.node.assetId && item.node.assetId === mainAssetId ? '★ 当前主力' : nodeStatusLabel(item.node) }}
                      </span>
                      <span class="node-role-code mono">{{ roleCode(item.node) }}</span>
                    </div>
                    <div class="node-title" :title="nodeName(item.node)">{{ nodeName(item.node) }}</div>
                    <div class="node-meta-line">
                      <span>{{ item.node.brandName || item.node.model || '未填写品牌 / 型号' }}</span>
                      <span class="mono">{{ formatYearMonth(item.node.purchaseDate || item.node.periodLabel) }}</span>
                    </div>
                    <div class="node-price-row">
                      <strong class="node-price mono">{{ formatMoney(nodePrimaryAmount(item.node)) }}</strong>
                      <div class="node-right-tags">
                        <span class="node-use">{{ formatCompactDuration(item.node.useDays) }}</span>
                        <span v-if="hasMainSale(item.node)" class="sold-pill mono">售 {{ formatMoney(item.node.mainSaleNetIncome ?? item.node.salePrice) }}</span>
                        <span v-else-if="isPlannedNode(item.node)" class="wish-hint">不计实支</span>
                      </div>
                    </div>
                  </div>
                </template>

                <!-- 右侧同级备用横排卡片 -->
                <template v-else>
                  <div class="alt-node-plinth">
                    <img
                      :src="item.node.coverImageUrl || fallbackCoverSvg(item.generation, isPlannedNode(item.node))"
                      :alt="nodeName(item.node)"
                    />
                  </div>
                  <div class="alt-node-body">
                    <div class="node-card-top">
                      <span class="node-badge muted">同级备用</span>
                      <span class="alt-state" :class="{ live: item.node.assetStatus === '使用中', sold: isSoldNode(item.node) }">
                        {{ nodeStatusLabel(item.node) }}
                      </span>
                    </div>
                    <div class="node-title compact" :title="nodeName(item.node)">{{ nodeName(item.node) }}</div>
                    <div class="node-price-row compact">
                      <strong class="node-price compact mono">{{ formatMoney(nodePrimaryAmount(item.node)) }}</strong>
                      <span class="node-use mono">{{ formatYearMonth(item.node.purchaseDate || item.node.periodLabel) }}</span>
                    </div>
                  </div>
                </template>
              </button>

              <!-- 选中节点快捷挂载栏（右上/右下悬浮停靠，不遮挡纵向主线与差值胶囊） -->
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
  height: `${Math.ceil(layout.value.height * scale.value)}px`
}))

const zoomLayerStyle = computed(() => ({
  width: `${layout.value.width}px`,
  transform: `scale(${scale.value})`
}))

function setZoom(val: number) {
  userLockedZoom.value = true
  zoomPercent.value = Math.min(140, Math.max(60, Math.round(val)))
}

function stepZoom(delta: number) {
  setZoom(zoomPercent.value + delta)
}

/**
 * 纵向布局下按“水平宽度”自适应：
 * 若当前宽度已能完整展示，则保持 100% 大字体；仅当存在多个同级备用超宽时适度缩放到清晰可读比例。
 */
function fitToWidth() {
  userLockedZoom.value = false
  const el = viewportRef.value
  if (!el || layout.value.width <= 0) {
    zoomPercent.value = 100
    return
  }
  const available = Math.max(360, el.clientWidth - 24)
  if (layout.value.width <= available) {
    zoomPercent.value = 100
    return
  }
  const rawPct = Math.floor((available / layout.value.width) * 100)
  zoomPercent.value = Math.min(100, Math.max(76, rawPct))
}

function nodeClassList(item: PositionedNode) {
  const n = item.node
  return {
    selected: props.selectedNodeId === n.nodeId,
    mainProduct: Boolean(props.mainAssetId && n.assetId === props.mainAssetId),
    planned: isPlannedNode(n),
    alt: !item.isMainNode,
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
    if (!userLockedZoom.value) fitToWidth()
  }
)

onMounted(async () => {
  await nextTick()
  fitToWidth()
  if (typeof ResizeObserver !== 'undefined' && viewportRef.value) {
    observer = new ResizeObserver(() => {
      if (!userLockedZoom.value) fitToWidth()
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

.dark-roadmap-card {
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  padding: 18px 20px 20px;
  display: flex;
  flex-direction: column;
  min-width: 0;
  box-shadow: 0 12px 30px rgba(15, 16, 14, .12);
}

.roadmap-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  flex-wrap: wrap;
}
.roadmap-title-group { display: flex; align-items: center; gap: 10px; }
.roadmap-title-group h2 { margin: 0; font-size: 17px; font-weight: 800; color: #fff; }
.roadmap-count {
  padding: 3px 10px;
  border-radius: 999px;
  background: #22261f;
  border: 1px solid #32382d;
  color: #c2c8bd;
  font-size: 11.5px;
  font-weight: 700;
}

.roadmap-controls {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.roadmap-legend {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: 12px;
  color: #a6ada0;
  font-weight: 600;
}
.roadmap-legend span { display: inline-flex; align-items: center; gap: 6px; }
.line-main { display: inline-block; width: 16px; height: 2.5px; background: var(--dl-lime); }
.line-dash { display: inline-block; width: 16px; height: 0; border-top: 2px dashed #8c9684; }

.zoom-hud {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 999px;
  background: #171b14;
  border: 1px solid #31382c;
}
.zoom-hud button {
  height: 26px;
  min-width: 26px;
  padding: 0 8px;
  border: 0;
  border-radius: 999px;
  background: #252b21;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.zoom-hud button:hover:not(:disabled) { background: var(--dl-lime); color: var(--dl-black); }
.zoom-hud button:disabled { opacity: .4; cursor: not-allowed; }
.zoom-hud .pct { background: transparent; color: var(--dl-lime); min-width: 48px; }
.zoom-hud .fit-btn { padding: 0 10px; font-size: 11.5px; }

.roadmap-clear-btn {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1d211a;
  color: #d0d6cc;
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
}
.roadmap-clear-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

.roadmap-empty {
  min-height: 400px;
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
.roadmap-empty-icon {
  width: 64px;
  height: 64px;
  border-radius: 18px;
  background: rgba(183, 255, 60, .09);
  border: 1.5px dashed rgba(183, 255, 60, .6);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 24px;
}
.roadmap-empty strong { font-size: 17px; color: #fff; }
.roadmap-empty p { margin: 0; font-size: 12.5px; color: #9ea598; max-width: 300px; }
.roadmap-empty-actions { margin-top: 6px; }
.roadmap-ghost-btn {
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
.roadmap-ghost-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 纵向自然延伸的坐标栅格画布 */
.roadmap-viewport {
  position: relative;
  border-radius: 16px;
  border: 1px solid #23281f;
  background-color: #0d0f0c;
  background-image:
    linear-gradient(rgba(183, 255, 60, .045) 1px, transparent 1px),
    linear-gradient(90deg, rgba(183, 255, 60, .045) 1px, transparent 1px);
  background-size: 28px 28px;
  padding: 12px;
  overflow-x: auto;
  overflow-y: visible;
}
.roadmap-sizer { position: relative; }
.roadmap-zoom-layer {
  transform-origin: top left;
  transition: transform .18s ease;
}
.roadmap-board { position: relative; }
.roadmap-svg {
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
  stroke-dasharray: 8 10;
  animation: laserFlow 1.4s linear infinite;
}

/* 左侧代际标签 */
.epoch-row-label {
  position: absolute;
  left: 16px;
  width: 102px;
  transform: translateY(-50%);
  z-index: 3;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  padding-right: 14px;
  gap: 3px;
  pointer-events: none;
}
.epoch-code {
  font-size: 13px;
  font-weight: 800;
  color: #c2c8bd;
  letter-spacing: .02em;
}
.epoch-code.live { color: var(--dl-lime); }
.epoch-period { font-size: 11.5px; color: #8c9486; font-weight: 600; }

/* 纵向主线大号遥测胶囊 & 横向备用胶囊 */
.edge-telemetry-pill {
  position: absolute;
  z-index: 5;
  transform: translate(-50%, -50%);
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-radius: 999px;
  background: #171c14;
  border: 1px solid rgba(183, 255, 60, .48);
  box-shadow: 0 6px 18px rgba(0, 0, 0, .5);
  white-space: nowrap;
  pointer-events: none;
}
.edge-telemetry-pill.wish {
  border-style: dashed;
  background: #141a10;
}
.edge-telemetry-pill.alt {
  flex-direction: column;
  gap: 2px;
  padding: 5px 10px;
  border-radius: 12px;
  border-style: dashed;
  border-color: #555e4e;
  background: #151913;
}
.tp-gap { font-size: 11.5px; color: #bcc3b7; font-weight: 600; }
.tp-delta { font-size: 12px; color: #fff; font-weight: 800; }
.tp-outflow { font-size: 12px; color: var(--dl-lime); font-weight: 800; }
.tp-sep { width: 3px; height: 3px; border-radius: 50%; background: #5a6353; display: inline-block; }

/* 节点卡片 */
.node-anchor-wrap { position: absolute; z-index: 4; }
.roadmap-node-card {
  width: 100%;
  padding: 13px 14px;
  border-radius: 20px;
  background: #191d17;
  border: 1.5px solid #2e342a;
  color: #fff;
  cursor: pointer;
  text-align: left;
  display: flex;
  align-items: center;
  gap: 14px;
  transition: transform .15s, border-color .15s, box-shadow .15s;
}
.roadmap-node-card:hover { transform: translateY(-2px); border-color: #6a7562; }
.roadmap-node-card.mainProduct { border-color: rgba(183, 255, 60, .75); }
.roadmap-node-card.planned { border: 1.5px dashed rgba(183, 255, 60, .65); background: #141911; }
.roadmap-node-card.alt {
  border: 1.5px dashed #4a5343;
  background: #161914;
  padding: 11px 12px;
  gap: 12px;
}
.roadmap-node-card.warning { border-color: var(--dl-warning); }
.roadmap-node-card.selected {
  border: 2px solid var(--dl-lime);
  background: #1d2219;
  box-shadow: 0 0 0 3px rgba(183, 255, 60, .24), 0 12px 26px rgba(0, 0, 0, .5);
}

.main-node-plinth {
  width: 106px;
  height: 106px;
  border-radius: 14px;
  overflow: hidden;
  background: #f5f6f3;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
}
.main-node-plinth.dark { background: #1d2418; border: 1px dashed rgba(183, 255, 60, .38); }
.main-node-plinth img { width: 100%; height: 100%; object-fit: cover; display: block; }

.main-node-body {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.node-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.node-badge {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}
.node-badge.lime { background: var(--dl-lime); color: var(--dl-black); }
.node-badge.active { background: rgba(183, 255, 60, .18); color: var(--dl-lime); border: 1px solid rgba(183, 255, 60, .34); }
.node-badge.wish { background: rgba(183, 255, 60, .14); color: var(--dl-lime); border: 1px solid rgba(183, 255, 60, .35); }
.node-badge.sold { background: rgba(41, 196, 119, .16); color: #5ce69d; border: 1px solid rgba(41, 196, 119, .35); }
.node-badge.warn { background: rgba(245, 166, 35, .18); color: #ffbe4d; border: 1px solid rgba(245, 166, 35, .4); }
.node-badge.muted { background: #232720; color: #b5bcb0; border: 1px solid #32382d; }
.node-role-code { font-size: 10.5px; color: #8c9386; font-weight: 700; }

.node-title {
  font-size: 16px;
  font-weight: 800;
  line-height: 1.25;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.node-title.compact { font-size: 14px; }

.node-meta-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #9ea598;
}
.node-meta-line span:first-child { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.node-price-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-top: 8px;
  border-top: 1px solid #292f25;
}
.node-price-row.compact { padding-top: 6px; margin-top: auto; }
.node-price { font-size: 16px; font-weight: 800; color: #fff; }
.node-price.compact { font-size: 14.5px; }
.roadmap-node-card.selected .node-price { color: var(--dl-lime); }

.node-right-tags { display: flex; align-items: center; gap: 8px; min-width: 0; }
.node-use { font-size: 11.5px; color: #aeb6a8; white-space: nowrap; }
.sold-pill {
  padding: 2px 7px;
  border-radius: 999px;
  background: rgba(41, 196, 119, .15);
  color: #5ce69d;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.wish-hint { font-size: 11px; color: #9ab85d; }

/* 同级备用横卡 */
.alt-node-plinth {
  width: 82px;
  height: 82px;
  border-radius: 12px;
  overflow: hidden;
  background: #f5f6f3;
  flex: none;
}
.alt-node-plinth img { width: 100%; height: 100%; object-fit: cover; display: block; }
.alt-node-body {
  flex: 1;
  min-width: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.alt-state { font-size: 11px; color: #9ea598; font-weight: 700; }
.alt-state.live { color: var(--dl-lime); }
.alt-state.sold { color: #5ce69d; }

/* 选中节点悬浮快捷挂载栏（右上角外部停靠，绝不遮挡纵向主线与差值胶囊） */
.node-quick-dock {
  position: absolute;
  right: 12px;
  top: -14px;
  z-index: 8;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 6px;
  border-radius: 999px;
  background: #0f100e;
  border: 1px solid var(--dl-lime);
  box-shadow: 0 6px 16px rgba(0, 0, 0, .55);
  white-space: nowrap;
}
.node-quick-dock button {
  height: 24px;
  padding: 0 9px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 11px;
  font-weight: 800;
  cursor: pointer;
}
.node-quick-dock button.secondary { background: #22271e; color: var(--dl-lime); }
.node-quick-dock button:hover { opacity: .9; }
</style>
