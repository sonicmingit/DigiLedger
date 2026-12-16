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
  colIndex: number
  isMainRow: boolean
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
  tickTopY?: number
  gapText: string
  deltaText: string
  outflowText: string
}

export interface EpochColumnMeta {
  generation: number
  code: string
  label: string
  period: string
  x: number
  width: number
  isCurrent: boolean
  isPlannedOnly: boolean
}

export interface TopologyLayout {
  width: number
  height: number
  epochs: EpochColumnMeta[]
  nodes: PositionedNode[]
  edges: PositionedEdge[]
}

export const LAYOUT_CONST = {
  PAD_X: 20,
  EPOCH_Y: 0,
  CHIP_TOP_Y: 36,
  MAIN_ROW_Y: 82,
  NODE_W: 184,
  MAIN_NODE_H: 208,
  ALT_NODE_H: 102,
  COL_GAP: 58,
  ALT_GAP: 38,
  PAD_BOTTOM: 58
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

export function isPlannedNode(node: UpgradeGraphNode): boolean {
  return node.nodeType === 'WISHLIST' || node.nodeType === 'PLANNED' || node.status === 'PLANNED'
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
  return node.assetStatus || (node.status as string) || '待补充'
}

export function nodePrimaryAmount(node: UpgradeGraphNode): number | undefined {
  return node.primaryPurchaseAmount ?? node.purchasePrice ?? node.plannedBudget
}

export function relationTypeOf(link: UpgradeGraphLink): UpgradeRelationType {
  return link.relationType || 'SEQUENCE'
}

export function gapLabel(link: UpgradeGraphLink): string {
  if (link.purchaseGapDays === null || link.purchaseGapDays === undefined) return '间隔待补充'
  return `${formatCompactDuration(link.purchaseGapDays)}（${Math.max(0, Math.round(link.purchaseGapDays))}天）`
}

export function priceDeltaLabel(link: UpgradeGraphLink): string {
  if (link.purchasePriceDelta === null || link.purchasePriceDelta === undefined) return '价差待补充'
  return `差价 ${formatSignedMoney(link.purchasePriceDelta)}`
}

export function netOutflowLabel(link: UpgradeGraphLink): string {
  if (link.replacementNetOutflow === null || link.replacementNetOutflow === undefined) return '出售后计算'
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
    `<svg xmlns="http://www.w3.org/2000/svg" width="160" height="120" viewBox="0 0 160 120"><rect width="160" height="120" rx="12" fill="${bg}"/><text x="80" y="64" dominant-baseline="middle" text-anchor="middle" fill="${fg}" font-family="sans-serif" font-weight="700" font-size="18">GEN ${String(gen).padStart(2, '0')}</text></svg>`
  )}`
}

/**
 * 计算按代际倒序（最新代在左，第 1 代在右）的确定性拓扑坐标。
 * 主线节点位于首行，同级备用节点沿同一代纵向排布，保证所有 SVG 连线与遥测芯片精准对齐。
 */
export function computeTopologyLayout(
  visibleNodes: UpgradeGraphNode[],
  links: UpgradeGraphLink[],
  mainAssetId?: number | null
): TopologyLayout {
  const { PAD_X, CHIP_TOP_Y, MAIN_ROW_Y, NODE_W, MAIN_NODE_H, ALT_NODE_H, COL_GAP, ALT_GAP, PAD_BOTTOM } = LAYOUT_CONST

  const genMap = new Map<number, UpgradeGraphNode[]>()
  for (const node of visibleNodes) {
    const gen = nodeGeneration(node)
    const bucket = genMap.get(gen) || []
    bucket.push(node)
    genMap.set(gen, bucket)
  }

  // 最新代在最左侧，第 1 代位于最右侧
  const sortedGens = Array.from(genMap.keys()).sort((a, b) => b - a)
  const epochs: EpochColumnMeta[] = []
  const positioned: PositionedNode[] = []
  const posById = new Map<number, PositionedNode>()

  let maxBottom = MAIN_ROW_Y + MAIN_NODE_H

  sortedGens.forEach((gen, colIndex) => {
    const bucket = (genMap.get(gen) || []).slice().sort((a, b) => {
      const aMain = a.mainline ? 1 : 0
      const bMain = b.mainline ? 1 : 0
      if (aMain !== bMain) return bMain - aMain
      return Number(a.sort || 0) - Number(b.sort || 0)
    })

    const colX = PAD_X + colIndex * (NODE_W + COL_GAP)
    const dates = bucket.map(n => n.purchaseDate || n.periodLabel).filter(Boolean).sort() as string[]
    const isCurrent = bucket.some(n => mainAssetId && n.assetId === mainAssetId)
    const isPlannedOnly = bucket.every(n => isPlannedNode(n))

    epochs.push({
      generation: gen,
      code: generationCode(gen),
      label: generationLabel(gen),
      period: dates[0] ? formatYearMonth(dates[0]) : '待定',
      x: colX,
      width: NODE_W,
      isCurrent,
      isPlannedOnly
    })

    let nextAltY = MAIN_ROW_Y + MAIN_NODE_H + ALT_GAP

    bucket.forEach((node, idx) => {
      const isMainRow = idx === 0
      const h = isMainRow ? MAIN_NODE_H : ALT_NODE_H
      const y = isMainRow ? MAIN_ROW_Y : nextAltY
      if (!isMainRow) {
        nextAltY += ALT_NODE_H + 18
      }
      const item: PositionedNode = {
        node,
        generation: gen,
        colIndex,
        isMainRow,
        x: colX,
        y,
        width: NODE_W,
        height: h
      }
      positioned.push(item)
      posById.set(node.nodeId, item)
      if (y + h > maxBottom) maxBottom = y + h
    })
  })

  const edges: PositionedEdge[] = []
  const seenKeys = new Set<string>()

  // 1. 先按后端真实 links 生成连线
  for (const link of links) {
    const from = posById.get(link.fromNodeId)
    const to = posById.get(link.toNodeId)
    if (!from || !to) continue

    const type = relationTypeOf(link)
    const key = `${from.node.nodeId}->${to.node.nodeId}`
    if (seenKeys.has(key)) continue
    seenKeys.add(key)

    if (type === 'ALTERNATIVE' || from.colIndex === to.colIndex) {
      // 同代纵向虚线连接
      const topNode = from.y <= to.y ? from : to
      const bottomNode = from.y <= to.y ? to : from
      const cx = topNode.x + topNode.width / 2
      const startY = topNode.y + topNode.height
      const endY = bottomNode.y
      edges.push({
        id: `link-${link.linkId}`,
        link,
        type: 'ALTERNATIVE',
        isPlanned: isPlannedNode(bottomNode.node),
        fromX: cx,
        fromY: startY,
        toX: cx,
        toY: endY,
        chipX: cx + 56,
        chipY: (startY + endY) / 2,
        gapText: '同级备用',
        deltaText: link.purchasePriceDelta != null ? formatSignedMoney(link.purchasePriceDelta) : '并行对比',
        outflowText: ''
      })
    } else {
      // 跨代主线连线（注意最新代在左，所以 from 通常在右侧，to 在左侧）
      const fromIsRight = from.x > to.x
      const startX = fromIsRight ? from.x : from.x + from.width
      const endX = fromIsRight ? to.x + to.width : to.x
      const busY = MAIN_ROW_Y + Math.round(MAIN_NODE_H * 0.42)
      const midX = (startX + endX) / 2
      edges.push({
        id: `link-${link.linkId}`,
        link,
        type: 'SEQUENCE',
        isPlanned: isPlannedNode(to.node) || isPlannedNode(from.node),
        fromX: startX,
        fromY: busY,
        toX: endX,
        toY: busY,
        chipX: midX,
        chipY: CHIP_TOP_Y,
        tickTopY: CHIP_TOP_Y + 24,
        gapText: gapLabel(link),
        deltaText: priceDeltaLabel(link),
        outflowText: netOutflowLabel(link)
      })
    }
  }

  // 2. 对同代中有备用节点但尚未有显式 ALTERNATIVE link 的情况补绘视觉辅助虚线，保证分支直观
  for (const gen of sortedGens) {
    const colNodes = positioned.filter(p => p.generation === gen)
    if (colNodes.length > 1) {
      const main = colNodes[0]
      for (let i = 1; i < colNodes.length; i++) {
        const alt = colNodes[i]
        const exists = edges.some(
          e =>
            (e.link.fromNodeId === main.node.nodeId && e.link.toNodeId === alt.node.nodeId) ||
            (e.link.fromNodeId === alt.node.nodeId && e.link.toNodeId === main.node.nodeId)
        )
        if (!exists) {
          const prev = colNodes[i - 1]
          const cx = prev.x + prev.width / 2
          const startY = prev.y + prev.height
          const endY = alt.y
          edges.push({
            id: `implicit-alt-${prev.node.nodeId}-${alt.node.nodeId}`,
            link: { linkId: -i, fromNodeId: main.node.nodeId, toNodeId: alt.node.nodeId, relationType: 'ALTERNATIVE' },
            type: 'ALTERNATIVE',
            isPlanned: isPlannedNode(alt.node),
            fromX: cx,
            fromY: startY,
            toX: cx,
            toY: endY,
            chipX: cx + 56,
            chipY: (startY + endY) / 2,
            gapText: '同级备用',
            deltaText: '仅计总额',
            outflowText: ''
          })
        }
      }
    }
  }

  const colCount = Math.max(1, sortedGens.length)
  const width = PAD_X * 2 + colCount * NODE_W + Math.max(0, colCount - 1) * COL_GAP
  const height = maxBottom + PAD_BOTTOM

  return { width, height, epochs, nodes: positioned, edges }
}

/** 导出当前路线明细表为 UTF-8 BOM CSV */
export function exportRouteTableCsv(routeName: string, nodes: UpgradeGraphNode[], links: UpgradeGraphLink[]): void {
  const linkByTo = new Map<number, UpgradeGraphLink>()
  for (const l of links) {
    if (!linkByTo.has(l.toNodeId)) linkByTo.set(l.toNodeId, l)
  }
  const headers = ['代际', '物品名称', '状态', '节点角色', '购买日期', '主商品金额', '总投入', '使用时长', '出售净收入', '与上级间隔', '购买价差', '实际升级补款']
  const rows = nodes.map(n => {
    const incoming = linkByTo.get(n.nodeId)
    const role = isPlannedNode(n) ? '心愿规划' : n.mainline ? '主线物品' : '同级备用'
    return [
      generationLabel(nodeGeneration(n)),
      nodeName(n),
      nodeStatusLabel(n),
      role,
      formatFullDate(n.purchaseDate || n.periodLabel),
      nodePrimaryAmount(n) ?? '',
      n.totalInvest ?? n.plannedBudget ?? '',
      formatDuration(n.useDays),
      hasMainSale(n) ? n.mainSaleNetIncome ?? '' : '',
      incoming && relationTypeOf(incoming) === 'SEQUENCE' ? gapLabel(incoming) : '',
      incoming && relationTypeOf(incoming) === 'SEQUENCE' ? priceDeltaLabel(incoming) : '',
      incoming && relationTypeOf(incoming) === 'SEQUENCE' ? netOutflowLabel(incoming) : ''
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
