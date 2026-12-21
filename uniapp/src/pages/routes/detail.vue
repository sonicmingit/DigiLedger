<template>
  <view class="page route-detail" :class="{ 'dotted-bg': viewMode === 'graph' }">
    <view class="top-bar">
      <PageBackButton fallback="/pages/routes/index" />
      <text class="top-title">{{ graph?.routeName || "路线详情" }}</text>
      <view class="icon-circle touch" role="button" tabindex="0" aria-label="路线概况" @click="showSummary = !showSummary">
        <view class="more-dots" aria-hidden="true">
          <view /><view /><view />
        </view>
      </view>
    </view>

    <view v-if="loading" class="loading">整理路线…</view>
    <view v-else-if="error" class="error touch" @click="load">{{ error }}，点击重试</view>
    <template v-else-if="graph">
      <!-- 08.1 / 08.2 分段切换 -->
      <view class="mode-tabs" role="tablist" aria-label="路线查看方式">
        <view
          class="mode-tab touch"
          :class="{ active: viewMode === 'graph' }"
          role="tab"
          tabindex="0"
          :aria-selected="viewMode === 'graph'"
          @click="viewMode = 'graph'"
        >
          路线图
        </view>
        <view
          class="mode-tab touch"
          :class="{ active: viewMode === 'list' }"
          role="tab"
          tabindex="0"
          :aria-selected="viewMode === 'list'"
          @click="viewMode = 'list'"
        >
          代际列表
        </view>
      </view>

      <view v-if="showSummary" class="summary-card card">
        <view>
          <text class="sum-label">净投入</text>
          <text class="sum-val">{{ money(graph.actualSummary?.netInvestment) }}</text>
        </view>
        <view>
          <text class="sum-label">物品</text>
          <text class="sum-val">{{ graph.actualSummary?.assetCount || actualCount }} 件</text>
        </view>
        <view>
          <text class="sum-label">日均成本</text>
          <text class="sum-val">{{ money(graph.actualSummary?.dailyCost) }}</text>
        </view>
      </view>

      <!-- 08.1 并行路线图 -->
      <view v-if="viewMode === 'graph'" class="graph-canvas">
        <view
          v-for="(generation, gIndex) in generations"
          :key="generation.level"
          class="gen-block"
        >
          <view class="gen-head">
            <view class="gen-pill" :class="{ current: gIndex === 0 }">
              <text>{{ generationLabel(generation.level) }}</text>
            </view>
            <text class="gen-status">
              {{ gIndex === 0 ? "当前使用" : generation.nodes.length > 1 ? "并行使用" : `${generation.nodes.length} 件` }}
            </text>
          </view>

          <view class="node-grid" :class="{ single: generation.nodes.length === 1 }">
            <view
              v-for="node in generation.nodes"
              :key="node.nodeId"
              class="graph-col"
            >
              <view
                class="device-card touch"
                :class="{
                  main: isCurrentMain(node),
                  planned: node.nodeType !== 'ASSET',
                  clickable: Boolean(node.assetId),
                }"
                role="button"
                tabindex="0"
                @click="openNode(node)"
              >
                <view class="card-top">
                  <view class="device-img">
                    <MediaImage
                      v-if="node.coverImageUrl"
                      :src="resolveMediaUrl(node.coverImageUrl)"
                      mode="aspectFill"
                    />
                    <image v-else class="fallback-icon" src="/static/icons/nav-assets.svg" mode="aspectFit" aria-hidden="true" />
                  </view>
                  <text class="device-badge">
                    {{ isCurrentMain(node) ? "主物品" : node.assetStatus || nodeTypeLabel(node.nodeType) }}
                  </text>
                </view>
                <text class="device-name">{{ nodeName(node) }}</text>
                <text class="device-price">{{ money(nodeAmount(node)) }}</text>
              </view>

              <!-- 升级测算卡片（实线连接） -->
              <view
                v-for="step in upgradeSteps.get(node.nodeId)"
                :key="step.id"
                class="step-connector"
              >
                <text class="arrow-up">↑</text>
                <view class="delta-card">
                  <text v-if="step.gapText" class="delta-gap">{{ step.gapText }}</text>
                  <text v-if="step.priceDeltaText" class="delta-main">{{ step.priceDeltaText }}</text>
                  <text v-if="step.outflowText" class="delta-sub">{{ step.outflowText }}</text>
                </view>
                <view class="stem-down" />
              </view>
            </view>
          </view>

          <view v-if="generation.nodes.length > 1 && gIndex > 0" class="parallel-bar">
            <view class="dashed-line" />
            <text class="parallel-pill">并行使用</text>
            <view class="dashed-line" />
          </view>
        </view>
      </view>

      <!-- 08.2 代际列表 -->
      <view v-else class="list-view">
        <view
          v-for="(generation, gIndex) in generations"
          :key="generation.level"
          class="list-gen"
        >
          <view class="list-gen-head">
            <text class="list-gen-title">{{ generationLabel(generation.level) }}</text>
            <text class="list-gen-sub">
              {{ gIndex === 0 ? `使用中 ${generation.nodes.length} 件` : generation.nodes.length > 1 ? "并行使用" : `${generation.nodes.length} 件` }}
            </text>
          </view>

          <view
            v-for="(node, nIdx) in generation.nodes"
            :key="node.nodeId"
            class="list-node touch"
            role="button"
            tabindex="0"
            @click="openNode(node)"
          >
            <view class="list-thumb" :class="nIdx % 2 === 1 ? 'tone-lime' : 'tone-white'">
              <MediaImage
                v-if="node.coverImageUrl"
                :src="resolveMediaUrl(node.coverImageUrl)"
                mode="aspectFill"
              />
              <image v-else class="fallback-icon" src="/static/icons/nav-assets.svg" mode="aspectFit" aria-hidden="true" />
            </view>
            <view class="list-copy">
              <text class="list-name">{{ nodeName(node) }}</text>
              <text class="list-meta">{{ listNodeMeta(node) }}</text>
            </view>
            <view v-if="node.assetId" class="chevron-right" />
          </view>
        </view>
      </view>

      <view v-if="graph.warnings?.length" class="warnings card">
        <text class="warning-title">数据提示</text>
        <text v-for="warning in graph.warnings" :key="warning">{{ warning }}</text>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import { onLoad } from "@dcloudio/uni-app";
