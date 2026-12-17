<template>
  <section class="card route-table-card" aria-label="路线明细表">
    <div v-if="nodes.length === 0" class="table-empty-dark">
      <strong>暂无匹配的明细记录</strong>
      <p>调整上方筛选条件或返回拓扑图添加节点。</p>
    </div>
    <div v-else class="table-scroll">
      <table class="dl-route-table">
        <thead>
          <tr>
            <th>代际</th>
            <th>物品</th>
            <th>关系类型</th>
            <th>购买日期</th>
            <th>主商品金额</th>
            <th>使用时长</th>
            <th>出售净收入</th>
            <th>与前代间隔</th>
            <th>购买价差</th>
            <th>实际升级补款</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="node in sortedNodes"
            :key="node.nodeId"
            :class="{
              activeRow: selectedNodeId === node.nodeId,
              mainRow: Boolean(mainAssetId && node.assetId === mainAssetId)
            }"
            tabindex="0"
            @click="$emit('select-row', node)"
            @keyup.enter="$emit('select-row', node)"
          >
            <td>
              <span class="gen-pill mono" :class="genPillClass(node)">
                {{ generationLabel(nodeGeneration(node)) }}
              </span>
            </td>
            <td>
              <div class="tbl-product">
                <div class="tbl-thumb" :class="{ planned: isPlannedNode(node) }">
                  <img
                    :src="node.coverImageUrl || fallbackCoverSvg(nodeGeneration(node), false)"
                    :alt="nodeName(node)"
                  />
                </div>
                <div class="tbl-product-copy">
                  <strong>{{ nodeName(node) }}</strong>
                  <span :class="{ main: Boolean(mainAssetId && node.assetId === mainAssetId), sold: isSoldNode(node) }">
                    {{ nodeStatusLabel(node) }}{{ mainAssetId && node.assetId === mainAssetId ? ' · ★ 当前主物品' : '' }}
                    <template v-if="node.dataWarnings?.length"> · ⚠ 数据待补</template>
                  </span>
                </div>
              </div>
            </td>
            <td>
              <span class="rel-pill" :class="relationPillClass(node)">{{ relationText(node) }}</span>
            </td>
            <td class="mono">{{ formatFullDate(node.purchaseDate || node.periodLabel) }}</td>
            <td class="mono"><b>{{ formatMoney(nodePrimaryAmount(node)) }}</b></td>
            <td>{{ formatDuration(node.useDays) }}</td>
            <td class="mono" :class="{ income: hasMainSale(node) }">
              {{ hasMainSale(node) ? `+${formatMoney(node.mainSaleNetIncome ?? node.salePrice)}` : '—' }}
            </td>
            <td class="mono">{{ incomingGap(node) }}</td>
            <td class="mono" :class="deltaToneClass(node)">{{ incomingDelta(node) }}</td>
            <td>
              <span v-if="incomingOutflow(node)" class="outflow-pill mono" :class="{ muted: incomingOutflow(node) === '出售后计算' }">
                {{ incomingOutflow(node) }}
              </span>
              <span v-else class="subtle">—</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { UpgradeGraphLink, UpgradeGraphNode } from '@/types'
import {
  fallbackCoverSvg,
  formatDuration,
  formatFullDate,
  formatMoney,
  formatSignedMoney,
  gapLabel,
  generationLabel,
  hasMainSale,
  isPlannedNode,
  isSoldNode,
  netOutflowLabel,
  nodeGeneration,
  nodeName,
  nodePrimaryAmount,
  nodeStatusLabel,
  relationTypeOf
} from '@/utils/upgradeRoute'

const props = defineProps<{
  nodes: UpgradeGraphNode[]
  allNodes?: UpgradeGraphNode[]
  links: UpgradeGraphLink[]
  selectedNodeId?: number
  mainAssetId?: number | null
}>()

defineEmits<{ 'select-row': [node: UpgradeGraphNode] }>()

const sortedNodes = computed(() =>
  props.nodes.slice().sort((a, b) => {
    const genDiff = nodeGeneration(b) - nodeGeneration(a)
    if (genDiff !== 0) return genDiff
    const mainDiff = (a.laneOrder ?? 0) - (b.laneOrder ?? 0)
    if (mainDiff !== 0) return mainDiff
    return Number(a.sort || 0) - Number(b.sort || 0)
  })
)

function incomingLinks(node: UpgradeGraphNode): UpgradeGraphLink[] {
  return props.links.filter(l => l.toNodeId === node.nodeId && relationTypeOf(l) === 'SEQUENCE')
}
function incomingLink(node: UpgradeGraphNode): UpgradeGraphLink | undefined { return incomingLinks(node)[0] }
function edgeValues(node: UpgradeGraphNode, fn: (link: UpgradeGraphLink) => string): string {
  const links = incomingLinks(node)
  return links.map(l => {
    const predecessor = (props.allNodes ?? props.nodes).find(n => n.nodeId === l.fromNodeId)
    return `${predecessor ? nodeName(predecessor) : `节点 #${l.fromNodeId}`}：${fn(l)}`
  }).join('；')
}

