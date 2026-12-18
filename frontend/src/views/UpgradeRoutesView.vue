<!--
  升级路线主页面（V3 融合定稿版）：
  - 01 路线总览：方案 A 浅色微距点阵拓扑卡片 + 4 格 KPI
  - 02/03 路线详情：独立 5 栏暗核财务卡 + 统一定位暗黑切换筛选条 + 独立分离的暗核电路拓扑与 HUD 检查器 / 明细表
  - 04 新建路线：方案 B 暗黑顶栏三步原子向导
  - 05 挂载关联物品：方案 B 暗黑顶栏 + 方案 A 浅绿锚点卡 + 方案 B 三方向胶囊 + 方案 A 物品选择 + 方案 B 实时测算 HUD
  - 06 出售与编辑：方案 A 分组表单 + 曜石黑标题栏 + 实时净收入试算
  - 07 异常 / 空态 / 删除确认：暗黑高对比精简风格，真实收支与心愿预算严格分离
-->
<template>
  <div class="page routes-page">
    <PageHeader :title="screenTitle" :subtitle="screenSubtitle">
      <template v-if="pageMode === 'detail'">
        <button type="button" class="secondary-button" @click="backToList">← 路线列表</button>
        <button type="button" class="secondary-button" @click="openEditRoute(currentRoute)">编辑路线</button>
        <PrimaryButton label="新建路线" :icon="plusIcon" @click="openCreate" />
      </template>
      <PrimaryButton v-else label="新建路线" :icon="plusIcon" @click="openCreate" />
    </PageHeader>

    <!-- 01 路线总览列表 -->
    <template v-if="pageMode === 'list'">
      <div v-if="loading" class="dark-state-panel" aria-live="polite">
        <div class="state-spinner" />
        <span>正在加载升级路线…</span>
      </div>
      <div v-else-if="error" class="dark-state-panel">
        <strong>暂时无法加载路线</strong>
        <p>{{ error }}</p>
        <button type="button" class="dark-ghost-pill" @click="loadRoutes">重新加载</button>
      </div>
      <div v-else-if="routes.length === 0" class="dark-state-panel">
        <div class="dark-empty-badge" aria-hidden="true">☍</div>
        <strong>暂无升级路线</strong>
        <p>选择第一件物品或心愿，开始追踪换代周期与净投入。</p>
        <PrimaryButton label="新建路线" :icon="plusIcon" @click="openCreate" />
      </div>
      <RouteOverviewGrid v-else :routes="routes" @open="openRoute" />
    </template>

    <!-- 02 / 03 路线详情（模块化独立分区） -->
    <template v-else>
      <div v-if="graphLoading" class="dark-state-panel" aria-live="polite">
        <div class="state-spinner" />
        <span>正在构建升级路线图与财务核算…</span>
      </div>
      <div v-else-if="graphError" class="dark-state-panel">
        <strong>暂时无法加载路线图</strong>
        <p>{{ graphError }}</p>
        <button type="button" class="dark-ghost-pill" @click="loadGraph">重新加载</button>
      </div>

      <template v-else-if="graph">
        <!-- 模块 1：独立 5 栏暗核财务遥测卡 -->
        <section class="finance-module" aria-label="路线真实收支汇总">
          <div class="fm-cell lead">
            <div class="fm-kicker">
              <span>实际净投入</span>
              <span class="fm-live-pill">实时核算</span>
            </div>
            <strong class="fm-value mono">{{ formatMoney(actualSummary.netInvestment) }}</strong>
            <small>{{ actualSummary.assetCount }} 件真实物品去重 · 不含心愿预算</small>
          </div>
          <div class="fm-cell">
            <div class="fm-kicker">累计总支出</div>
            <strong class="fm-value mono">{{ formatMoney(actualSummary.totalSpend) }}</strong>
            <small>主商品 {{ formatMoney(actualSummary.primarySpend) }} · 配件 {{ formatMoney(actualSummary.extraSpend) }}</small>
          </div>
          <div class="fm-cell income">
            <div class="fm-kicker">出售净收入 · 回血 {{ actualRecoveryRate }}%</div>
            <strong class="fm-value mono">{{ actualSummary.totalIncome > 0 ? '+' : '' }}{{ formatMoney(actualSummary.totalIncome) }}</strong>
            <div class="fm-bar"><i :style="{ width: `${actualRecoveryRate}%` }" /></div>
          </div>
          <div class="fm-cell">
            <div class="fm-kicker">日均持有成本</div>
            <strong class="fm-value mono">{{ formatMoney(actualSummary.dailyCost) }}<span class="fm-unit">/天</span></strong>
            <small>{{ routePeriodText(currentRoute) }}</small>
          </div>
          <div class="fm-cell plan-col">
            <div class="fm-kicker lime">心愿规划（独立口径）</div>
            <strong v-if="hasPlanSummary" class="fm-value mono plan-val">{{ formatMoney(planSummary?.plannedBudget) }}</strong>
            <strong v-else class="fm-value plan-empty">暂无心愿目标</strong>
            <small v-if="hasPlanSummary">
              预计回收 {{ formatMoney(planSummary?.expectedRecovery) }} · 实补 {{ formatMoney(planSummary?.expectedNetInvestment) }}
            </small>
            <small v-else>独立于真实支出，购入后自动并入</small>
          </div>
        </section>

        <!-- 模块 2：独立暗黑切换与筛选条（02 与 03 统一定位于两模块之间） -->
        <section class="mid-control-bar" aria-label="视图切换与筛选">
          <div class="mid-left">
            <div class="seg-dark" role="tablist">
              <button
                type="button"
                role="tab"
                :aria-selected="detailView === 'graph'"
                :class="{ active: detailView === 'graph' }"
                @click="detailView = 'graph'"
              >
                升级路线图
              </button>
              <button
                type="button"
                role="tab"
                :aria-selected="detailView === 'table'"
                :class="{ active: detailView === 'table' }"
                @click="detailView = 'table'"
              >
                路线明细表
              </button>
            </div>

            <el-select
              v-model="selectedRouteId"
              class="dark-filter-select route-switch-select"
              popper-class="route-dark-popper"
              @change="loadGraph"
            >
              <el-option v-for="route in routes" :key="route.id" :label="route.name" :value="route.id" />
            </el-select>

            <el-select
              v-model="nodeFilter"
              clearable
              class="dark-filter-select"
              popper-class="route-dark-popper"
              placeholder="状态：全部"
            >
              <el-option label="当前使用" value="使用中" />
              <el-option label="已出售" value="已出售" />
              <el-option label="心愿物品" value="WISHLIST" />
              <el-option label="数据异常" value="warning" />
            </el-select>

            <el-select
              v-model="relationFilter"
              clearable
              class="dark-filter-select"
              popper-class="route-dark-popper"
              placeholder="关系：全部"
            >
              <el-option label="前后代升级" value="SEQUENCE" />
              <el-option label="并行使用" value="PARALLEL" />
              <el-option label="备用／对比" value="ALTERNATIVE" />
            </el-select>

            <el-select
              v-model="generationFilter"
              clearable
              class="dark-filter-select"
              popper-class="route-dark-popper"
              placeholder="代际：全部"
            >
              <el-option
                v-for="gen in availableGenerations"
                :key="gen"
                :label="generationLabel(gen)"
                :value="gen"
              />
            </el-select>
          </div>

          <div class="mid-right">
            <span v-if="detailView === 'table'" class="mid-hint mono">共 {{ visibleNodes.length }} 条</span>
            <button v-if="detailView === 'table'" type="button" class="dark-mini-btn" @click="handleExportCsv">导出 CSV</button>
            <button type="button" class="dark-mini-btn danger" @click="openDeleteConfirm('route')">删除路线</button>
          </div>
        </section>

        <!-- 07 暗黑高对比精简告警条 -->
        <section v-if="graph.warnings?.length" class="dark-warning-strip" role="status">
          <div class="warn-copy">
            <strong>⚠ {{ graph.warnings.length }} 项数据待核对</strong>
            <span>{{ graph.warnings.join('；') }}</span>
          </div>
          <button type="button" class="warn-locate-btn" @click="locateFirstWarning">定位异常</button>
        </section>

        <!-- 模块 3A（02）：左右独立分离的暗核拓扑画布 + 暗核 HUD 检查器 -->
        <section v-if="detailView === 'graph'" class="p2-split-workspace">
          <RouteTopologyCanvas
            :nodes="visibleNodes"
            :all-nodes="graph.nodes"
            :links="graph.links"
            :selected-node-id="selectedNodeId"
            :main-asset-id="currentRoute?.mainAssetId"
            :is-filtered="hasActiveFilters"
            @select="selectNode"
            @add-first="openAddNode(undefined, 'AFTER')"
            @reset-filters="resetDetailFilters"
          />
          <RouteNodeInspector
            :node="selectedNode"
            :predecessors="selectedPredecessors"
            :peers="selectedPeers"
            :has-successor="Boolean(selectedNode && sequenceLinks(selectedNode.nodeId, 'AFTER').length)"
            :main-asset-id="currentRoute?.mainAssetId"
            @close="selectedNodeId = undefined"
            @preview-image="openImagePreview"
            @open-asset="openAssetDetail"
            @add-relative="openAddNode"
            @set-main-asset="setRouteMainAsset"
            @change-predecessor="openMoveNode"
            @edit-relation="openRelationEdit"
            @edit="openEditNode"
            @sell="openSell"
            @remove="node => openDeleteConfirm('node', node)"
          />
        </section>

        <!-- 模块 3B（03）：白底高对比路线明细表 -->
        <RouteDetailTable
          v-else
          :nodes="visibleNodes"
          :all-nodes="graph.nodes"
          :links="graph.links"
          :selected-node-id="selectedNodeId"
          :main-asset-id="currentRoute?.mainAssetId"
          @select-row="handleTableRowSelect"
        />
      </template>
    </template>

    <!-- 04 新建升级路线三步向导（方案 B 暗黑顶栏抽屉） -->
    <el-drawer
      v-model="createDrawer"
      :show-close="false"
      size="min(580px, calc(100vw - 24px))"
      class="route-dark-drawer"
      destroy-on-close
      @closed="resetCreate"
    >
      <template #header>
        <div class="dark-drawer-header">
          <div>
            <h3>{{ createStepTitle }}</h3>
            <p>三步原子创建 · 自动生成首代节点与时间范围</p>
          </div>
          <button type="button" class="dark-close-btn" aria-label="关闭" @click="createDrawer = false">×</button>
        </div>
      </template>

      <div class="drawer-stack">
        <div class="wizard-step-bar">
          <button
            v-for="(label, idx) in ['01 路线信息', '02 首件物品', '03 确认创建']"
            :key="label"
            type="button"
            class="wizard-step-btn"
            :class="{ active: createStep === idx, done: createStep > idx }"
            @click="idx < createStep ? (createStep = idx) : undefined"
          >
            {{ label }}
          </button>
        </div>

        <section v-if="createStep === 0" class="dl-modal-card">
          <el-form label-position="top" class="dl-form">
            <el-form-item label="路线名称" required>
              <el-input v-model="createForm.name" placeholder="例如：主力手机升级路线" maxlength="200" show-word-limit />
            </el-form-item>
            <el-form-item label="路线状态">
              <el-select v-model="createForm.status">
                <el-option label="进行中" value="ACTIVE" />
                <el-option label="已完成" value="COMPLETED" />
                <el-option label="已归档" value="ARCHIVED" />
              </el-select>
            </el-form-item>
            <el-form-item label="路线说明">
              <el-input v-model="createForm.remark" type="textarea" :rows="4" maxlength="2000" show-word-limit placeholder="简述这条设备线的迭代目标" />
            </el-form-item>
          </el-form>
        </section>

        <section v-else-if="createStep === 1" class="drawer-stack">
          <div class="picker-tools">
            <label class="picker-search">
              <img :src="searchIcon" alt="" />
              <input v-model.trim="assetKeyword" placeholder="搜索物品名称、品牌或分类…" />
            </label>
            <button type="button" class="secondary-button compact-btn" @click="openFirstAssetCreator">＋ 新建物品</button>
          </div>

          <div class="source-switch">
            <button type="button" :class="{ active: createSource === 'ASSET' }" @click="createSource = 'ASSET'">已有物品</button>
            <button type="button" :class="{ active: createSource === 'WISHLIST' }" @click="createSource = 'WISHLIST'">心愿单待购</button>
          </div>

          <div v-if="createSource === 'ASSET'" class="pick-list">
            <button
              v-for="asset in filteredAssets"
              :key="asset.id"
              type="button"
              class="pick-item"
              :class="{ selected: createForm.firstAssetId === asset.id }"
              @click="createForm.firstAssetId = asset.id; createForm.firstWishlistId = undefined"
            >
              <div class="pick-thumb">
                <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" :alt="asset.name" />
                <span v-else>{{ asset.name.slice(0, 2) }}</span>
              </div>
              <div class="pick-copy">
                <strong>{{ asset.name }}</strong>
                <small>{{ asset.brandName || asset.categoryPath || '未分类' }} · {{ formatFullDate(asset.primaryPurchaseDate || asset.purchaseDate) }}</small>
              </div>
              <b class="mono">{{ formatMoney(asset.primaryPrice || asset.totalInvest) }}</b>
            </button>
            <div v-if="!filteredAssets.length" class="pick-empty">没有找到匹配物品，试试更换关键词或点击“新建物品”。</div>
          </div>

          <div v-else class="pick-list">
            <button
              v-for="wish in filteredWishlists"
              :key="wish.id"
              type="button"
              class="pick-item"
              :class="{ selected: createForm.firstWishlistId === wish.id }"
              @click="createForm.firstWishlistId = wish.id; createForm.firstAssetId = undefined"
            >
              <div class="pick-thumb wish">
                <img v-if="wish.imageUrl" :src="wish.imageUrl" :alt="wish.name" />
                <span v-else>心愿</span>
              </div>
              <div class="pick-copy">
                <strong>{{ wish.name }}</strong>
                <small>{{ wish.brandName || '心愿物品' }} · {{ wish.status }}</small>
              </div>
              <b class="mono">{{ formatMoney(wish.currentPrice || wish.expectedPrice) }}</b>
            </button>
            <div v-if="!filteredWishlists.length" class="pick-empty">暂无可选心愿单物品。</div>
          </div>
        </section>

        <section v-else class="dark-confirm-card">
          <div class="confirm-top">
            <span class="fm-live-pill">ATOMIC CREATE</span>
            <span class="mono">GEN_01 READY</span>
          </div>
          <h4>{{ createForm.name || '未命名路线' }}</h4>
          <p>{{ createForm.remark || '暂无路线说明' }}</p>
          <div class="confirm-rows">
            <div><span>首件关联物品</span><b class="lime">{{ creationFirstNodeLabel }}</b></div>
            <p v-if="createForm.firstAssetId">若首件物品已有明确的上代，创建时会一并加入路线。</p>
            <div><span>路线状态</span><b>{{ routeStatusLabel(createForm.status) }}</b></div>
            <div><span>时间跨度</span><b>按真实物品购买日期自动生成</b></div>
          </div>
        </section>
      </div>

      <template #footer>
        <button v-if="createStep > 0" type="button" class="dl-btn-cancel" @click="createStep--">上一步</button>
        <button type="button" class="dl-btn-cancel" @click="createDrawer = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="nextCreate">
          {{ saving ? '创建中…' : createStep === 2 ? '确认并进入路线图' : '下一步 →' }}
        </button>
      </template>
    </el-drawer>

    <!-- 05 挂载关联物品抽屉（图 3 混搭：暗黑顶栏 + A浅绿锚点卡 + B方向胶囊 + A物品选择 + B暗黑测算HUD） -->
    <el-drawer
      v-model="nodeDrawer"
      :show-close="false"
      size="min(580px, calc(100vw - 24px))"
      class="route-dark-drawer"
      destroy-on-close
      @closed="resetNodeForm"
    >
      <template #header>
        <div class="dark-drawer-header">
          <div>
            <h3>{{ nodeAnchor ? addActionLabel(nodeAnchor.nodeId, nodePosition) : '添加第一件物品' }}</h3>
          </div>
          <button type="button" class="dark-close-btn" aria-label="关闭" @click="nodeDrawer = false">×</button>
        </div>
      </template>

      <div class="drawer-stack">
        <!-- 方案 A 浅绿锚点参考卡片 -->
        <div v-if="nodeAnchor" class="anchor-banner">
          <div class="pick-thumb">
            <img :src="nodeAnchor.coverImageUrl || fallbackCoverSvg(nodeGeneration(nodeAnchor), false)" :alt="nodeName(nodeAnchor)" />
          </div>
          <div class="anchor-copy">
            <span>锚点参考节点 · {{ generationCode(nodeGeneration(nodeAnchor)) }}</span>
            <strong>{{ nodeName(nodeAnchor) }} · {{ formatMoney(nodePrimaryAmount(nodeAnchor)) }}</strong>
          </div>
        </div>

        <!-- 方案 B 三方向胶囊按钮 -->
        <div v-if="nodeAnchor" class="pos-pills-row">
          <button type="button" :class="{ active: nodePosition === 'BEFORE' }" @click="setAddPosition('BEFORE')">{{ addActionLabel(nodeAnchor.nodeId, 'BEFORE') }}</button>
          <button type="button" :class="{ active: nodePosition === 'ALTERNATIVE' }" @click="setAddPosition('ALTERNATIVE')">添加同级</button>
          <button type="button" :class="{ active: nodePosition === 'AFTER' }" @click="setAddPosition('AFTER')">{{ addActionLabel(nodeAnchor.nodeId, 'AFTER') }}</button>
        </div>

        <!-- 方案 A 来源切换 + 搜索 + 物品列表 -->
        <div class="dl-modal-card picker-card">
          <div class="source-switch">
            <button type="button" :class="{ active: nodeForm.nodeType === 'ASSET' }" @click="setNodeSource('ASSET')">选择已有物品</button>
            <button type="button" :class="{ active: nodeForm.nodeType === 'WISHLIST' }" @click="setNodeSource('WISHLIST')">从心愿单选择</button>
          </div>

          <label class="picker-search compact">
            <img :src="searchIcon" alt="" />
            <input
              v-model.trim="nodeAssetKeyword"
              :placeholder="nodeForm.nodeType === 'ASSET' ? '搜索已有物品名称、品牌或分类…' : '搜索心愿单物品…'"
            />
          </label>

          <div v-if="nodeForm.nodeType === 'ASSET'" class="pick-list compact">
            <button
              v-for="asset in nodeAvailableAssets"
              :key="asset.id"
              type="button"
              class="pick-item"
              :class="{ selected: nodeForm.assetId === asset.id }"
              @click="nodeForm.assetId = asset.id; nodeForm.wishlistId = undefined"
            >
              <div class="pick-thumb">
                <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" :alt="asset.name" />
                <span v-else>{{ asset.name.slice(0, 2) }}</span>
              </div>
              <div class="pick-copy">
                <strong>{{ asset.name }}</strong>
                <small>{{ formatFullDate(asset.primaryPurchaseDate || asset.purchaseDate) }} · {{ asset.status }}</small>
              </div>
              <b class="mono">{{ formatMoney(asset.primaryPrice || asset.totalInvest) }}</b>
            </button>
            <div v-if="!nodeAvailableAssets.length" class="pick-empty">暂无可挂载的未重复物品。</div>
          </div>

          <div v-else class="pick-list compact">
            <button
              v-for="wish in filteredWishlists"
              :key="wish.id"
              type="button"
              class="pick-item"
              :class="{ selected: nodeForm.wishlistId === wish.id }"
              @click="nodeForm.wishlistId = wish.id; nodeForm.assetId = undefined"
            >
              <div class="pick-thumb wish">
                <img v-if="wish.imageUrl" :src="wish.imageUrl" :alt="wish.name" />
                <span v-else>心愿</span>
              </div>
              <div class="pick-copy">
                <strong>{{ wish.name }}</strong>
                <small>{{ wish.brandName || '心愿物品' }} · {{ wish.status }}</small>
              </div>
              <b class="mono">{{ formatMoney(wish.currentPrice || wish.expectedPrice) }}</b>
            </button>
            <div v-if="!filteredWishlists.length" class="pick-empty">暂无可挂载的心愿单物品。</div>
          </div>

          <el-form label-position="top" class="dl-form" style="margin-top: 8px">
            <el-form-item v-if="nodePosition === 'ALTERNATIVE'" label="同级角色">
              <el-radio-group v-model="nodeForm.relationType">
                <el-radio value="PARALLEL">并行设备</el-radio>
                <el-radio value="ALTERNATIVE">备用／对比</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item v-if="addInsertEdges.length > 1" label="选择要替换的升级关系" required>
              <el-select v-model="nodeForm.insertLinkId" placeholder="选择一条路线连接">
                <el-option v-for="link in addInsertEdges" :key="link.linkId" :value="link.linkId" :label="edgeLabel(link)" />
              </el-select>
            </el-form-item>
            <el-form-item label="节点说明（选填）" style="margin-bottom: 0">
              <el-input v-model="nodeForm.remark" type="textarea" :rows="2" placeholder="例如：影像升级、通勤双机备用" />
            </el-form-item>
          </el-form>
        </div>

        <div v-if="addInsertEdge" class="dl-modal-card path-preview">
          <strong>插入一代后</strong>
          <span>移除 {{ edgeLabel(addInsertEdge) }}</span>
          <span>新增 {{ nameForNode(addInsertEdge.fromNodeId) }} → {{ newNodeName }}</span>
          <span>新增 {{ newNodeName }} → {{ nameForNode(addInsertEdge.toNodeId) }}</span>
        </div>

        <!-- 方案 B 暗黑实时拓扑差值预览 HUD -->
        <div v-if="relationshipPreview" class="dark-preview-hud">
          <div class="hud-head">
            <span>{{ relationshipPreview.path }}</span>
          </div>
          <div class="hud-grid">
            <div class="hud-cell">
              <span>购买时间差</span>
              <strong class="mono">{{ relationshipPreview.days }}</strong>
            </div>
            <div class="hud-cell">
              <span>主商品价差</span>
              <strong class="mono">{{ relationshipPreview.price }}</strong>
            </div>
            <div class="hud-cell">
              <span>实际升级补款</span>
              <strong class="mono lime">{{ relationshipPreview.outflow }}</strong>
            </div>
          </div>
        </div>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="nodeDrawer = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="saveNode">
          {{ saving ? '保存中…' : '保存并刷新路线图' }}
        </button>
      </template>
    </el-drawer>

    <!-- 06 编辑路线抽屉（方案 A 表单 + 黑色标题栏） -->
    <el-drawer
      v-model="editRouteDrawer"
      :show-close="false"
      size="min(520px, calc(100vw - 24px))"
      class="route-dark-drawer"
      destroy-on-close
    >
      <template #header>
        <div class="dark-drawer-header">
          <div>
            <h3>编辑升级路线</h3>
            <p>调整名称、状态或当前主力物品</p>
          </div>
          <button type="button" class="dark-close-btn" aria-label="关闭" @click="editRouteDrawer = false">×</button>
        </div>
      </template>

      <div class="dl-modal-card">
        <el-form label-position="top" class="dl-form">
          <el-form-item label="路线名称" required>
            <el-input v-model="editRouteForm.name" maxlength="200" show-word-limit />
          </el-form-item>
          <div class="dialog-grid">
            <el-form-item label="路线状态">
              <el-select v-model="editRouteForm.status">
                <el-option label="进行中" value="ACTIVE" />
                <el-option label="已完成" value="COMPLETED" />
                <el-option label="已归档" value="ARCHIVED" />
              </el-select>
            </el-form-item>
            <el-form-item label="当前主物品">
              <el-select v-model="editRouteForm.mainAssetId" clearable placeholder="自动/未指定">
                <el-option
                  v-for="n in routeAssetNodes"
                  :key="n.assetId!"
                  :label="nodeName(n)"
                  :value="n.assetId!"
                />
              </el-select>
            </el-form-item>
          </div>
          <el-form-item label="路线说明">
            <el-input v-model="editRouteForm.remark" type="textarea" :rows="4" maxlength="2000" show-word-limit />
          </el-form-item>
        </el-form>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="editRouteDrawer = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="saveRouteEdit">
          {{ saving ? '保存中…' : '保存修改' }}
        </button>
      </template>
    </el-drawer>

    <!-- 06 编辑路线物品抽屉（方案 A 表单 + 黑色标题栏） -->
    <el-drawer
      v-model="editNodeDrawer"
      :show-close="false"
      size="min(520px, calc(100vw - 24px))"
      class="route-dark-drawer"
      destroy-on-close
    >
      <template #header>
        <div class="dark-drawer-header">
          <div>
            <h3>编辑路线物品</h3>
            <p>支持更换关联物品、自定义标签或切换同级主备</p>
          </div>
          <button type="button" class="dark-close-btn" aria-label="关闭" @click="editNodeDrawer = false">×</button>
        </div>
      </template>

      <div class="dl-modal-card">
        <el-form label-position="top" class="dl-form">
          <el-form-item label="关联物品" required>
            <el-select v-model="editNodeForm.assetId" filterable placeholder="搜索并重新选择物品">
              <el-option v-for="asset in assets" :key="asset.id" :label="asset.name" :value="asset.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="自定义显示标签">
            <el-input v-model="editNodeForm.label" placeholder="留空则默认显示物品名称" />
          </el-form-item>
          <el-form-item label="节点说明">
            <el-input v-model="editNodeForm.remark" type="textarea" :rows="4" />
          </el-form-item>
        </el-form>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="editNodeDrawer = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="saveNodeEdit">
          {{ saving ? '保存中…' : '保存节点' }}
        </button>
      </template>
    </el-drawer>

    <!-- 06 记录主商品出售弹窗（方案 A 结构 + 黑色标题栏 + 实时净收入试算） -->
    <el-dialog
      v-model="sellDialog"
      :show-close="false"
      width="min(560px, calc(100vw - 24px))"
      class="route-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="dark-dialog-header">
          <div>
            <h3>记录主商品出售</h3>
            <p>仅主商品交易计入路线回血与下代补款</p>
          </div>
          <div class="dialog-header-right">
            <span class="fm-live-pill">主商品口径</span>
            <button type="button" class="dark-close-btn" aria-label="关闭" @click="sellDialog = false">×</button>
          </div>
        </div>
      </template>

      <div class="drawer-stack">
        <div class="sale-context-note">
          出售对象：<b>{{ sellingNode ? nodeName(sellingNode) : '' }}</b>（主商品购入 {{ formatMoney(sellingNode ? nodePrimaryAmount(sellingNode) : 0) }}）· 配件出售不在此处记录。
        </div>

        <div class="dl-modal-card">
          <el-form label-position="top" class="dialog-form">
            <div class="dialog-grid">
              <el-form-item label="出售日期" required>
                <el-date-picker v-model="sellForm.saleDate" type="date" value-format="YYYY-MM-DD" />
              </el-form-item>
              <el-form-item label="成交金额" required>
                <el-input-number v-model="sellForm.salePrice" :min="0" :precision="2" :controls="false" />
              </el-form-item>
              <el-form-item label="平台手续费">
                <el-input-number v-model="sellForm.fee" :min="0" :precision="2" :controls="false" />
              </el-form-item>
              <el-form-item label="运费及其他成本">
                <el-input-number v-model="sellForm.shippingCost" :min="0" :precision="2" :controls="false" />
              </el-form-item>
            </div>
            <el-form-item label="备注">
              <el-input v-model="sellForm.notes" type="textarea" :rows="2" placeholder="可选，如闲鱼同城面交" />
            </el-form-item>
          </el-form>
        </div>

        <div class="dark-preview-hud">
          <div class="hud-grid two-col">
            <div class="hud-cell">
              <span>本次出售净收入</span>
              <strong class="mono lime">{{ formatMoney(liveSaleNetIncome) }}</strong>
            </div>
            <div class="hud-cell">
              <span>单机回血比例</span>
              <strong class="mono">{{ liveSaleRecoveryRate }}%</strong>
            </div>
          </div>
        </div>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="sellDialog = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving" @click="saveSale">
          {{ saving ? '保存中…' : '保存出售记录' }}
        </button>
      </template>
    </el-dialog>

    <el-dialog v-model="moveDialog.open" title="更换前代" width="min(540px, calc(100vw - 24px))" destroy-on-close>
      <el-form label-position="top" class="dl-form">
        <el-form-item v-if="moveOldEdges.length > 1" label="要替换的前代关系" required>
          <el-select v-model="moveDialog.predecessorLinkId" placeholder="选择一条升级关系">
            <el-option v-for="link in moveOldEdges" :key="link.linkId" :value="link.linkId" :label="edgeLabel(link)" />
          </el-select>
        </el-form-item>
        <el-form-item label="新的前代设备" required>
          <el-select v-model="moveDialog.targetId" filterable placeholder="在当前路线内选择设备" no-data-text="路线中没有可更换的前代" @change="resetMoveInsertion">
            <el-option v-for="node in moveCandidates" :key="node.nodeId" :value="node.nodeId" :label="`${nodeName(node)} · ${generationLabel(nodeGeneration(node))}`" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="moveTargetEdges.length" label="所选设备已有下一代">
          <el-checkbox v-model="moveDialog.insert" :disabled="moveTails.length !== 1">插入一代</el-checkbox>
          <div v-if="moveTails.length !== 1">当前设备列存在多个后续端点，无法唯一确定插入后的连接。</div>
        </el-form-item>
        <el-form-item v-if="moveDialog.insert && moveTargetEdges.length > 1" label="要插入的升级关系" required>
          <el-select v-model="moveDialog.successorLinkId" placeholder="选择一条升级关系">
            <el-option v-for="link in moveTargetEdges" :key="link.linkId" :value="link.linkId" :label="edgeLabel(link)" />
          </el-select>
        </el-form-item>
      </el-form>
      <div v-if="moveDialog.node" class="dl-modal-card path-preview">
        <strong>连接预览</strong>
        <span v-if="moveOldEdge">移除 {{ edgeLabel(moveOldEdge) }}</span>
        <span v-if="moveInsertEdge">移除 {{ edgeLabel(moveInsertEdge) }}</span>
        <span v-if="moveDialog.targetId">新增 {{ nameForNode(moveDialog.targetId) }} → {{ nodeName(moveDialog.node) }}</span>
        <span v-if="moveInsertEdge && moveTails[0]">新增 {{ nameForNode(moveTails[0]) }} → {{ nameForNode(moveInsertEdge.toNodeId) }}</span>
        <span v-if="moveSuffix.size > 1">随同调整的后续设备 · {{ [...moveSuffix].slice(1).map(nameForNode).join('、') }}</span>
      </div>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="moveDialog.open = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving || !canSaveMove" @click="saveMove">确认更换</button>
      </template>
    </el-dialog>

    <el-dialog v-model="relationDialog.open" title="修改同级关系" width="min(450px, calc(100vw - 24px))" destroy-on-close>
      <p>与 {{ relationDialog.name }} 的同级关系</p>
      <el-radio-group v-model="relationDialog.type">
        <el-radio value="PARALLEL">并行使用</el-radio>
        <el-radio value="ALTERNATIVE">备用／对比</el-radio>
      </el-radio-group>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="relationDialog.open = false">取消</button>
        <button type="button" class="dl-btn-save" :disabled="saving || relationDialog.type === relationDialog.link?.relationType" @click="saveRelation">保存关系</button>
      </template>
    </el-dialog>

    <!-- 07 暗黑精简安全删除确认弹窗 -->
    <el-dialog
      v-model="deleteDialog.open"
      :show-close="false"
      width="min(460px, calc(100vw - 24px))"
      class="route-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="dark-dialog-header">
          <div>
            <h3>{{ deleteDialog.mode === 'route' ? '删除升级路线' : '移除路线节点' }}</h3>
          </div>
          <div class="dialog-header-right">
            <span class="danger-pill">二次确认</span>
            <button type="button" class="dark-close-btn" aria-label="关闭" @click="deleteDialog.open = false">×</button>
          </div>
        </div>
      </template>

      <div class="delete-body">
        <strong>
          {{
            deleteDialog.mode === 'route'
              ? `确认删除「${currentRoute?.name || '当前路线'}」？`
              : `确认将「${deleteDialog.node ? nodeName(deleteDialog.node) : ''}」移出路线？`
          }}
        </strong>
        <ul>
          <li v-if="deleteDialog.mode === 'route'">移除路线内全部 {{ graph?.nodes.length || 0 }} 个节点与拓扑连线。</li>
          <li v-for="link in deleteEdges" :key="link.linkId">移除 {{ connectionLabel(link) }}</li>
          <li>账本中的物品和交易记录会保留。</li>
        </ul>
        <div v-if="deleteBridge" class="path-preview">
          <el-radio-group v-model="deleteDialog.reconnect">
            <el-radio :value="false">保留两段独立记录</el-radio>
            <el-radio :value="true">连接前后两代</el-radio>
          </el-radio-group>
          <span v-if="deleteDialog.reconnect">新增 {{ edgeLabel(deleteBridge) }}</span>
        </div>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="deleteDialog.open = false">取消</button>
        <button type="button" class="dl-btn-danger" :disabled="saving" @click="executeDelete">
          {{ saving ? '处理中…' : deleteDialog.mode === 'route' ? '确认删除' : '确认移除' }}
        </button>
      </template>
    </el-dialog>

    <!-- 图片放大预览弹窗（暗黑顶栏） -->
    <el-dialog
      v-model="previewOpen"
      :show-close="false"
      width="min(760px, calc(100vw - 32px))"
      class="route-dark-dialog"
    >
      <template #header>
        <div class="dark-dialog-header">
          <h3>物品图片预览</h3>
          <button type="button" class="dark-close-btn" aria-label="关闭" @click="previewOpen = false">×</button>
        </div>
      </template>
      <img v-if="previewImage" class="image-preview" :src="previewImage" alt="物品放大预览" />
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  createRoute,
  createRouteNode,
  deleteRoute,
  deleteRouteNode,
  fetchRouteGraph,
  fetchRoutes,
  updateRoute,
  updateRouteLinkRelation,
  updateRouteNode,
  updateRouteNodePredecessor,
  type NodePayload,
  type RoutePayload
} from '@/api/upgrade'
import { fetchAsset, fetchAssets, sellAsset, type SellPayload } from '@/api/assets'
import { fetchWishlist } from '@/api/wishlist'
import type {
  AssetSummary,
  UpgradeActualSummary,
  UpgradeGraphLink,
  UpgradeGraphNode,
  UpgradeHorizontalRelation,
  UpgradeNodeType,
  UpgradeRelationType,
  UpgradeRouteGraph,
  UpgradeRouteItem,
  UpgradeRouteStatus,
  WishlistItem
} from '@/types'
import { useWorkspaceStore } from '@/stores/workspace'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import RouteOverviewGrid from '@/components/upgrade/RouteOverviewGrid.vue'
import RouteTopologyCanvas from '@/components/upgrade/RouteTopologyCanvas.vue'
import RouteNodeInspector from '@/components/upgrade/RouteNodeInspector.vue'
import RouteDetailTable from '@/components/upgrade/RouteDetailTable.vue'
import plusIcon from '@/assets/icons/plus.svg'
import searchIcon from '@/assets/icons/search.svg'
import {
  calcRecoveryRate,
  daysBetweenDates,
  exportRouteTableCsv,
  fallbackCoverSvg,
  formatDuration,
  formatFullDate,
  formatMoney,
  formatSignedMoney,
  generationCode,
  generationLabel,
  isPlannedNode,
  nodeGeneration,
  nodeName,
  nodePrimaryAmount,
  nodeStatusLabel,
  relationTypeOf,
  routeActual,
  routePeriodText,
  routeStatusLabel,
  type NodePosition
} from '@/utils/upgradeRoute'