import PageBackButton from "@/components/PageBackButton.vue";
import MediaImage from "@/components/MediaImage.vue";
import {
  api,
  type UpgradeGraph,
  type UpgradeNode,
} from "@/services/api";
import { resolveMediaUrl } from "@/services/media";

const id = ref(0),
  graph = ref<UpgradeGraph>(),
  loading = ref(true),
  error = ref(""),
  showSummary = ref(false),
  viewMode = ref<"graph" | "list">("graph");

const generations = computed(() => {
    const grouped = new Map<number, UpgradeNode[]>();
    for (const node of graph.value?.nodes || []) {
      const level = Number(node.level || 0);
      grouped.set(level, [...(grouped.get(level) || []), node]);
    }
    return [...grouped.entries()]
      .sort(([a], [b]) => b - a)
      .map(([level, nodes]) => ({
        level,
        nodes: nodes.sort(
          (a, b) =>
            (a.laneOrder ?? a.sort ?? 0) - (b.laneOrder ?? b.sort ?? 0) ||
            a.nodeId - b.nodeId,
        ),
      }));
  }),
  actualCount = computed(
    () => graph.value?.nodes.filter((node) => node.nodeType === "ASSET").length || 0,
  );

const money = (value?: number) =>
    `¥${Number(value || 0).toLocaleString("zh-CN", { maximumFractionDigits: 2 })}`,
  signedMoney = (value: number) =>
    `${value >= 0 ? "+" : "-"}${money(Math.abs(value))}`,
  generationLabel = (level: number) => (level > 0 ? `第 ${level} 代` : "起点"),
  nodeName = (node: UpgradeNode) =>
    node.name || node.title || node.targetName || "未命名物品",
  nodeAmount = (node: UpgradeNode) =>
    Number(node.primaryPurchaseAmount || node.totalInvest || 0),
  nodeTypeLabel = (type?: UpgradeNode["nodeType"]) =>
    type === "WISHLIST" ? "心愿" : type === "PLANNED" ? "计划" : "物品",
  isCurrentMain = (node: UpgradeNode) =>
    node.assetId != null && node.assetId === graph.value?.route?.mainAssetId;

