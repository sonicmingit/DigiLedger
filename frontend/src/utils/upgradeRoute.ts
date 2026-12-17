import type {
  UpgradeActualSummary,
  UpgradeGraphLink,
  UpgradeGraphNode,
  UpgradeRelationType,
  UpgradeRouteItem,
  UpgradeRouteStatus
} from '@/types'

export type NodePosition = 'BEFORE' | 'ALTERNATIVE' | 'AFTER'

export interface PositionedNode {
  node: UpgradeGraphNode
  generation: number
  rowIndex: number
  x: number
  y: number
  width: number
  height: number
}

export interface PositionedEdge {
  id: string
  link: UpgradeGraphLink
  type: UpgradeRelationType
  isPlanned: boolean
  fromX: number
  fromY: number
  toX: number
  toY: number
  chipX: number
  chipY: number
  gapText: string
  deltaText: string
  outflowText: string
}

export interface EpochRowMeta {
  generation: number
  code: string
  label: string
  period: string
  y: number
  height: number
  centerY: number
  isCurrent: boolean
  isPlannedOnly: boolean
}

export interface TopologyLayout {
  width: number
  height: number
  epochRailX: number
  epochs: EpochRowMeta[]
  nodes: PositionedNode[]
  edges: PositionedEdge[]
}

export const LAYOUT_CONST = {
  PAD_X: 24,
  PAD_TOP: 24,
  PAD_BOTTOM: 44,
  EPOCH_W: 112,
  EPOCH_GAP: 22,
  MAIN_W: 392,
  MAIN_H: 138,
  ROW_GAP: 74,
  ALT_GAP: 134
} as const