const routes = ref<UpgradeRouteItem[]>([])
const assets = ref<AssetSummary[]>([])
const wishlists = ref<WishlistItem[]>([])
const router = useRouter()
const route = useRoute()
const workspace = useWorkspaceStore()
const graph = ref<UpgradeRouteGraph>()
const selectedRouteId = ref<number>()
const selectedNodeId = ref<number>()
const loading = ref(true)
const graphLoading = ref(false)
const saving = ref(false)
const error = ref('')
const graphError = ref('')
const pageMode = ref<'list' | 'detail'>('list')
const detailView = ref<'graph' | 'table'>('graph')

const nodeFilter = ref('')
const relationFilter = ref<UpgradeRelationType | ''>('')
const generationFilter = ref<number>()

const createDrawer = ref(false)
const createStep = ref(0)
const createSource = ref<'ASSET' | 'WISHLIST'>('ASSET')
const assetKeyword = ref('')

const nodeDrawer = ref(false)
const nodeAnchor = ref<UpgradeGraphNode>()
const nodePosition = ref<NodePosition>('AFTER')
const nodeAssetKeyword = ref('')
const newAssetSaleIncome = ref<number>()

const editRouteDrawer = ref(false)
const editNodeDrawer = ref(false)
const editingRouteId = ref<number>()
const editingNodeId = ref<number>()