const upgradeSteps = computed(() => {
  const steps = new Map<
    number,
    Array<{
      id: number;
      previous: string;
      gapText: string;
      priceDeltaText: string;
      outflowText: string;
    }>
  >();
  const nodes = new Map(graph.value?.nodes.map((node) => [node.nodeId, node]));
  for (const link of graph.value?.links || []) {
    if ((link.relationType ?? "SEQUENCE") !== "SEQUENCE") continue;
    const previous = nodes.get(link.fromNodeId);
    if (!previous || !nodes.has(link.toNodeId)) continue;
    const gap = link.purchaseGapDays;
    const gapText =
      gap == null ? "" : gap < 0 ? "早于前代" : `间隔 ${gap.toLocaleString("zh-CN")} 天`;
    const priceDeltaText =
      link.purchasePriceDelta != null
        ? `主购价差 ${signedMoney(link.purchasePriceDelta)}`
        : "";
    const outflowText =
      link.replacementNetOutflow != null
        ? `补款 ${money(link.replacementNetOutflow)}`
        : link.calculationStatus === "WAITING_FOR_SALE"
          ? "前代出售后计算"
          : "";
    const incoming = steps.get(link.toNodeId) ?? [];
    incoming.push({
      id: link.linkId,
      previous: nodeName(previous),
      gapText,
      priceDeltaText,
      outflowText,
    });
    steps.set(link.toNodeId, incoming);
  }
  return steps;
});

function listNodeMeta(node: UpgradeNode) {
  const step = upgradeSteps.value.get(node.nodeId)?.[0];
  if (step) {
    return [
      `前代 ${step.previous}`,
      step.outflowText || step.priceDeltaText,
    ]
      .filter(Boolean)
      .join(" · ");
  }
  return [node.assetStatus || nodeTypeLabel(node.nodeType), `主购 ${money(nodeAmount(node))}`]
    .filter(Boolean)
    .join(" · ");
}

function openNode(node: UpgradeNode) {
  if (!node.assetId) return;
  uni.navigateTo({ url: `/pages/assets/detail?id=${node.assetId}` });
}

async function load() {
  loading.value = true;
  error.value = "";
  try {
    graph.value = await api.upgradeRouteGraph(id.value);
  } catch (e) {
    error.value = (e as Error).message;
  } finally {
    loading.value = false;
  }
}

onLoad((query) => {
  id.value = Number(query?.id || 0);
  load();
});
</script>

