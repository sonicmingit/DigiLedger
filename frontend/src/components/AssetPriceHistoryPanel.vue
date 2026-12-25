<template>
  <section v-if="shouldShowPanel" class="card price-history-card" aria-labelledby="price-history-heading">
    <div class="card-heading">
      <div>
        <div class="title-row">
          <h3 id="price-history-heading">历史价格变动</h3>
          <span class="count-pill">{{ recordCount }} 条观测记录</span>
        </div>
        <span class="subtitle">以主商品购入价为基准，追踪后续各平台行情与降价幅度</span>
      </div>
      <PrimaryButton label="记录价格" :icon="plusIcon" @click="openCreate" />
    </div>

    <div v-if="loading && !view" class="inline-state">正在加载历史价格…</div>
    <div v-else-if="error" class="inline-state error">
      <span>{{ error }}</span>
      <button type="button" class="secondary-button" @click="load">重试</button>
    </div>
    <template v-else-if="view && recordCount > 0">
      <!-- 4 KPI summary blocks -->
      <div class="kpi-grid">
        <article class="kpi-box">
          <div class="kpi-label">
            <span>购入基准价</span>
            <span class="mini-pill neutral">起点</span>
          </div>
          <strong class="kpi-value">{{ view.baseline ? money(view.baseline.price) : '未录入' }}</strong>
          <small class="kpi-sub">
            <template v-if="view.baseline">
              {{ view.baseline.purchaseDate || '日期未填' }}<template v-if="view.baseline.platformName"> · {{ view.baseline.platformName }}</template>
            </template>
            <template v-else>录入主商品购买记录后自动同步</template>
          </small>
        </article>

        <article class="kpi-box" :class="{ highlight: recordCount > 0 }">
          <div class="kpi-label">
            <span>最新观测价</span>
            <span v-if="latestRateBadge" class="mini-pill" :class="latestRateBadge.tone">{{ latestRateBadge.text }}</span>
          </div>
          <strong class="kpi-value" :class="{ muted: view.summary.latestPrice == null }">
            {{ view.summary.latestPrice != null ? money(view.summary.latestPrice) : '—' }}
          </strong>
          <small class="kpi-sub">
            <template v-if="view.summary.latestPrice != null">
              <template v-if="view.summary.changeFromBaseline != null">
                较购入 {{ signedMoney(view.summary.changeFromBaseline) }} ·
              </template>
              {{ view.summary.latestObservedDate || '—' }}
            </template>
            <template v-else>尚未记录后续行情</template>
          </small>
        </article>

        <article class="kpi-box">
          <div class="kpi-label">
            <span>历史最低</span>
            <span v-if="recordCount > 0" class="mini-pill dark">史低</span>
          </div>
          <strong class="kpi-value" :class="{ muted: view.summary.lowestPrice == null }">
            {{ view.summary.lowestPrice != null ? money(view.summary.lowestPrice) : '—' }}
          </strong>
          <small class="kpi-sub">
            <template v-if="view.summary.lowestPrice != null">
              {{ view.summary.lowestDate || '—' }}<template v-if="view.summary.lowestPlatformName"> · {{ view.summary.lowestPlatformName }}</template>
            </template>
            <template v-else>暂无数据</template>
          </small>
        </article>

        <article class="kpi-box">
          <div class="kpi-label">
            <span>历史最高 / 最大跌幅</span>
          </div>
          <strong class="kpi-value" :class="{ muted: view.summary.highestPrice == null }">
            {{ view.summary.highestPrice != null ? money(view.summary.highestPrice) : '—' }}
          </strong>
          <small class="kpi-sub">
            <template v-if="view.summary.maxDropRateFromBaseline != null">
              较购入最大变动 {{ formatSignedRate(view.summary.maxDropRateFromBaseline) }}
            </template>
            <template v-else-if="view.summary.highestDate">{{ view.summary.highestDate }}</template>
            <template v-else>暂无数据</template>
          </small>
        </article>
      </div>

      <!-- Empty state when no observations -->
      <div v-if="recordCount === 0" class="empty-guide">
        <strong>暂无后续价格变动记录</strong>
        <p>看到降价、大促好价或二手行情时，点击「记录价格」存下价格、平台、链接与截屏，自动生成走势图。</p>
        <PrimaryButton label="记录第一条价格" :icon="plusIcon" @click="openCreate" />
      </div>

      <!-- Chart + Records table -->
      <template v-else>
        <div class="chart-shell">
          <div class="chart-top">
            <div class="chart-legend">
              <span v-if="view.baseline" class="legend-item"><i class="legend-dot dark" />购入基准价</span>
              <span class="legend-item"><i class="legend-dot lime" />观测价格</span>
              <span v-if="view.baseline" class="legend-item"><i class="legend-dash" />购入基准线（{{ money(view.baseline.price) }}）</span>
            </div>
            <div v-if="activePoint" class="inspector-pill">
              <strong>{{ activePoint.date || '—' }} · {{ activePoint.isBaseline ? '购入基准 ' : '' }}{{ money(activePoint.price) }}</strong>
              <span v-if="!activePoint.isBaseline && activePoint.diffFromBaseline != null" class="mini-pill" :class="diffTone(activePoint.diffFromBaseline)">
                {{ signedMoney(activePoint.diffFromBaseline) }}<template v-if="activePoint.diffRateFromBaseline != null"> ({{ formatSignedRate(activePoint.diffRateFromBaseline) }})</template>
              </span>
              <span class="inspector-meta">
                {{ activePoint.platformName || '未填平台' }}<template v-if="activePoint.notes"> · {{ activePoint.notes }}</template>
              </span>
            </div>
          </div>

          <div class="svg-scroll">
            <svg class="price-svg" :viewBox="`0 0 ${SVG_W} ${SVG_H}`" role="img" :aria-label="`${assetName} 历史价格变动趋势图`">
              <defs>
                <linearGradient :id="gradientId" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="#b7ff3c" stop-opacity="0.45" />
                  <stop offset="100%" stop-color="#b7ff3c" stop-opacity="0.02" />
                </linearGradient>
              </defs>

              <g v-for="tick in chartModel.yTicks" :key="tick.value">
                <line :x1="PAD_L" :y1="tick.y" :x2="SVG_W - PAD_R" :y2="tick.y" stroke="#ebefe6" stroke-width="1" />
                <text :x="PAD_L - 8" :y="tick.y + 4" text-anchor="end" fill="#8b9487" font-size="10">{{ compactMoney(tick.value) }}</text>
              </g>

              <g v-if="chartModel.baselineY !== null && view.baseline">
                <line
                  :x1="PAD_L"
                  :y1="chartModel.baselineY"
                  :x2="SVG_W - PAD_R"
                  :y2="chartModel.baselineY"
                  stroke="#8b9785"
                  stroke-width="1.5"
                  stroke-dasharray="5 4"
                />
                <rect :x="SVG_W - PAD_R - 112" :y="chartModel.baselineY - 19" width="112" height="16" rx="8" fill="#eef2e9" />
                <text :x="SVG_W - PAD_R - 56" :y="chartModel.baselineY - 8" text-anchor="middle" fill="#4f5c49" font-size="9.5" font-weight="700">
                  购入基准 {{ compactMoney(view.baseline.price) }}
                </text>
              </g>

              <path v-if="chartModel.areaPath" :d="chartModel.areaPath" :fill="`url(#${gradientId})`" />
              <path
                v-if="chartModel.linePath"
                :d="chartModel.linePath"
                fill="none"
                stroke="#26351f"
                stroke-width="2.5"
                stroke-linejoin="round"
                stroke-linecap="round"
              />

              <g
                v-for="pt in chartModel.points"
                :key="pt.key"
                class="chart-node"
                @mouseenter="activeIndex = pt.index"
                @click="activeIndex = pt.index"
              >
                <circle
                  v-if="pt.index === activeIndex"
                  :cx="pt.x"
                  :cy="pt.y"
                  r="13"
                  fill="#b7ff3c"
                  fill-opacity="0.35"
                />
                <circle
                  :cx="pt.x"
                  :cy="pt.y"
                  :r="pt.index === activeIndex ? 7 : 5"
                  :fill="pt.isBaseline ? '#26351f' : '#9ee827'"
                  stroke="#ffffff"
                  stroke-width="2.2"
                />
                <text :x="pt.x" :y="pt.y - 12" text-anchor="middle" fill="#171915" font-size="11" font-weight="800">
                  {{ compactMoney(pt.price) }}
                </text>
                <g v-if="pt.isLowest">
                  <rect :x="pt.x - 16" :y="pt.y + 9" width="32" height="14" rx="7" fill="#26351f" />
                  <text :x="pt.x" :y="pt.y + 19" text-anchor="middle" fill="#dfff9b" font-size="9" font-weight="700">史低</text>
                </g>
                <text
                  :x="pt.x"
                  :y="SVG_H - 10"
                  text-anchor="middle"
                  :fill="pt.index === activeIndex ? '#171915' : '#7a8075'"
                  font-size="10.5"
                  :font-weight="pt.index === activeIndex ? '700' : '500'"
                >
                  {{ shortDate(pt.date) }}{{ pt.isBaseline ? ' 购入' : '' }}
                </text>
              </g>
            </svg>
          </div>
        </div>

        <div class="table-bar">
          <h4>价格明细记录</h4>
          <div class="sort-toggle" role="group" aria-label="排序方式">
            <button type="button" :class="{ active: sortOrder === 'desc' }" @click="sortOrder = 'desc'">最新在前</button>
            <button type="button" :class="{ active: sortOrder === 'asc' }" @click="sortOrder = 'asc'">时间正序</button>
          </div>
        </div>

        <div class="table-scroll">
          <table>
            <thead>
              <tr>
                <th>日期 / 购入后</th>
                <th>价格</th>
                <th>较购入价</th>
                <th>较上次</th>
                <th>发现平台</th>
                <th>相关链接</th>
                <th>截图</th>
                <th>备注</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in tableRows"
                :key="row.key"
                :class="{ 'baseline-row': row.isBaseline, 'active-row': row.chartIndex === activeIndex }"
                @mouseenter="activeIndex = row.chartIndex"
              >
                <td class="date-cell">
                  <strong>{{ row.date || '—' }}</strong>
                  <small>{{ row.dayHint }}</small>
                </td>
                <td><strong class="price-strong">{{ money(row.price) }}</strong></td>
                <td>
                  <span v-if="row.isBaseline" class="mini-pill neutral">基准价</span>
                  <span v-else-if="row.diffFromBaseline != null" class="mini-pill" :class="diffTone(row.diffFromBaseline)">
                    {{ signedMoney(row.diffFromBaseline) }}<template v-if="row.diffRateFromBaseline != null"> ({{ formatSignedRate(row.diffRateFromBaseline) }})</template>
                  </span>
                  <span v-else>—</span>
                </td>
                <td>
                  <span v-if="!row.isBaseline && row.diffFromPrevious != null" class="prev-diff" :class="diffTone(row.diffFromPrevious)">
                    {{ signedMoney(row.diffFromPrevious) }}
                  </span>
                  <span v-else>—</span>
                </td>
                <td>{{ row.platformName || '—' }}</td>
                <td>
                  <a v-if="row.productLink" :href="safeHref(row.productLink)" target="_blank" rel="noreferrer" class="link-chip">
                    查看链接 ↗
                  </a>
                  <span v-else>—</span>
                </td>
                <td>
                  <button
                    v-if="row.attachments?.length"
                    type="button"
                    class="shot-chip"
                    @click="emit('preview-attachments', `${row.date} · 价格截图`, row.attachments)"
                  >
                    截图 {{ row.attachments.length }} 张
                  </button>
                  <span v-else>—</span>
                </td>
                <td class="note-cell" :title="row.notes || ''">{{ row.notes || '—' }}</td>
                <td>
                  <span v-if="row.isBaseline" class="readonly-hint">只读锚点</span>
                  <div v-else class="row-actions">
                    <button type="button" class="text-button" @click="openEdit(row.record!)">编辑</button>
                    <button type="button" class="text-button danger" @click="confirmDelete(row.record!)">删除</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
    </template>
  </section>

  <AssetPriceRecordDialog
    v-model="dialogOpen"
    :asset-id="assetId"
    :asset-name="assetName"
    :baseline-price="view?.baseline?.price"
    :baseline-date="view?.baseline?.purchaseDate"
    :current-lowest-price="view?.summary?.lowestPrice"
    :platforms="platforms"
    :record="editingRecord"
    @saved="handleSaved"
  />
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import { deleteAssetPriceHistory, fetchAssetPriceHistory } from '@/api/assets'
import AssetPriceRecordDialog from '@/components/AssetPriceRecordDialog.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import plusIcon from '@/assets/icons/plus.svg'
import type {
  AssetPriceHistoryRecord,
  AssetPriceHistoryView,
  PlatformItem
} from '@/types'