const sellDialog = ref(false)
const sellingNode = ref<UpgradeGraphNode>()
const previewOpen = ref(false)
const previewImage = ref('')

const deleteDialog = reactive<{ open: boolean; mode: 'route' | 'node'; node?: UpgradeGraphNode; reconnect: boolean }>({
  open: false,
  mode: 'route',
  reconnect: false
})
const moveDialog = reactive<{
  open: boolean; node?: UpgradeGraphNode; targetId?: number; predecessorLinkId?: number; insert: boolean; successorLinkId?: number
}>({ open: false, insert: false })
const relationDialog = reactive<{ open: boolean; link?: UpgradeGraphLink; name: string; type: UpgradeHorizontalRelation }>({
  open: false, name: '', type: 'PARALLEL'
})

const createForm = reactive({
  name: '',
  remark: '',
  status: 'ACTIVE' as UpgradeRouteStatus,
  firstAssetId: undefined as number | undefined,
  firstWishlistId: undefined as number | undefined
})
const nodeForm = reactive<NodePayload>({
  nodeType: 'ASSET',
  assetId: undefined,
  wishlistId: undefined,
  remark: '',
  relationType: 'PARALLEL'
})
const editRouteForm = reactive<RoutePayload>({
  name: '',
  remark: '',
  routeType: 'ACTUAL',
  status: 'ACTIVE',
  mainAssetId: undefined
})
const editNodeForm = reactive({
  assetId: undefined as number | undefined,
  label: '',
  remark: ''
})
const sellForm = reactive({
  saleDate: new Date().toISOString().slice(0, 10),
  salePrice: 0,
  fee: 0,
  shippingCost: 0,
  notes: ''
})