<style scoped>
.route-detail {
  background: var(--dl-bg);
  padding-bottom: calc(40px + env(safe-area-inset-bottom));
}
.route-detail.dotted-bg {
  background-image: radial-gradient(#dfe3da 1.1px, transparent 1.1px);
  background-size: 18px 18px;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 18px;
}
.top-title {
  flex: 1;
  text-align: center;
  color: var(--dl-ink);
  font-size: 17px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.more-dots {
  display: flex;
  align-items: center;
  gap: 3px;
}
.more-dots > view {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--dl-ink);
}
.mode-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-bottom: 22px;
}
.mode-tab {
  height: 46px;
  border-radius: 16px;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 600;
  box-shadow: var(--shadow-soft);
}
.mode-tab.active {
  background: var(--dl-ink);
  color: #ffffff;
  box-shadow: none;
}
.summary-card {
  margin-bottom: 18px;
  padding: 16px 18px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.sum-label,
.sum-val {
  display: block;
}
.sum-label {
  color: var(--dl-muted);
  font-size: 11px;
}
.sum-val {
  margin-top: 4px;
  color: var(--dl-ink);
  font-family: var(--font-num);
  font-size: 15px;
  font-weight: 700;
}
.gen-block + .gen-block {
  margin-top: 22px;
}
.gen-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.gen-pill {
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-size: 12px;
  font-weight: 700;
}
.gen-pill.current {
  background: var(--dl-ink);
  color: #ffffff;
}
.gen-status {
  color: var(--dl-text-secondary);
  font-size: 13px;
}
.node-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.node-grid.single {
  grid-template-columns: 1fr;
}
.graph-col {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.device-card {
  padding: 14px;
  border-radius: 24px;
  background: var(--dl-white);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}
.device-card.main {
  background: var(--dl-lime);
}
.device-card.planned {
  background: var(--dl-accent-soft);
}
.card-top {
  width: 100%;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 6px;
}
.device-img {
  width: 68px;
  height: 68px;
  border-radius: 16px;
  background: rgba(245, 246, 243, 0.7);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.device-badge {
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.device-card.main .device-badge {
  color: var(--dl-deep-accent);
  font-weight: 700;
}
.device-name {
  margin-top: 12px;
  width: 100%;
  color: var(--dl-ink);
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.device-price {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-family: var(--font-num);
  font-size: 13px;
  font-weight: 600;
}
.step-connector {
  display: flex;
  flex-direction: column;
  align-items: center;
}
.arrow-up {
  margin: 6px 0 4px;
  color: var(--dl-ink);
  font-size: 18px;
  line-height: 1;
}
.delta-card {
  width: 100%;
  padding: 12px 10px;
  border-radius: 18px;
  background: var(--dl-white);
  box-shadow: var(--shadow-soft);
  text-align: center;
}
.delta-gap,
.delta-main,
.delta-sub {
  display: block;
}
.delta-gap {
  color: var(--dl-muted);
  font-size: 11px;
}
.delta-main {
  margin-top: 4px;
  color: var(--dl-ink);
  font-size: 13px;
  font-weight: 700;
}
.delta-sub {
  margin-top: 4px;
  color: var(--dl-text-secondary);
  font-size: 11px;
}
.stem-down {
  width: 1.5px;
  height: 14px;
  background: var(--dl-ink);
  opacity: 0.45;
}
.parallel-bar {
  margin-top: 14px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.dashed-line {
  flex: 1;
  border-top: 1.5px dashed var(--dl-muted);
}
.parallel-pill {
  padding: 4px 12px;
  border-radius: 999px;
  background: var(--dl-white);
  color: var(--dl-ink);
  font-size: 12px;
  font-weight: 600;
}
.fallback-icon {
  width: 24px;
  height: 24px;
  filter: brightness(0);
  opacity: 0.48;
}

/* 08.2 代际列表 */
.list-gen + .list-gen {
  margin-top: 26px;
}
.list-gen-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 10px;
}
.list-gen-title {
  color: var(--dl-ink);
  font-size: 18px;
  font-weight: 700;
}
.list-gen-sub {
  color: var(--dl-muted);
  font-size: 13px;
}
.list-node {
  min-height: 78px;
  padding: 8px 0;
  justify-content: flex-start;
  gap: 14px;
}
.list-thumb {
  width: 60px;
  height: 60px;
  flex: 0 0 60px;
  border-radius: 16px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.list-thumb.tone-white {
  background: var(--dl-white);
}
.list-thumb.tone-lime {
  background: var(--dl-accent-soft);
}
.list-copy {
  flex: 1;
  min-width: 0;
}
.list-name,
.list-meta {
  display: block;
}
.list-name {
  color: var(--dl-ink);
  font-size: 16px;
  font-weight: 700;
}
.list-meta {
  margin-top: 4px;
  color: var(--dl-muted);
  font-size: 13px;
}
.warnings {
  margin-top: 20px;
  padding: 16px;
}
.warnings text {
  display: block;
  color: var(--dl-text-secondary);
  font-size: 12px;
  line-height: 1.6;
}
.warning-title {
  color: var(--dl-ink) !important;
  font-weight: 700;
  margin-bottom: 6px;
}
</style>