export function formatMoney(value?: number | null): string {
  const num = Number(value ?? 0)
  return `¥${(Number.isFinite(num) ? num : 0).toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
}

export function formatSignedMoney(value?: number | null): string {
  if (value === null || value === undefined || !Number.isFinite(Number(value))) return '待计算'
  const num = Number(value)
  return `${num > 0 ? '+' : num < 0 ? '−' : ''}${formatMoney(Math.abs(num))}`
}

export function formatYearMonth(value?: string | null): string {
  if (!value) return '待补充'
  const matched = value.match(/^(\d{4})-(\d{2})/)
  return matched ? `${matched[1]}.${matched[2]}` : value
}

export function formatFullDate(value?: string | null): string {
  if (!value) return '未记录'
  const matched = value.match(/^(\d{4}-\d{2}-\d{2})/)
  return matched ? matched[1] : value
}

/** 统一“X年X个月（Y天）”口径，月数按 30 天近似换算 */
export function formatDuration(days?: number | null): string {
  if (days === null || days === undefined || !Number.isFinite(Number(days))) return '待计算'
  const normalizedDays = Math.max(0, Math.round(Number(days)))
  const totalMonths = Math.floor(normalizedDays / 30)
  const years = Math.floor(totalMonths / 12)
  const months = totalMonths % 12
  const calendarPart = years > 0 ? `${years}年${months}个月` : `${months}个月`
  return `${calendarPart}（${normalizedDays}天）`
}

export function formatCompactDuration(days?: number | null): string {
  if (days === null || days === undefined || !Number.isFinite(Number(days))) return '待补充'
  const normalizedDays = Math.max(0, Math.round(Number(days)))
  const totalMonths = Math.floor(normalizedDays / 30)
  const years = Math.floor(totalMonths / 12)
  const months = totalMonths % 12
  if (years > 0 && months > 0) return `${years}年${months}个月`
  if (years > 0) return `${years}年`
  if (months > 0) return `${months}个月`
  return `${normalizedDays}天`
}

export function daysBetweenDates(start: string, end: string): number {
  return Math.abs(Math.round((new Date(end).getTime() - new Date(start).getTime()) / 86400000))
}

export function routeStatusLabel(status?: UpgradeRouteStatus): string {
  if (status === 'COMPLETED') return '已完成'
  if (status === 'ARCHIVED') return '已归档'
  return '进行中'
}

export function nodeName(node: UpgradeGraphNode): string {
  return node.label || node.name || node.title || node.targetName || '未命名物品'
}

export function nodeGeneration(node: UpgradeGraphNode): number {
  return Math.max(1, Number(node.level || 1))
}

export function generationLabel(gen: number): string {
  return `第 ${gen} 代`
}

export function generationCode(gen: number): string {
  return `GEN_${String(gen).padStart(2, '0')}`
}

/**
 * 只有未关联真实物品的心愿/计划节点才判定为规划态；
 * 避免历史真实物品节点因 DB 默认 status='PLANNED' 而被误判为心愿规划。
 */
export function isPlannedNode(node: UpgradeGraphNode): boolean {
  if (node.assetId) return false
  return node.nodeType === 'WISHLIST' || node.nodeType === 'PLANNED'
}

export function hasMainSale(node: UpgradeGraphNode): boolean {
  return Boolean(node.mainSaleDate || node.mainSaleNetIncome != null)
}

export function isSoldNode(node: UpgradeGraphNode): boolean {
  return Boolean(node.sold || node.assetStatus === '已出售' || hasMainSale(node))
}

export function nodeStatusLabel(node: UpgradeGraphNode): string {
  if (isPlannedNode(node)) return '心愿规划'
  if (isSoldNode(node)) return '已出售'
  if (node.assetStatus) return node.assetStatus
  if (node.status && node.status !== 'PLANNED') return node.status
  return '使用中'
}

export function nodePrimaryAmount(node: UpgradeGraphNode): number | undefined {
  return node.primaryPurchaseAmount ?? node.purchasePrice ?? node.plannedBudget
}

export function relationTypeOf(link: UpgradeGraphLink): UpgradeRelationType {
  return link.relationType || 'SEQUENCE'
}

export function gapLabel(link: UpgradeGraphLink): string {
  if (link.purchaseGapDays === null || link.purchaseGapDays === undefined) return '间隔待补充'
  if (link.purchaseGapDays < 0) return `早于前代 ${Math.abs(link.purchaseGapDays)} 天`
  return `${formatCompactDuration(link.purchaseGapDays)}（${link.purchaseGapDays}天）`
}

export function priceDeltaLabel(link: UpgradeGraphLink): string {
  if (link.purchasePriceDelta === null || link.purchasePriceDelta === undefined) return '价差待补充'
  return `差价 ${formatSignedMoney(link.purchasePriceDelta)}`
}

export function netOutflowLabel(link: UpgradeGraphLink): string {
  if (link.replacementNetOutflow == null) {
    if (link.calculationStatus === 'PLAN_OR_DATA_INCOMPLETE') return '待物品入账'
    if (link.calculationStatus === 'DATA_INCOMPLETE') return '数据待补充'
    return '出售后计算'
  }
  return `实补 ${formatMoney(link.replacementNetOutflow)}`
}

export function routeActual(route?: UpgradeRouteItem): UpgradeActualSummary {
  return route?.actualSummary || {
    assetCount: 0,
    totalSpend: 0,
    primarySpend: 0,
    extraSpend: 0,
    totalIncome: 0,
    netInvestment: 0,
    dailyCost: 0
  }
}

export function calcRecoveryRate(spend?: number, income?: number): number {
  const s = Number(spend || 0)
  const i = Number(income || 0)
  if (s <= 0 || i <= 0) return 0
  return Math.min(100, Math.round((i / s) * 1000) / 10)
}

export function routePeriodText(route?: UpgradeRouteItem): string {
  if (!route?.periodStart) return '时间跨度待补充'
  const start = formatYearMonth(route.periodStart)
  const end = route.periodEnd && route.periodEnd !== route.periodStart ? formatYearMonth(route.periodEnd) : '至今'
  return `${start} — ${end}`
}

export function fallbackCoverSvg(gen: number, dark = false): string {
  const bg = dark ? '#1a2016' : '#eef8dc'
  const fg = dark ? '#b7ff3c' : '#4a6b00'
  return `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns="http://www.w3.org/2000/svg" width="160" height="160" viewBox="0 0 160 160"><rect width="160" height="160" rx="16" fill="${bg}"/><text x="80" y="84" dominant-baseline="middle" text-anchor="middle" fill="${fg}" font-family="sans-serif" font-weight="700" font-size="22">GEN ${String(gen).padStart(2, '0')}</text></svg>`
  )}`
}