const currentRoute = computed(() => routes.value.find(route => route.id === selectedRouteId.value))
const screenTitle = computed(() => (pageMode.value === 'list' ? '升级路线' : currentRoute.value?.name || '升级路线'))
const screenSubtitle = computed(() =>
  pageMode.value === 'list'
    ? '以真实物品为核心，追踪每一次设备换代周期、出售回血与净投入脉络。'
    : '最新代位于上方，每列记录设备的历次升级。同级设备向右展开，心愿预算独立核算。'
)
const selectedNode = computed(() => graph.value?.nodes.find(node => node.nodeId === selectedNodeId.value))
const selectedPredecessors = computed(() => selectedNode.value
  ? sequenceLinks(selectedNode.value.nodeId, 'BEFORE').map(link => ({ link, name: nameForNode(link.fromNodeId) }))
  : [])
const selectedPeers = computed(() => selectedNode.value
  ? incidentLinks(selectedNode.value.nodeId)
    .filter(link => relationTypeOf(link) !== 'SEQUENCE')
    .map(link => ({ link, name: nameForNode(link.fromNodeId === selectedNodeId.value ? link.toNodeId : link.fromNodeId) }))
  : [])
const actualSummary = computed<UpgradeActualSummary>(
  () =>
    graph.value?.actualSummary ||
    routeActual(currentRoute.value) || {
      assetCount: graph.value?.nodes.filter(node => !isPlannedNode(node)).length || 0,
      totalSpend: 0,
      primarySpend: 0,
      extraSpend: 0,
      totalIncome: 0,
      netInvestment: 0,
      dailyCost: 0
    }
)
const actualRecoveryRate = computed(() => calcRecoveryRate(actualSummary.value.totalSpend, actualSummary.value.totalIncome))
const planSummary = computed(() => graph.value?.planSummary || currentRoute.value?.planSummary)
const hasPlanSummary = computed(() => Boolean(planSummary.value && Number(planSummary.value.plannedBudget || 0) > 0))