function genPillClass(node: UpgradeGraphNode): string {
  if (props.mainAssetId && node.assetId === props.mainAssetId) return 'lime'
  if (isPlannedNode(node)) return 'wish'
  return 'muted'
}

function relationText(node: UpgradeGraphNode): string {
  const labels = new Set(props.links.filter(l => l.toNodeId === node.nodeId || l.fromNodeId === node.nodeId).map(l => relationTypeOf(l) === 'SEQUENCE' ? '设备升级' : relationTypeOf(l) === 'PARALLEL' ? '并行使用' : '备用／对比'))
  return [...labels].join(' · ') || '独立记录'
}

function relationPillClass(node: UpgradeGraphNode): string {
  if (isPlannedNode(node)) return 'soft-lime'
  const text = relationText(node)
  if (text.includes('设备升级')) return 'dark'
  return 'muted'
}

function incomingGap(node: UpgradeGraphNode): string {
  return edgeValues(node, gapLabel) || '—'
}
function incomingDelta(node: UpgradeGraphNode): string {
  return edgeValues(node, l => formatSignedMoney(l.purchasePriceDelta)) || '—'
}

function deltaToneClass(node: UpgradeGraphNode): string {
  const delta = incomingLink(node)?.purchasePriceDelta
  if (delta === null || delta === undefined) return ''
  return delta > 0 ? 'up' : delta < 0 ? 'down' : ''
}

function incomingOutflow(node: UpgradeGraphNode): string {
  return edgeValues(node, netOutflowLabel)
}
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }

.route-table-card {
  padding: 10px 18px 16px;
  border: 1px solid #e3e6de;
  overflow: hidden;
}
.table-scroll { overflow-x: auto; }
.dl-route-table {
  width: 100%;
  min-width: 1040px;
  border-collapse: collapse;
  font-size: 12px;
}
.dl-route-table th {
  padding: 12px 10px;
  border-bottom: 1px solid #dfe2db;
  color: var(--dl-muted);
  font-size: 11px;
  font-weight: 700;
  text-align: left;
  white-space: nowrap;
}
.dl-route-table td {
  padding: 12px 10px;
  border-bottom: 1px solid #eff1ec;
  color: var(--dl-text-secondary);
  vertical-align: middle;
  white-space: nowrap;
}
.dl-route-table td b { color: var(--dl-text); }
.dl-route-table tbody tr {
  cursor: pointer;
  transition: background .12s;
}
.dl-route-table tbody tr:hover { background: #fafcf8; }
.dl-route-table tbody tr.mainRow { background: #f9fff0; }
.dl-route-table tbody tr.activeRow { background: #eefad8; }
.dl-route-table tbody tr:last-child td { border-bottom: 0; }

.gen-pill,
.rel-pill,
.outflow-pill {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}
.gen-pill.lime { background: var(--dl-lime); color: var(--dl-black); }
.gen-pill.wish { background: #161b12; color: var(--dl-lime); }
.gen-pill.muted { background: var(--dl-bg-alt); color: var(--dl-text-secondary); }

.rel-pill.dark { background: var(--dl-black); color: #fff; }
.rel-pill.soft-lime { background: var(--dl-accent-soft); color: #365200; }
.rel-pill.muted { background: var(--dl-bg-alt); color: var(--dl-text-secondary); }

.outflow-pill { background: var(--dl-accent-soft); color: #365200; }
.outflow-pill.muted { background: var(--dl-bg-alt); color: var(--dl-text-secondary); }

.tbl-product {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 180px;
}
.tbl-thumb {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  overflow: hidden;
  background: var(--dl-bg);
  border: 1px solid #e2e5dd;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
}
.tbl-thumb.planned { background: #f4ffdf; border-color: #c6e588; }
.tbl-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.tbl-product-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.tbl-product-copy strong {
  color: var(--dl-text);
  font-size: 12.5px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 220px;
}
.tbl-product-copy span { font-size: 10.5px; color: var(--dl-muted); }
.tbl-product-copy span.main { color: #4a6b00; font-weight: 700; }
.tbl-product-copy span.sold { color: #167a47; }

.income { color: #167a47 !important; font-weight: 700; }
.up { color: #b82c2c !important; font-weight: 700; }
.down { color: #167a47 !important; font-weight: 700; }

.table-empty-dark {
  padding: 40px 20px;
  border-radius: 16px;
  background: var(--dl-black);
  color: #fff;
  text-align: center;
}
.table-empty-dark strong { display: block; font-size: 15px; }
.table-empty-dark p { margin: 6px 0 0; font-size: 12px; color: #9ea598; }
</style>