const props = defineProps<{
  assetId: number
  assetName: string
  platforms: PlatformItem[]
  refreshTrigger?: number
}>()

const emit = defineEmits<{
  'preview-attachments': [title: string, attachments: string[]]
  changed: []
}>()

const SVG_W = 760
const SVG_H = 210
const PAD_L = 56
const PAD_R = 30
const PAD_T = 26
const PAD_B = 34

const gradientId = `dl-price-area-${Math.random().toString(36).slice(2, 8)}`
const loading = ref(false)
const error = ref('')
const view = ref<AssetPriceHistoryView | null>(null)
const sortOrder = ref<'desc' | 'asc'>('desc')
const activeIndex = ref<number>(0)
const dialogOpen = ref(false)
const editingRecord = ref<AssetPriceHistoryRecord | null>(null)

const recordCount = computed(() => view.value?.records.length ?? 0)
const shouldShowPanel = computed(() => Boolean(error.value) || recordCount.value > 0)

const money = (value?: number | null) =>
  value == null ? '—' : `¥${Number(value).toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`

const compactMoney = (value: number) => {
  const num = Number(value)
  if (!Number.isFinite(num)) return '—'
  if (Math.abs(num) >= 10000) return `¥${(num / 10000).toFixed(1)}万`
  return `¥${num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
}

const signedMoney = (value: number) => {
  const num = Number(value)
  const prefix = num > 0 ? '+' : num < 0 ? '-' : ''
  return `${prefix}¥${Math.abs(num).toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
}

const formatSignedRate = (rate: number) => {
  const num = Number(rate)
  return `${num > 0 ? '+' : ''}${num.toFixed(1)}%`
}

const diffTone = (value: number) => {
  const num = Number(value)
  if (num < 0) return 'drop'
  if (num > 0) return 'rise'
  return 'neutral'
}

const shortDate = (date?: string | null) => {
  if (!date) return '—'
  return date.length >= 10 ? date.slice(5) : date
}

const safeHref = (url: string) => {
  const trimmed = url.trim()
  if (/^https?:\/\//i.test(trimmed)) return trimmed
  return `https://${trimmed}`
}

const latestRateBadge = computed(() => {
  const rate = view.value?.summary?.changeRateFromBaseline
  if (rate === null || rate === undefined) return null
  const num = Number(rate)
  const arrow = num < 0 ? '↓' : num > 0 ? '↑' : '—'
  return {
    tone: diffTone(num),
    text: `${arrow} ${Math.abs(num).toFixed(1)}%`
  }
})

interface ChartDataPoint {
  key: string
  index: number
  isBaseline: boolean
  date: string | null
  price: number
  platformName?: string | null
  notes?: string | null
  diffFromBaseline?: number | null
  diffRateFromBaseline?: number | null
  recordId?: number
}

const chronologicalPoints = computed<ChartDataPoint[]>(() => {
  if (!view.value) return []
  const pts: ChartDataPoint[] = []
  if (view.value.baseline) {
    pts.push({
      key: 'baseline',
      index: 0,
      isBaseline: true,
      date: view.value.baseline.purchaseDate ?? null,
      price: Number(view.value.baseline.price),
      platformName: view.value.baseline.platformName,
      notes: '主商品购入价'
    })
  }
  view.value.records.forEach((record) => {
    pts.push({
      key: `rec-${record.id}`,
      index: pts.length,
      isBaseline: false,
      date: record.observedDate,
      price: Number(record.price),
      platformName: record.platformName,
      notes: record.notes,
      diffFromBaseline: record.diffFromBaseline,
      diffRateFromBaseline: record.diffRateFromBaseline,
      recordId: record.id
    })
  })
  return pts
})

const activePoint = computed(() => chronologicalPoints.value[activeIndex.value] ?? chronologicalPoints.value.at(-1) ?? null)

const chartModel = computed(() => {
  const pts = chronologicalPoints.value
  const plotW = SVG_W - PAD_L - PAD_R
  const plotH = SVG_H - PAD_T - PAD_B
  if (!pts.length) {
    return { points: [], yTicks: [], linePath: '', areaPath: '', baselineY: null as number | null }
  }
  const prices = pts.map(p => p.price)
  const minP = Math.min(...prices)
  const maxP = Math.max(...prices)
  const span = Math.max(maxP - minP, Math.max(maxP * 0.15, 20))
  const step = span > 1000 ? 100 : span > 200 ? 50 : 10
  const yMin = Math.max(0, Math.floor((minP - span * 0.2) / step) * step)
  const yMax = Math.ceil((maxP + span * 0.2) / step) * step
  const range = Math.max(yMax - yMin, 1)

  const xOf = (i: number) => (pts.length === 1 ? PAD_L + plotW / 2 : PAD_L + (plotW * i) / (pts.length - 1))
  const yOf = (val: number) => PAD_T + plotH - ((val - yMin) / range) * plotH

  // Mark the lowest observed point (last occurrence if tied)
  let lowestObsIndex = -1
  let lowestPrice = Infinity
  pts.forEach((p, idx) => {
    if (p.price <= lowestPrice) {
      lowestPrice = p.price
      if (!p.isBaseline) lowestObsIndex = idx
    }
  })

  const coords = pts.map((p, i) => ({
    ...p,
    x: xOf(i),
    y: yOf(p.price),
    isLowest: i === lowestObsIndex
  }))

  const linePath = coords.length >= 2
    ? coords.map((c, i) => `${i === 0 ? 'M' : 'L'} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`).join(' ')
    : ''
  const areaPath = coords.length >= 2
    ? `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(PAD_T + plotH).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(PAD_T + plotH).toFixed(1)} Z`
    : ''

  const tickValues = [yMin, Math.round((yMin + yMax) / 2), yMax]
  const yTicks = tickValues.map(value => ({ value, y: yOf(value) }))
  const baselineY = view.value?.baseline ? yOf(Number(view.value.baseline.price)) : null

  return { points: coords, yTicks, linePath, areaPath, baselineY }
})

interface TableRow {
  key: string
  chartIndex: number
  isBaseline: boolean
  date: string | null
  dayHint: string
  price: number
  diffFromBaseline?: number | null
  diffRateFromBaseline?: number | null
  diffFromPrevious?: number | null
  platformName?: string | null
  productLink?: string | null
  attachments?: string[]
  notes?: string | null
  record?: AssetPriceHistoryRecord
}

const tableRows = computed<TableRow[]>(() => {
  if (!view.value) return []
  const hasBase = Boolean(view.value.baseline)
  const baseRow: TableRow | null = view.value.baseline
    ? {
        key: 'baseline',
        chartIndex: 0,
        isBaseline: true,
        date: view.value.baseline.purchaseDate ?? null,
        dayHint: '购入当天',
        price: Number(view.value.baseline.price),
        platformName: view.value.baseline.platformName,
        notes: '由主商品购买记录自动同步'
      }
    : null

  const obsRows: TableRow[] = view.value.records.map((record, idx) => {
    const gap = record.daysAfterPurchase
    const dayHint = gap == null
      ? '观测记录'
      : gap > 0
        ? `购入后 ${gap} 天`
        : gap === 0
          ? '购入当天'
          : `购入前 ${Math.abs(gap)} 天`
    return {
      key: `rec-${record.id}`,
      chartIndex: hasBase ? idx + 1 : idx,
      isBaseline: false,
      date: record.observedDate,
      dayHint,
      price: Number(record.price),
      diffFromBaseline: record.diffFromBaseline,
      diffRateFromBaseline: record.diffRateFromBaseline,
      diffFromPrevious: record.diffFromPrevious,
      platformName: record.platformName,
      productLink: record.productLink,
      attachments: record.attachments,
      notes: record.notes,
      record
    }
  })

  if (sortOrder.value === 'desc') {
    const reversed = [...obsRows].reverse()
    return baseRow ? [...reversed, baseRow] : reversed
  }
  return baseRow ? [baseRow, ...obsRows] : obsRows
})

async function load() {
  if (!props.assetId) return
  loading.value = true
  error.value = ''
  try {
    view.value = await fetchAssetPriceHistory(props.assetId)
    activeIndex.value = Math.max(0, chronologicalPoints.value.length - 1)
  } catch (e) {
    error.value = (e as Error).message || '加载历史价格失败'
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingRecord.value = null
  dialogOpen.value = true
}

function openEdit(record: AssetPriceHistoryRecord) {
  editingRecord.value = record
  dialogOpen.value = true
}

async function handleSaved() {
  await load()
  emit('changed')
}

async function confirmDelete(record: AssetPriceHistoryRecord) {
  try {
    await dlConfirm({
      title: '删除价格记录',
      message: `确认删除 ${record.observedDate}（${money(record.price)}）这条价格记录？`,
      detail: '删除后该条市场观察价将从价格走势中移除，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    await deleteAssetPriceHistory(props.assetId, record.id)
    ElMessage.success('价格记录已删除')
    await load()
    emit('changed')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error((e as Error).message || '删除失败')
    }
  }
}

defineExpose({ openCreate, reload: load })

watch(() => [props.assetId, props.refreshTrigger], load)
onMounted(load)
</script>

<style scoped>
.price-history-card {
  margin-top: 18px;
  padding: 20px 22px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
}
.card-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 14px;
  flex-wrap: wrap;
}
.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}
.card-heading h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}
.count-pill {
  display: inline-flex;
  align-items: center;
  padding: 3px 10px;
  border-radius: 999px;
  background: #eef0eb;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}
.subtitle {
  display: block;
  margin-top: 5px;
  color: var(--dl-muted);
  font-size: 12px;
}
.inline-state {
  min-height: 110px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--dl-muted);
  font-size: 12px;
}
.inline-state.error {
  color: var(--dl-danger);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}
.kpi-box {
  padding: 14px 16px;
  border-radius: 16px;
  background: #f7f8f5;
  border: 1px solid #ecefe8;
  min-width: 0;
}
.kpi-box.highlight {
  background: linear-gradient(135deg, #ebffc8 0%, #f5ffe2 100%);
  border-color: #d6f59e;
}
.kpi-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  color: var(--dl-text-secondary);
  font-size: 11px;
}
.kpi-value {
  display: block;
  margin-top: 7px;
  font-size: 22px;
  line-height: 1.25;
  letter-spacing: -0.03em;
  color: var(--dl-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kpi-value.muted {
  color: #9ba197;
}
.kpi-sub {
  display: block;
  margin-top: 5px;
  color: var(--dl-muted);
  font-size: 11px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.mini-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  white-space: nowrap;
}
.mini-pill.neutral {
  background: #eef0eb;
  color: #5c6358;
}
.mini-pill.drop {
  background: #e6f6ee;
  color: #1f8a5b;
}
.mini-pill.rise {
  background: #fdece8;
  color: #c9513b;
}
.mini-pill.dark {
  background: #26351f;
  color: #dfff9b;
}

.empty-guide {
  margin-top: 18px;
  padding: 28px 20px;
  border-radius: 18px;
  background: #f8faf5;
  border: 1px dashed #d3dacb;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 8px;
}
.empty-guide strong {
  font-size: 14px;
  color: var(--dl-text);
}
.empty-guide p {
  margin: 0 0 6px;
  max-width: 400px;
  color: var(--dl-muted);
  font-size: 12px;
  line-height: 1.6;
}

.chart-shell {
  margin-top: 18px;
  padding: 16px 16px 12px;
  border-radius: 18px;
  background: #fafbf8;
  border: 1px solid #e9ede5;
}
.chart-top {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}
.chart-legend {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 11px;
  color: var(--dl-text-secondary);
}
.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.legend-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  display: inline-block;
}
.legend-dot.dark {
  background: #26351f;
}
.legend-dot.lime {
  background: #8acb26;
}
.legend-dash {
  width: 16px;
  border-top: 2px dashed #8b9785;
  display: inline-block;
}
.inspector-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #ffffff;
  border: 1px solid #dfe4da;
  font-size: 11px;
  color: var(--dl-text);
  flex-wrap: wrap;
}
.inspector-meta {
  color: var(--dl-muted);
}

.svg-scroll {
  width: 100%;
  overflow-x: auto;
}
.price-svg {
  width: 100%;
  min-width: 520px;
  height: 210px;
  display: block;
  overflow: visible;
}
.chart-node {
  cursor: pointer;
}

.table-bar {
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.table-bar h4 {
  margin: 0;
  font-size: 14px;
}
.sort-toggle {
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  background: #eef1ea;
  gap: 2px;
}
.sort-toggle button {
  border: 0;
  background: transparent;
  color: #626c5d;
  font-size: 11px;
  font-weight: 700;
  padding: 4px 10px;
  border-radius: 999px;
  cursor: pointer;
}
.sort-toggle button.active {
  background: #26351f;
  color: #ffffff;
}

.table-scroll {
  margin-top: 12px;
  overflow-x: auto;
}
.price-history-card table {
  width: 100%;
  min-width: 820px;
  border-collapse: collapse;
  font-size: 12px;
}
.price-history-card th {
  padding: 9px 8px;
  border-bottom: 1px solid #dfe2db;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}
.price-history-card td {
  padding: 11px 8px;
  border-bottom: 1px solid #eceee9;
  color: var(--dl-text-secondary);
  vertical-align: middle;
  white-space: nowrap;
}
.price-history-card tbody tr:last-child td {
  border-bottom: 0;
}
.price-history-card tbody tr.baseline-row {
  background: #f8faf5;
}
.price-history-card tbody tr.active-row {
  background: #f4fce8;
}
.date-cell strong {
  display: block;
  color: var(--dl-text);
  font-size: 12px;
}
.date-cell small {
  color: var(--dl-muted);
  font-size: 10px;
}
.price-strong {
  color: var(--dl-text);
  font-size: 14px;
}
.prev-diff {
  font-weight: 700;
}
.prev-diff.drop {
  color: #1f8a5b;
}
.prev-diff.rise {
  color: #c9513b;
}
.prev-diff.neutral {
  color: var(--dl-muted);
}
.link-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: 999px;
  background: #edf5e3;
  color: #45660c;
  font-size: 11px;
  font-weight: 600;
  text-decoration: none;
}
.link-chip:hover {
  background: #e1f3c9;
}
.shot-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border: 1px solid #dce2d6;
  border-radius: 999px;
  background: #ffffff;
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.shot-chip:hover {
  border-color: #9ed936;
  background: #f6ffe7;
}
.note-cell {
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--dl-muted);
}
.readonly-hint {
  font-size: 11px;
  color: #8c9388;
}
.row-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
@media (max-width: 1080px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 600px) {
  .kpi-grid {
    grid-template-columns: 1fr;
  }
}
</style>