const availableGenerations = computed(() => {
  const gens = new Set((graph.value?.nodes || []).map(nodeGeneration))
  return Array.from(gens).sort((a, b) => b - a)
})

const hasActiveFilters = computed(() => Boolean(nodeFilter.value || relationFilter.value || generationFilter.value))

const visibleNodes = computed(() =>
  (graph.value?.nodes || []).filter(node => {
    const statusMatched =
      !nodeFilter.value ||
      (nodeFilter.value === 'warning'
        ? Boolean(node.dataWarnings?.length)
        : nodeFilter.value === 'WISHLIST'
          ? isPlannedNode(node)
          : nodeStatusLabel(node) === nodeFilter.value)
    const generationMatched = !generationFilter.value || nodeGeneration(node) === generationFilter.value
    const relationMatched = !relationFilter.value || incidentLinks(node.nodeId).some(link => relationTypeOf(link) === relationFilter.value)
    return statusMatched && generationMatched && relationMatched
  })
)

const routeAssetNodes = computed(() => (graph.value?.nodes || []).filter(n => Boolean(n.assetId)))
const filteredAssets = computed(() => filterAssets(assetKeyword.value, false))
const nodeAvailableAssets = computed(() => filterAssets(nodeAssetKeyword.value, true))
const filteredWishlists = computed(() => filterWishlists(nodeDrawer.value ? nodeAssetKeyword.value : assetKeyword.value))

const selectedNewAsset = computed(() => assets.value.find(asset => asset.id === nodeForm.assetId))
const selectedNewWish = computed(() => wishlists.value.find(w => w.id === nodeForm.wishlistId))
const newNodeName = computed(() =>
  (nodeForm.nodeType === 'ASSET' ? selectedNewAsset.value?.name : selectedNewWish.value?.name) || '待添加物品'
)
const addInsertEdges = computed(() => nodeAnchor.value ? sequenceLinks(nodeAnchor.value.nodeId, nodePosition.value) : [])
const addInsertEdge = computed(() => selectedEdge(addInsertEdges.value, nodeForm.insertLinkId))
const moveOldEdges = computed(() => moveDialog.node ? sequenceLinks(moveDialog.node.nodeId, 'BEFORE') : [])
const moveOldEdge = computed(() => selectedEdge(moveOldEdges.value, moveDialog.predecessorLinkId))
const moveTargetEdges = computed(() => moveDialog.targetId === undefined ? [] : sequenceLinks(moveDialog.targetId, 'AFTER'))
const moveInsertEdge = computed(() => moveDialog.insert ? selectedEdge(moveTargetEdges.value, moveDialog.successorLinkId) : undefined)
const moveSuffix = computed(() => moveDialog.node ? downstreamNodeIds(moveDialog.node, true) : new Set<number>())
const moveTails = computed(() => [...moveSuffix.value].filter(id =>
  !sequenceLinks(id, 'AFTER').some(link => moveSuffix.value.has(link.toNodeId))
))
const moveCandidates = computed(() => {
  if (!moveDialog.node) return []
  const excluded = downstreamNodeIds(moveDialog.node)
  moveOldEdges.value.forEach(link => excluded.add(link.fromNodeId))
  return (graph.value?.nodes || []).filter(node => !excluded.has(node.nodeId))
})
const canSaveMove = computed(() => moveCandidates.value.some(node => node.nodeId === moveDialog.targetId) &&
  (!moveOldEdges.value.length || Boolean(moveOldEdge.value)) &&
  (!moveTargetEdges.value.length || (moveTails.value.length === 1 && Boolean(moveInsertEdge.value))))
const deleteEdges = computed(() => deleteDialog.node ? incidentLinks(deleteDialog.node.nodeId) : [])
const deleteBridge = computed(() => {
  if (!deleteDialog.node) return undefined
  const incoming = sequenceLinks(deleteDialog.node.nodeId, 'BEFORE')
  const outgoing = sequenceLinks(deleteDialog.node.nodeId, 'AFTER')
  if (incoming.length !== 1 || outgoing.length !== 1) return undefined
  const { fromNodeId } = incoming[0]
  const { toNodeId } = outgoing[0]
  if (sequenceLinks(fromNodeId, 'AFTER').some(link => link.toNodeId === toNodeId)) return undefined
  return { fromNodeId, toNodeId }
})

const creationFirstNodeLabel = computed(
  () =>
    assets.value.find(asset => asset.id === createForm.firstAssetId)?.name ||
    wishlists.value.find(wish => wish.id === createForm.firstWishlistId)?.name ||
    '未选择物品'
)
const createStepTitle = computed(() => ['新建升级路线', '选择首件物品', '确认创建路线'][createStep.value])

const relationshipPreview = computed(() => {
  const anchor = nodeAnchor.value
  if (!anchor || nodePosition.value === 'ALTERNATIVE') return undefined
  const before = nodePosition.value === 'BEFORE'
  const path = before ? `${newNodeName.value} → ${nodeName(anchor)}` : `${nodeName(anchor)} → ${newNodeName.value}`
  const asset = selectedNewAsset.value
  if (nodeForm.nodeType === 'WISHLIST' || isPlannedNode(anchor)) {
    return { path, days: '购入后计算', price: '购入后计算', outflow: '购入后计算' }
  }
  if (!asset) return { path, days: '待选择物品', price: '待选择物品', outflow: '待选择物品' }
  const assetDate = asset.primaryPurchaseDate || asset.purchaseDate
  const fromDate = before ? assetDate : anchor.purchaseDate
  const toDate = before ? anchor.purchaseDate : assetDate
  const assetPrice = asset.primaryPrice ?? asset.totalInvest
  const anchorPrice = nodePrimaryAmount(anchor)
  const fromPrice = before ? assetPrice : anchorPrice
  const toPrice = before ? anchorPrice : assetPrice
  const days = fromDate && toDate
    ? toDate < fromDate ? '请核对购买日期' : formatDuration(daysBetweenDates(fromDate, toDate))
    : '购买日期待补'
  const price = fromPrice == null || toPrice == null ? '金额待补' : formatSignedMoney(toPrice - fromPrice)
  const saleIncome = before ? newAssetSaleIncome.value : anchor.mainSaleNetIncome
  const outflow = saleIncome == null ? '出售后计算' : toPrice == null ? '金额待补' : formatMoney(toPrice - saleIncome)
  return { path, days, price, outflow }
})

const liveSaleNetIncome = computed(() => {
  const net = Number(sellForm.salePrice || 0) - Number(sellForm.fee || 0) - Number(sellForm.shippingCost || 0)
  return Math.max(0, net)
})
const liveSaleRecoveryRate = computed(() => {
  const base = sellingNode.value ? Number(nodePrimaryAmount(sellingNode.value) || 0) : 0
  return calcRecoveryRate(base, liveSaleNetIncome.value)
})

function nameForNode(nodeId: number): string {
  const node = graph.value?.nodes.find(item => item.nodeId === nodeId)
  return node ? nodeName(node) : `节点 ${nodeId}`
}
function edgeLabel(link: Pick<UpgradeGraphLink, 'fromNodeId' | 'toNodeId'>): string {
  return `${nameForNode(link.fromNodeId)} → ${nameForNode(link.toNodeId)}`
}
function connectionLabel(link: UpgradeGraphLink): string {
  const type = relationTypeOf(link)
  if (type === 'SEQUENCE') return edgeLabel(link)
  const label = type === 'PARALLEL' ? '并行使用' : '备用／对比'
  return `${nameForNode(link.fromNodeId)} — ${nameForNode(link.toNodeId)}（${label}）`
}
function incidentLinks(nodeId: number): UpgradeGraphLink[] {
  return (graph.value?.links || []).filter(link => link.fromNodeId === nodeId || link.toNodeId === nodeId)
}
function sequenceLinks(nodeId: number, position: NodePosition): UpgradeGraphLink[] {
  if (position === 'ALTERNATIVE') return []
  return (graph.value?.links || []).filter(link =>
    relationTypeOf(link) === 'SEQUENCE' && (position === 'BEFORE' ? link.toNodeId : link.fromNodeId) === nodeId
  )
}
function selectedEdge(links: UpgradeGraphLink[], linkId?: number): UpgradeGraphLink | undefined {
  return links.length === 1 ? links[0] : links.find(link => link.linkId === linkId)
}
function downstreamNodeIds(start: UpgradeGraphNode, sameLaneOnly = false): Set<number> {
  const nodes = new Map(graph.value?.nodes.map(node => [node.nodeId, node]))
  const seen = new Set([start.nodeId])
  const pending = [start.nodeId]
  for (const id of pending) {
    for (const { toNodeId } of sequenceLinks(id, 'AFTER')) {
      if (seen.has(toNodeId) || (sameLaneOnly && nodes.get(toNodeId)?.laneId !== start.laneId)) continue
      seen.add(toNodeId)
      pending.push(toNodeId)
    }
  }
  return seen
}
function addActionLabel(nodeId: number, position: NodePosition): string {
  if (position === 'ALTERNATIVE') return '添加同级'
  if (sequenceLinks(nodeId, position).length) return position === 'BEFORE' ? '插入一代（前）' : '插入一代（后）'
  return position === 'BEFORE' ? '添加前代' : '添加下一代'
}
function filterAssets(keyword: string, excludeCurrent: boolean): AssetSummary[] {
  const used = new Set((graph.value?.nodes || []).map(node => node.assetId).filter((id): id is number => Boolean(id)))
  const needle = keyword.trim().toLowerCase()
  return assets.value
    .filter(
      asset =>
        (!excludeCurrent || !used.has(asset.id)) &&
        (!needle || `${asset.name} ${asset.brandName || ''} ${asset.categoryPath || ''}`.toLowerCase().includes(needle))
    )
    .slice(0, 24)
}
function filterWishlists(keyword: string): WishlistItem[] {
  const used = new Set((graph.value?.nodes || []).map(node => node.wishlistId).filter((id): id is number => Boolean(id)))
  const needle = keyword.trim().toLowerCase()
  return wishlists.value
    .filter(
      item =>
        item.status !== '已购买' &&
        !used.has(item.id) &&
        (!needle || `${item.name} ${item.brandName || ''} ${item.categoryName || ''}`.toLowerCase().includes(needle))
    )
    .slice(0, 24)
}

