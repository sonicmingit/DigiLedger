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
  isMainNode: boolean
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
  ALT_W: 300,
  ALT_H: 118,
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
    `<svg xmlns="http://www.w3.org/2000/svg" width="160" height="160" viewBox="0 0 160 160"><rect width="160" height="160" rx="16" fill="${bg}"/><text x="80" y="84" dominant-baseline="middle" text-anchor="middle" fill="${fg}" font-family="sans-serif" font-weight="700" font-size="22">GEN ${String(gen).padStart(2, '0')}</text></svg>`
  )}`
}

/**
 * 纵向主线 + 横向同级分支布局引擎：
 * - 最新一代位于最上方，向下依次递减至第 1 代，天然适配 10~20+ 代长链路且保持 100% 清晰大字号；
 * - 同代备用节点沿该代右侧横向展开，使用虚线分支与行内对比标签清晰区分主线与旁支。
 */
export function computeTopologyLayout(
  visibleNodes: UpgradeGraphNode[],
  links: UpgradeGraphLink[],
  mainAssetId?: number | null
): TopologyLayout {
  const { PAD_X, PAD_TOP, PAD_BOTTOM, EPOCH_W, EPOCH_GAP, MAIN_W, MAIN_H, ALT_W, ALT_H, ROW_GAP, ALT_GAP } = LAYOUT_CONST
  const mainX = PAD_X + EPOCH_W + EPOCH_GAP

  const genMap = new Map<number, UpgradeGraphNode[]>()
  for (const node of visibleNodes) {
    const gen = nodeGeneration(node)
    const bucket = genMap.get(gen) || []
    bucket.push(node)
    genMap.set(gen, bucket)
  }

  // 最新代在最上方，第 1 代在最下方
  const sortedGens = Array.from(genMap.keys()).sort((a, b) => b - a)
  const epochs: EpochRowMeta[] = []
  const positioned: PositionedNode[] = []
  const posById = new Map<number, PositionedNode>()

  let maxRight = mainX + MAIN_W
  let currentY = PAD_TOP

  sortedGens.forEach((gen, rowIndex) => {
    const bucket = (genMap.get(gen) || []).slice().sort((a, b) => {
      const aMain = a.mainline ? 1 : 0
      const bMain = b.mainline ? 1 : 0
      if (aMain !== bMain) return bMain - aMain
      return Number(a.sort || 0) - Number(b.sort || 0)
    })

    const dates = bucket.map(n => n.purchaseDate || n.periodLabel).filter(Boolean).sort() as string[]
    const isCurrent = bucket.some(n => mainAssetId && n.assetId === mainAssetId)
    const isPlannedOnly = bucket.every(n => isPlannedNode(n))

    const rowY = currentY
    const centerY = rowY + Math.round(MAIN_H / 2)

    epochs.push({
      generation: gen,
      code: generationCode(gen),
      label: generationLabel(gen),
      period: dates[0] ? formatYearMonth(dates[0]) : '待定',
      y: rowY,
      height: MAIN_H,
      centerY,
      isCurrent,
      isPlannedOnly
    })

    let nextAltX = mainX + MAIN_W + ALT_GAP

    bucket.forEach((node, idx) => {
      const isMainNode = idx === 0
      const w = isMainNode ? MAIN_W : ALT_W
      const h = isMainNode ? MAIN_H : ALT_H
      const x = isMainNode ? mainX : nextAltX
      const y = isMainNode ? rowY : rowY + Math.round((MAIN_H - ALT_H) / 2)

      if (!isMainNode) {
        nextAltX += ALT_W + 44
      }
      if (x + w > maxRight) maxRight = x + w

      const item: PositionedNode = {
        node,
        generation: gen,
        rowIndex,
        isMainNode,
        x,
        y,
        width: w,
        height: h
      }
      positioned.push(item)
      posById.set(node.nodeId, item)
    })

    currentY += MAIN_H + (rowIndex < sortedGens.length - 1 ? ROW_GAP : 0)
  })

  const edges: PositionedEdge[] = []
  const seenKeys = new Set<string>()

  // 1. 按后端真实 links 生成纵向主线连线 & 横向同级分支连线
  for (const link of links) {
    const from = posById.get(link.fromNodeId)
    const to = posById.get(link.toNodeId)
    if (!from || !to) continue

    const type = relationTypeOf(link)
    const key = `${from.node.nodeId}->${to.node.nodeId}`
    if (seenKeys.has(key)) continue
    seenKeys.add(key)

    if (type === 'ALTERNATIVE' || from.rowIndex === to.rowIndex) {
      // 同代横向虚线分支（从左侧主节点指向右侧备用节点）
      const leftNode = from.x <= to.x ? from : to
      const rightNode = from.x <= to.x ? to : from
      const startX = leftNode.x + leftNode.width
      const endX = rightNode.x
      const midY = Math.round(rightNode.y + rightNode.height / 2)
      edges.push({
        id: `link-${link.linkId}`,
        link,
        type: 'ALTERNATIVE',
        isPlanned: isPlannedNode(rightNode.node),
        fromX: startX,
        fromY: midY,
        toX: endX,
        toY: midY,
        chipX: Math.round((startX + endX) / 2),
        chipY: midY,
        gapText: '同级备用',
        deltaText: link.purchasePriceDelta != null ? formatSignedMoney(link.purchasePriceDelta) : '并行对比',
        outflowText: ''
      })
    } else {
      // 跨代纵向主线连线（旧代在下方 from，新代在上方 to）
      const topNode = from.y < to.y ? from : to
      const bottomNode = from.y < to.y ? to : from
      const busX = Math.round(mainX + MAIN_W / 2)
      const startY = bottomNode.y
      const endY = topNode.y + topNode.height
      const midY = Math.round((startY + endY) / 2)
      edges.push({
        id: `link-${link.linkId}`,
        link,
        type: 'SEQUENCE',
        isPlanned: isPlannedNode(to.node) || isPlannedNode(from.node),
        fromX: busX,
        fromY: startY,
        toX: busX,
        toY: endY,
        chipX: busX,
        chipY: midY,
        gapText: gapLabel(link),
        deltaText: priceDeltaLabel(link),
        outflowText: netOutflowLabel(link)
      })
    }
  }

  // 2. 补绘同代隐式横向分支虚线，确保无显式 link 时仍直观体现从属关系
  for (const gen of sortedGens) {
    const rowNodes = positioned.filter(p => p.generation === gen)
    if (rowNodes.length > 1) {
      const main = rowNodes[0]
      for (let i = 1; i < rowNodes.length; i++) {
        const alt = rowNodes[i]
        const exists = edges.some(
          e =>
            (e.link.fromNodeId === main.node.nodeId && e.link.toNodeId === alt.node.nodeId) ||
            (e.link.fromNodeId === alt.node.nodeId && e.link.toNodeId === main.node.nodeId)
        )
        if (!exists) {
          const prev = rowNodes[i - 1]
          const startX = prev.x + prev.width
          const endX = alt.x
          const midY = Math.round(alt.y + alt.height / 2)
          edges.push({
            id: `implicit-alt-${prev.node.nodeId}-${alt.node.nodeId}`,
            link: { linkId: -i, fromNodeId: main.node.nodeId, toNodeId: alt.node.nodeId, relationType: 'ALTERNATIVE' },
            type: 'ALTERNATIVE',
            isPlanned: isPlannedNode(alt.node),
            fromX: startX,
            fromY: midY,
            toX: endX,
            toY: midY,
            chipX: Math.round((startX + endX) / 2),
            chipY: midY,
            gapText: '同级备用',
            deltaText: '仅计总额',
            outflowText: ''
          })
        }
      }
    }
  }

  const width = maxRight + PAD_X
  const height = Math.max(240, currentY + PAD_BOTTOM)

  return {
    width,
    height,
    epochRailX: PAD_X + EPOCH_W - 8,
    epochs,
    nodes: positioned,
    edges
  }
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