/** Stable device columns and generations are calculated before filtering. */
export function computeTopologyLayout(
  visibleNodes: UpgradeGraphNode[],
  links: UpgradeGraphLink[],
  mainAssetId?: number | null,
  allNodes: UpgradeGraphNode[] = visibleNodes
): TopologyLayout {
  const { PAD_X, PAD_TOP, PAD_BOTTOM, EPOCH_W, EPOCH_GAP, MAIN_W, MAIN_H, ROW_GAP, ALT_GAP } = LAYOUT_CONST
  const mainX = PAD_X + EPOCH_W + EPOCH_GAP
  const source = [...allNodes].sort((a, b) => (a.laneOrder ?? 0) - (b.laneOrder ?? 0) || Number(a.sort || 0) - Number(b.sort || 0) || a.nodeId - b.nodeId)
  // Missing legacy lane metadata remains deterministic without inventing relationships.
  const laneKey = (n: UpgradeGraphNode) => n.laneId != null ? `lane-${n.laneId}` : `legacy-${n.mainline ? 'main' : n.nodeId}`
  const lanes = [...new Set(source.map(laneKey))]
  const generations = [...new Set(source.map(nodeGeneration))].sort((a, b) => b - a)
  const maxGen = generations[0] ?? 1
  const visible = new Set(visibleNodes.map(n => n.nodeId))
  const epochs = generations.map(gen => {
    const bucket = source.filter(n => nodeGeneration(n) === gen)
    const dates = bucket.map(n => n.purchaseDate || n.periodLabel).filter(Boolean).sort() as string[]
    const y = PAD_TOP + (maxGen - gen) * (MAIN_H + ROW_GAP)
    return { generation: gen, code: generationCode(gen), label: generationLabel(gen), period: dates[0] ? formatYearMonth(dates[0]) : '待定', y, height: MAIN_H, centerY: y + MAIN_H / 2, isCurrent: bucket.some(n => Boolean(mainAssetId && n.assetId === mainAssetId)), isPlannedOnly: bucket.every(isPlannedNode) }
  })
  const nodes: PositionedNode[] = source.filter(n => visible.has(n.nodeId)).map(node => ({
    node, generation: nodeGeneration(node), rowIndex: maxGen - nodeGeneration(node),
    x: mainX + lanes.indexOf(laneKey(node)) * (MAIN_W + ALT_GAP),
    y: PAD_TOP + (maxGen - nodeGeneration(node)) * (MAIN_H + ROW_GAP), width: MAIN_W, height: MAIN_H
  }))
  const byId = new Map(nodes.map(n => [n.node.nodeId, n]))
  const edges: PositionedEdge[] = []
  for (const link of links) {
    const from = byId.get(link.fromNodeId)
    const to = byId.get(link.toNodeId)
    if (!from || !to) continue
    const type = relationTypeOf(link)
    const horizontal = type !== 'SEQUENCE'
    const left = from.x < to.x ? from : to
    const right = from.x < to.x ? to : from
    const fromX = horizontal ? left.x + left.width : from.x + from.width / 2
    const toX = horizontal ? right.x : to.x + to.width / 2
    const fromY = horizontal ? left.y + left.height / 2 : from.y
    const toY = horizontal ? right.y + right.height / 2 : to.y + to.height
    edges.push({ id: `link-${link.linkId}`, link, type, isPlanned: isPlannedNode(from.node) || isPlannedNode(to.node), fromX, fromY, toX, toY,
      chipX: (fromX + toX) / 2, chipY: (fromY + toY) / 2,
      gapText: horizontal ? type === 'PARALLEL' ? '并行使用' : '备用／对比' : gapLabel(link),
      deltaText: horizontal ? '' : priceDeltaLabel(link), outflowText: horizontal ? '' : netOutflowLabel(link) })
  }
  return { width: mainX + Math.max(1, lanes.length) * (MAIN_W + ALT_GAP) - ALT_GAP + PAD_X,
    height: Math.max(240, PAD_TOP + (maxGen - (generations[generations.length - 1] ?? 1)) * (MAIN_H + ROW_GAP) + MAIN_H + PAD_BOTTOM),
    epochRailX: PAD_X + EPOCH_W - 8, epochs, nodes, edges }
}

/** 导出当前路线明细表为 UTF-8 BOM CSV */
export function exportRouteTableCsv(routeName: string, nodes: UpgradeGraphNode[], links: UpgradeGraphLink[], allNodes = nodes): void {
  const headers = ['代际', '物品名称', '状态', '直接前代', '购买日期', '主商品金额', '总投入', '使用时长', '出售净收入', '与前代间隔', '购买价差', '实际升级补款']
  const namesById = new Map(allNodes.map(node => [node.nodeId, nodeName(node)]))
  const predecessorName = (link: UpgradeGraphLink) => namesById.get(link.fromNodeId) || `节点 #${link.fromNodeId}`
  const rows = nodes.map(n => {
    const predecessors = links.filter(l => l.toNodeId === n.nodeId && relationTypeOf(l) === 'SEQUENCE')
    const render = (fn: (l: UpgradeGraphLink) => string) => predecessors.map(l => `${predecessorName(l)} ${fn(l)}`).join('；')
    return [
      generationLabel(nodeGeneration(n)),
      nodeName(n),
      nodeStatusLabel(n),
      predecessors.map(predecessorName).join('；') || '无',
      formatFullDate(n.purchaseDate || n.periodLabel),
      nodePrimaryAmount(n) ?? '',
      n.totalInvest ?? n.plannedBudget ?? '',
      formatDuration(n.useDays),
      hasMainSale(n) ? n.mainSaleNetIncome ?? '' : '',
      render(gapLabel),
      render(priceDeltaLabel),
      render(netOutflowLabel)
    ].map(v => `"${String(v ?? '').replace(/"/g, '""')}"`).join(',')
  })
  const csv = '\uFEFF' + [headers.join(','), ...rows].join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `${routeName || '升级路线'}-明细.csv`
  a.click()
  URL.revokeObjectURL(url)
}