async function loadRoutes() {
  loading.value = true
  error.value = ''
  try {
    routes.value = await fetchRoutes()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}
async function loadAssets(keyword = '') {
  try {
    const res = await fetchAssets({ keyword })
    assets.value = Array.isArray(res) ? res : []
  } catch {
    assets.value = []
  }
}
async function loadWishlists() {
  try {
    const res = await fetchWishlist()
    wishlists.value = Array.isArray(res) ? res : []
  } catch {
    wishlists.value = []
  }
}
async function loadGraph() {
  if (!selectedRouteId.value) return
  graphLoading.value = true
  graphError.value = ''
  try {
    graph.value = await fetchRouteGraph(selectedRouteId.value)
    // 默认选中当前主物品或最新代首节点，让右侧 HUD 立刻有丰富遥测内容
    const mainId = currentRoute.value?.mainAssetId
    const mainNode = mainId ? graph.value.nodes.find(n => n.assetId === mainId) : undefined
    const latestNode = graph.value.nodes.slice().sort((a, b) => nodeGeneration(b) - nodeGeneration(a))[0]
    if (!graph.value.nodes.some(node => node.nodeId === selectedNodeId.value)) selectedNodeId.value = mainNode?.nodeId ?? latestNode?.nodeId
  } catch (e) {
    graphError.value = (e as Error).message
  } finally {
    graphLoading.value = false
  }
}

async function openRoute(id: number) {
  selectedNodeId.value = undefined
  selectedRouteId.value = id
  pageMode.value = 'detail'
  detailView.value = 'graph'
  resetDetailFilters()
  await loadGraph()
}
function backToList() {
  pageMode.value = 'list'
  selectedNodeId.value = undefined
}
function selectNode(id: number | undefined) {
  selectedNodeId.value = id
}
function handleTableRowSelect(node: UpgradeGraphNode) {
  selectedNodeId.value = node.nodeId
  detailView.value = 'graph'
}
function resetDetailFilters() {
  nodeFilter.value = ''
  relationFilter.value = ''
  generationFilter.value = undefined
}
function locateFirstWarning() {
  const warnNode = (graph.value?.nodes || []).find(n => n.dataWarnings?.length)
  if (warnNode) {
    resetDetailFilters()
    detailView.value = 'graph'
    selectedNodeId.value = warnNode.nodeId
  } else {
    nodeFilter.value = 'warning'
  }
}
function handleExportCsv() {
  if (!graph.value) return
  exportRouteTableCsv(currentRoute.value?.name || graph.value.routeName, visibleNodes.value, graph.value.links, graph.value.nodes)
}

function openCreate() {
  resetCreate()
  createDrawer.value = true
}
function resetCreate() {
  createStep.value = 0
  createSource.value = 'ASSET'
  assetKeyword.value = ''
  Object.assign(createForm, { name: '', remark: '', status: 'ACTIVE', firstAssetId: undefined, firstWishlistId: undefined })
}
async function nextCreate() {
  if (createStep.value === 0) {
    if (!createForm.name.trim()) return ElMessage.warning('请输入路线名称')
    createStep.value++
    return
  }
  if (createStep.value === 1) {
    if (!createForm.firstAssetId && !createForm.firstWishlistId) return ElMessage.warning('请选择第一件物品或心愿物品')
    createStep.value++
    return
  }
  const payload: RoutePayload = {
    name: createForm.name.trim(),
    remark: createForm.remark || undefined,
    routeType: 'ACTUAL',
    status: createForm.status,
    firstNode: createForm.firstWishlistId
      ? { nodeType: 'WISHLIST', wishlistId: createForm.firstWishlistId }
      : { nodeType: 'ASSET', assetId: createForm.firstAssetId }
  }
  saving.value = true
  try {
    const result = await createRoute(payload)
    const id = typeof result === 'number' ? result : result.routeId
    await loadRoutes()
    selectedRouteId.value = id
    graph.value = typeof result === 'number' ? undefined : result
    pageMode.value = 'detail'
    createDrawer.value = false
    if (!graph.value) await loadGraph()
    ElMessage.success('升级路线已创建')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openAddNode(anchor: UpgradeGraphNode | undefined, position: NodePosition) {
  if (!selectedRouteId.value) return
  resetNodeForm()
  nodeAnchor.value = anchor
  setAddPosition(position)
  nodeDrawer.value = true
}
function resetNodeForm() {
  nodeAssetKeyword.value = ''
  Object.assign(nodeForm, {
    nodeType: 'ASSET',
    assetId: undefined,
    wishlistId: undefined,
    remark: '',
    relationType: 'PARALLEL',
    insertLinkId: undefined
  })
}
function setAddPosition(position: NodePosition) {
  if (nodePosition.value !== position) nodeForm.insertLinkId = undefined
  nodePosition.value = position
}
function setNodeSource(type: UpgradeNodeType) {
  if (type === nodeForm.nodeType) return
  nodeForm.nodeType = type
  nodeForm.assetId = undefined
  nodeForm.wishlistId = undefined
}
async function saveNode() {
  if (!selectedRouteId.value) return
  if (nodeForm.nodeType === 'ASSET' && !nodeForm.assetId) return ElMessage.warning('请选择一件已有物品')
  if (nodeForm.nodeType === 'WISHLIST' && !nodeForm.wishlistId) return ElMessage.warning('请选择一件心愿物品')
  if (addInsertEdges.value.length && !addInsertEdge.value) return ElMessage.warning('请选择要插入的升级关系')
  const payload: NodePayload = {
    nodeType: nodeForm.nodeType,
    assetId: nodeForm.assetId,
    wishlistId: nodeForm.wishlistId,
    remark: nodeForm.remark,
    anchorNodeId: nodeAnchor.value?.nodeId,
    position: nodeAnchor.value ? nodePosition.value : 'AFTER',
    relationType: nodePosition.value === 'ALTERNATIVE' ? nodeForm.relationType : undefined,
    insertLinkId: addInsertEdge.value?.linkId
  }
  saving.value = true
  try {
    await createRouteNode(selectedRouteId.value, payload)
    nodeDrawer.value = false
    await loadRoutes()
    await loadGraph()
    ElMessage.success('物品已添加到路线')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openEditRoute(route?: UpgradeRouteItem) {
  const target = route || currentRoute.value
  if (!target) return
  editingRouteId.value = target.id
  Object.assign(editRouteForm, {
    name: target.name,
    remark: target.remark || '',
    routeType: 'ACTUAL',
    status: target.status || 'ACTIVE',
    mainAssetId: target.mainAssetId || undefined
  })
  editRouteDrawer.value = true
}
async function saveRouteEdit() {
  if (!editingRouteId.value || !editRouteForm.name.trim()) return ElMessage.warning('请输入路线名称')
  saving.value = true
  try {
    await updateRoute(editingRouteId.value, { ...editRouteForm, name: editRouteForm.name.trim() })
    editRouteDrawer.value = false
    await loadRoutes()
    await loadGraph()
    ElMessage.success('路线已更新')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openEditNode(node: UpgradeGraphNode) {
  editingNodeId.value = node.nodeId
  Object.assign(editNodeForm, {
    assetId: node.assetId,
    label: node.label || '',
    remark: node.remark || ''
  })
  editNodeDrawer.value = true
}
async function saveNodeEdit() {
  if (!selectedRouteId.value || !editingNodeId.value || !editNodeForm.assetId) return ElMessage.warning('请选择关联物品')
  saving.value = true
  try {
    await updateRouteNode(selectedRouteId.value, editingNodeId.value, {
      assetId: editNodeForm.assetId,
      nodeType: 'ASSET',
      label: editNodeForm.label.trim() || undefined,
      remark: editNodeForm.remark.trim() || undefined
    })
    editNodeDrawer.value = false
    await loadGraph()
    ElMessage.success('节点已更新')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openFirstAssetCreator() {
  workspace.openNewAsset()
  ElMessage.info('保存物品后会自动刷新此处列表，再选择它作为首件物品。')
}
function openAssetDetail(node: UpgradeGraphNode) {
  if (node.assetId) router.push(`/assets/${node.assetId}`)
}
function openImagePreview(imageUrl: string) {
  previewImage.value = imageUrl
  previewOpen.value = true
}

async function setRouteMainAsset(node: UpgradeGraphNode) {
  if (!selectedRouteId.value || !node.assetId || !currentRoute.value) return
  saving.value = true
  try {
    await updateRoute(selectedRouteId.value, {
      name: currentRoute.value.name,
      remark: currentRoute.value.remark || undefined,
      routeType: 'ACTUAL',
      status: currentRoute.value.status || 'ACTIVE',
      mainAssetId: node.assetId
    })
    await loadRoutes()
    await loadGraph()
    ElMessage.success('已设为当前主物品')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openMoveNode(node: UpgradeGraphNode) {
  Object.assign(moveDialog, { open: true, node, targetId: undefined, predecessorLinkId: undefined })
  resetMoveInsertion()
}
function resetMoveInsertion() {
  moveDialog.insert = false
  moveDialog.successorLinkId = undefined
}
async function saveMove() {
  if (!selectedRouteId.value || !moveDialog.node || moveDialog.targetId === undefined || !canSaveMove.value) return
  saving.value = true
  try {
    await updateRouteNodePredecessor(selectedRouteId.value, moveDialog.node.nodeId, {
      predecessorNodeId: moveDialog.targetId,
      predecessorLinkId: moveOldEdge.value?.linkId,
      insert: moveDialog.insert,
      successorLinkId: moveInsertEdge.value?.linkId
    })
    moveDialog.open = false
    await loadGraph()
    ElMessage.success('已更换前代')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openRelationEdit(link: UpgradeGraphLink, name: string) {
  Object.assign(relationDialog, { open: true, link, name, type: link.relationType === 'PARALLEL' ? 'PARALLEL' : 'ALTERNATIVE' })
}
async function saveRelation() {
  if (!selectedRouteId.value || !relationDialog.link) return
  saving.value = true
  try {
    await updateRouteLinkRelation(selectedRouteId.value, relationDialog.link.linkId, relationDialog.type)
    relationDialog.open = false
    await loadGraph()
    ElMessage.success('同级关系已更新')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openDeleteConfirm(mode: 'route' | 'node', node?: UpgradeGraphNode) {
  deleteDialog.mode = mode
  deleteDialog.node = node
  deleteDialog.reconnect = false
  deleteDialog.open = true
}

async function executeDelete() {
  if (!selectedRouteId.value) return
  saving.value = true
  try {
    if (deleteDialog.mode === 'route') {
      await deleteRoute(selectedRouteId.value)
      deleteDialog.open = false
      await loadRoutes()
      graph.value = undefined
      selectedRouteId.value = undefined
      selectedNodeId.value = undefined
      pageMode.value = 'list'
      ElMessage.success('路线已删除')
    } else if (deleteDialog.node) {
      await deleteRouteNode(selectedRouteId.value, deleteDialog.node.nodeId, deleteDialog.reconnect)
      deleteDialog.open = false
      selectedNodeId.value = undefined
      await loadRoutes()
      await loadGraph()
      ElMessage.success('节点已移出路线')
    }
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

function openSell(node: UpgradeGraphNode) {
  sellingNode.value = node
  Object.assign(sellForm, {
    saleDate: new Date().toISOString().slice(0, 10),
    salePrice: 0,
    fee: 0,
    shippingCost: 0,
    notes: ''
  })
  sellDialog.value = true
}

async function saveSale() {
  if (!sellingNode.value?.assetId) return
  if (sellForm.salePrice === undefined || sellForm.salePrice === null) return ElMessage.warning('请输入成交金额')
  const payload: SellPayload = {
    saleScope: 'ASSET',
    saleDate: sellForm.saleDate,
    salePrice: sellForm.salePrice,
    fee: sellForm.fee,
    shippingCost: sellForm.shippingCost,
    otherCost: 0,
    notes: sellForm.notes || undefined
  }
  saving.value = true
  try {
    await sellAsset(sellingNode.value.assetId, payload)
    sellDialog.value = false
    await loadRoutes()
    await loadGraph()
    ElMessage.success('出售记录已保存，路线核算已更新')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

let searchTimer: ReturnType<typeof setTimeout> | undefined
watch([assetKeyword, nodeAssetKeyword], ([assetVal, nodeVal]) => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => loadAssets(nodeDrawer.value ? nodeVal : assetVal), 180)
})
watch(
  () => nodeDrawer.value && nodePosition.value === 'BEFORE' ? nodeForm.assetId : undefined,
  async (assetId, _, onCleanup) => {
    newAssetSaleIncome.value = undefined
    if (!assetId) return
    let active = true
    onCleanup(() => { active = false })
    try {
      const asset = await fetchAsset(assetId)
      const sale = asset.sales
        .filter(record => record.saleScope === 'ASSET')
        .sort((a, b) => (b.saleDate || '9999-12-31').localeCompare(a.saleDate || '9999-12-31'))[0]
      if (active) newAssetSaleIncome.value = sale?.netIncome
    } catch {
      // The saved edge will use the authoritative ledger calculation.
    }
  }
)
watch(
  () => workspace.refreshKey,
  async () => {
    await Promise.all([loadAssets(assetKeyword.value), loadWishlists()])
  }
)

onMounted(async () => {
  await Promise.all([loadRoutes(), loadAssets(), loadWishlists()])
  const routeId = Number(route.query.routeId)
  if (routes.value.some(item => item.id === routeId)) {
    await openRoute(routeId)
    const assetId = Number(route.query.assetId)
    const node = graph.value?.nodes.find(item => item.assetId === assetId)
    if (node) selectNode(node.nodeId)
  }
})
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.page.routes-page {
  max-width: min(1760px, 100%);
}
.routes-page :deep(.page-header) {
  height: auto;
  min-height: 68px;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

/* 07 暗黑加载/空态/错误态 */
.dark-state-panel {
  min-height: 360px;
  padding: 48px 28px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  text-align: center;
}
.dark-state-panel strong { font-size: 18px; font-weight: 800; }
.dark-state-panel p,
.dark-state-panel span { margin: 0; max-width: 300px; font-size: 12.5px; color: #9ea598; line-height: 1.6; }
.dark-empty-badge {
  width: 64px;
  height: 64px;
  border-radius: 20px;
  background: rgba(183, 255, 60, .1);
  border: 1.5px dashed rgba(183, 255, 60, .65);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 24px;
}
.dark-ghost-pill {
  height: 38px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1c2019;
  color: #fff;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dark-ghost-pill:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 模块 1：独立 5 栏暗核财务遥测卡 */
.finance-module {
  display: grid;
  grid-template-columns: 1.35fr 1fr 1.15fr 1fr 1.15fr;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  overflow: hidden;
  margin-bottom: 14px;
  box-shadow: 0 10px 26px rgba(15, 16, 14, .1);
}
.fm-cell {
  padding: 18px 20px;
  border-right: 1px solid #242921;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 5px;
  min-width: 0;
}
.fm-cell:last-child { border-right: 0; background: #151b10; }
.fm-kicker {
  font-size: 11px;
  font-weight: 600;
  color: #959c8f;
  display: flex;
  align-items: center;
  gap: 6px;
}
.fm-kicker.lime { color: var(--dl-lime); }
.fm-live-pill {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 10px;
  font-weight: 800;
  white-space: nowrap;
}
.fm-value {
  font-size: 20px;
  font-weight: 800;
  line-height: 1.2;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fm-cell.lead .fm-value { font-size: 28px; color: var(--dl-lime); letter-spacing: -.02em; }
.fm-cell.income .fm-value { color: #5ce69d; }
.fm-value.plan-val { font-size: 18px; }
.fm-value.plan-empty { font-size: 15px; color: #b5bcb0; font-weight: 700; }
.fm-unit { font-size: 11px; color: #8c9386; font-weight: 600; margin-left: 2px; }
.fm-cell small { font-size: 10.5px; color: #8b9285; line-height: 1.4; }
.fm-cell.plan-col small { color: #b4cc89; }
.fm-bar {
  margin-top: 3px;
  height: 4px;
  border-radius: 999px;
  background: #262b22;
  overflow: hidden;
}
.fm-bar i { display: block; height: 100%; background: var(--dl-lime); border-radius: 999px; transition: width .3s ease; }

/* 模块 2：独立暗黑切换与筛选条（02 & 03 统一定位） */
.mid-control-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 8px 12px;
  margin-bottom: 14px;
  border-radius: 18px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
}
.mid-left { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.mid-right { display: flex; align-items: center; gap: 8px; }
.mid-hint { font-size: 11px; color: #9ea598; }

.seg-dark {
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  background: #1b1f18;
  border: 1px solid #2f352b;
  gap: 3px;
}
.seg-dark button {
  height: 30px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #a7aea1;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.seg-dark button.active { background: var(--dl-lime); color: var(--dl-black); }

.dark-filter-select { width: 118px; }
.dark-filter-select.route-switch-select { width: 168px; }
.dark-filter-select :deep(.el-select__wrapper) {
  min-height: 34px;
  border-radius: 999px;
  background: #1a1e17 !important;
  box-shadow: 0 0 0 1px #2e3429 inset !important;
  padding: 0 12px;
}
.dark-filter-select :deep(.el-select__placeholder),
.dark-filter-select :deep(.el-select__selected-item),
.dark-filter-select :deep(.el-select__caret) {
  color: #d6dcd2 !important;
  font-size: 12px;
  font-weight: 600;
}

.dark-mini-btn {
  height: 32px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #e2e6de;
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.dark-mini-btn:hover { border-color: var(--dl-lime); color: var(--dl-lime); }
.dark-mini-btn.danger { color: #f17777; border-color: rgba(217, 75, 75, .45); }
.dark-mini-btn.danger:hover { background: rgba(217, 75, 75, .14); border-color: #f17777; color: #ff9a9a; }

/* 07 暗黑精简告警条 */
.dark-warning-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 16px;
  margin-bottom: 14px;
  border-radius: 16px;
  background: var(--dl-black);
  border: 1px solid var(--dl-warning);
  color: #ffe2a8;
  font-size: 12px;
}
.warn-copy { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; min-width: 0; }
.warn-copy strong { color: #ffbe4d; flex: none; }
.warn-locate-btn {
  flex: none;
  height: 28px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 11px;
  font-weight: 800;
  cursor: pointer;
}

/* 模块 3A（02）：左右独立分离的纵向路线图 + 跟随滚动的暗核 HUD 检查器 */
.p2-split-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 18px;
  align-items: start;
}

/* 抽屉 & 弹窗内部布局 */
.drawer-stack { display: flex; flex-direction: column; gap: 14px; }

.wizard-step-bar {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.wizard-step-btn {
  height: 36px;
  border-radius: 999px;
  border: 1px solid #d9ddd4;
  background: #fff;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.wizard-step-btn.active { background: var(--dl-black); border-color: var(--dl-black); color: var(--dl-lime); }
.wizard-step-btn.done { background: #f2fed9; border-color: #b7e258; color: #365200; }

.picker-tools { display: flex; align-items: center; gap: 8px; }
.compact-btn { height: 38px; min-width: auto; padding: 0 14px; font-size: 12px; }
.picker-search {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 14px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dce0d6;
}
.picker-search.compact { height: 36px; margin-top: 10px; }
.picker-search img { width: 15px; height: 15px; opacity: .7; flex: none; }
.picker-search input { width: 100%; border: 0; outline: 0; background: transparent; font-size: 12.5px; color: var(--dl-text); }

.source-switch {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  padding: 4px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
}
.source-switch button {
  height: 32px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.source-switch button.active { background: var(--dl-black); color: #fff; }

.picker-card { display: flex; flex-direction: column; gap: 10px; }
.pick-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 380px;
  overflow-y: auto;
  padding: 2px;
}
.pick-list.compact { max-height: 230px; }
.pick-item {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 9px 12px;
  border-radius: 14px;
  border: 1.5px solid #e2e6dd;
  background: #fff;
  color: var(--dl-text);
  text-align: left;
  cursor: pointer;
  transition: border-color .14s, box-shadow .14s;
}
.pick-item:hover { border-color: #9ea695; }
.pick-item.selected {
  border-color: var(--dl-black);
  box-shadow: 0 0 0 3px var(--dl-lime);
  background: #fcfff5;
}
.pick-thumb {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  overflow: hidden;
  background: var(--dl-bg);
  border: 1px solid #e0e4db;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  font-size: 11px;
  font-weight: 700;
  color: var(--dl-text-secondary);
}
.pick-thumb.wish { background: #f4ffdf; border-color: #c6e588; color: #466510; }
.pick-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pick-copy { min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.pick-copy strong { font-size: 13px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.pick-copy small { font-size: 11px; color: var(--dl-muted); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.pick-item > b { font-size: 13px; font-weight: 800; white-space: nowrap; }
.pick-empty { padding: 24px 12px; text-align: center; font-size: 12px; color: var(--dl-muted); }

/* 04 确认卡 */
.dark-confirm-card {
  padding: 20px;
  border-radius: 18px;
  background: var(--dl-black);
  border: 1px solid #2b3126;
  color: #fff;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.confirm-top { display: flex; align-items: center; justify-content: space-between; font-size: 11px; color: #9ea598; }
.dark-confirm-card h4 { margin: 0; font-size: 20px; font-weight: 800; }
.dark-confirm-card p { margin: -6px 0 0; font-size: 12px; color: #a7aea1; line-height: 1.5; }
.confirm-rows {
  border-top: 1px solid #2b3126;
  padding-top: 12px;
  display: grid;
  gap: 10px;
  font-size: 12px;
}
.confirm-rows > div { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.confirm-rows span { color: #9ea598; }
.confirm-rows b.lime { color: var(--dl-lime); }

/* 05 图 3 混搭锚点卡 + 方向胶囊 + 暗黑测算 HUD */
.anchor-banner {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 16px;
  background: #f4ffdf;
  border: 1px solid #cce98f;
}
.anchor-copy { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.anchor-copy span { font-size: 10.5px; font-weight: 700; color: #4a6b00; }
.anchor-copy strong { font-size: 13.5px; color: var(--dl-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.pos-pills-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.pos-pills-row button {
  height: 38px;
  border-radius: 999px;
  border: 1px solid #cfd4c8;
  background: #fff;
  color: var(--dl-text);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: all .15s;
}
.pos-pills-row button.active {
  background: var(--dl-lime);
  border-color: var(--dl-lime);
  color: var(--dl-black);
}

.dark-preview-hud {
  padding: 14px 16px;
  border-radius: 16px;
  background: var(--dl-black);
  border: 1px solid #2b3126;
  color: #fff;
  display: grid;
  gap: 10px;
}
.hud-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 700;
  color: var(--dl-lime);
}
.hud-head small { color: #8c9386; font-size: 10px; }
.hud-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.hud-grid.two-col { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.hud-cell {
  padding: 10px;
  border-radius: 12px;
  background: #191d17;
  border: 1px solid #2b3027;
  min-width: 0;
}
.hud-cell span { display: block; font-size: 10px; color: #9ca396; }
.hud-cell strong {
  display: block;
  margin-top: 4px;
  font-size: 12.5px;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.hud-cell strong.lime { color: var(--dl-lime); }

/* 06 出售提示 & 07 删除内容 */
.sale-context-note {
  padding: 10px 13px;
  border-radius: 12px;
  background: #f4ffdf;
  border: 1px solid #d4ee9c;
  color: #365200;
  font-size: 12px;
  line-height: 1.5;
}
.dialog-grid :deep(.el-input-number),
.dialog-grid :deep(.el-date-editor),
.dialog-grid :deep(.el-select) {
  width: 100%;
}

.delete-body {
  padding: 16px 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #e6e9e1;
}
.delete-body strong { display: block; font-size: 14px; color: var(--dl-text); margin-bottom: 10px; }
.delete-body ul { margin: 0; padding-left: 18px; display: grid; gap: 6px; font-size: 12.5px; color: var(--dl-text-secondary); line-height: 1.55; }
.path-preview { display: grid; gap: 6px; font-size: 13px; color: var(--dl-text); }
.delete-body .path-preview { margin-top: 12px; }

.dl-btn-danger {
  height: 38px;
  min-width: 104px;
  padding: 0 20px;
  border-radius: 999px;
  border: 0;
  background: var(--dl-danger);
  color: #fff;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
}
.dl-btn-danger:disabled { opacity: .5; cursor: not-allowed; }
.image-preview { display: block; max-width: 100%; max-height: 70vh; margin: 0 auto; border-radius: 14px; object-fit: contain; }

/* 响应式自适应 */
@media (max-width: 1480px) {
  .p2-split-workspace { grid-template-columns: minmax(0, 1fr) 308px; }
}
@media (max-width: 1340px) {
  .fm-cell { padding: 14px 14px; }
  .fm-cell.lead .fm-value { font-size: 24px; }
  .fm-value { font-size: 18px; }
  .p2-split-workspace { grid-template-columns: minmax(0, 1fr) 292px; }
}
@media (max-width: 1120px) {
  .finance-module { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .fm-cell { border-bottom: 1px solid #242921; }
  .fm-cell.lead { grid-column: 1 / -1; }
  .p2-split-workspace { grid-template-columns: 1fr; }
}
@media (max-width: 780px) {
  .finance-module { grid-template-columns: 1fr; }
  .fm-cell { border-right: 0; }
  .dialog-grid,
  .hud-grid,
  .hud-grid.two-col,
  .pos-pills-row,
  .wizard-step-bar { grid-template-columns: 1fr; }
  .dark-filter-select,
  .dark-filter-select.route-switch-select { width: 100%; }
  .picker-tools { flex-direction: column; align-items: stretch; }
}
</style>

<!-- 抽屉与弹窗的曜石黑顶栏样式（非 scoped，精准限定在 route-dark-* 类名内，兼容 Element Plus Teleport） -->
<style>
.route-dark-drawer .el-drawer__header {
  padding: 0 !important;
  margin: 0 !important;
  border-bottom: 1px solid #262b22;
}
.route-dark-drawer .el-drawer__body {
  padding: 20px 24px 28px !important;
  background: var(--dl-bg) !important;
}
.route-dark-drawer .el-drawer__footer {
  padding: 14px 24px !important;
  background: #fff !important;
  border-top: 1px solid #e4e7e1;
}

.route-dark-dialog.el-dialog {
  padding: 0 !important;
  border-radius: 22px !important;
  overflow: hidden;
  background: var(--dl-bg) !important;
  border: 1px solid #cfd4c8;
  box-shadow: 0 24px 60px rgba(15, 16, 14, .22);
}
.route-dark-dialog .el-dialog__header {
  padding: 0 !important;
  margin: 0 !important;
}
.route-dark-dialog .el-dialog__body {
  padding: 18px 22px 20px !important;
  background: var(--dl-bg) !important;
}
.route-dark-dialog .el-dialog__footer {
  padding: 14px 22px !important;
  background: #fff !important;
  border-top: 1px solid #e4e7e1;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.dark-drawer-header,
.dark-dialog-header {
  width: 100%;
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.dark-drawer-header h3,
.dark-dialog-header h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
  color: #fff;
  line-height: 1.3;
}
.dark-drawer-header p,
.dark-dialog-header p {
  margin: 3px 0 0;
  font-size: 11.5px;
  color: #9ea598;
}
.dialog-header-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}
.dark-close-btn {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid #343a2f;
  background: #1e221b;
  color: #d8ddd4;
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
  flex: none;
}
.dark-close-btn:hover {
  border-color: var(--dl-lime);
  color: var(--dl-lime);
}
.danger-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(217, 75, 75, .2);
  color: #ff9c9c;
  border: 1px solid rgba(217, 75, 75, .45);
  font-size: 11px;
  font-weight: 700;
}

.route-dark-popper.el-popper {
  background: #161914 !important;
  border-color: #2e3429 !important;
  border-radius: 14px !important;
}
.route-dark-popper .el-select-dropdown__item {
  color: #d6dcd2 !important;
  font-size: 12.5px;
}
.route-dark-popper .el-select-dropdown__item.is-hovering,
.route-dark-popper .el-select-dropdown__item:hover {
  background: #23281f !important;
}
.route-dark-popper .el-select-dropdown__item.is-selected {
  color: var(--dl-lime) !important;
  font-weight: 700;
}
</style>
