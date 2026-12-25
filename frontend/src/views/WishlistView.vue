<template>
  <div class="page wishlist-page">
    <PageHeader title="心愿单" subtitle="管理购买意向、目标预算与价格走势，等到好价一键转为物品档案。">
      <button type="button" class="wish-primary-btn" @click="openEditor()">
        <img :src="plusIcon" alt="" />
        <span>添加心愿</span>
      </button>
    </PageHeader>

    <AsyncState
      :loading="loading"
      :error="error"
      :empty="items.length === 0"
      empty-title="还没有购买计划"
      empty-text="记录目标价与优先级，持续观察行情变化，合适时机一键入库。"
      @retry="load"
    >
      <template #empty-action>
        <button type="button" class="wish-primary-btn" @click="openEditor()">
          <img :src="plusIcon" alt="" />
          <span>添加第一个心愿</span>
        </button>
      </template>

      <!-- Signature Obsidian 4-KPI Summary Strip -->
      <section class="wish-kpi-strip" aria-label="心愿预算总览">
        <div class="kpi-cell">
          <span>计划总预算</span>
          <strong class="lime">{{ money(totalBudget) }}</strong>
          <small>按 {{ pendingItems.length }} 件待购目标价汇总</small>
        </div>

        <div class="kpi-cell">
          <span>计划中 / 高优</span>
          <strong>{{ pendingItems.length }} 件</strong>
          <small>
            其中 <b class="lime-text">{{ highPriority }} 件</b>高优先级 · 已购 {{ purchasedItems.length }} 件
          </small>
        </div>

        <div class="kpi-cell">
          <span>已达目标价</span>
          <strong :class="reachedTargetCount > 0 ? 'emerald' : 'muted'">{{ reachedTargetCount }} 件</strong>
          <small>{{ reachedTargetCount > 0 ? '当前关注价 ≤ 目标价，可考虑入手' : '暂未触发目标好价' }}</small>
        </div>

        <div class="kpi-cell">
          <div class="kpi-progress-head">
            <span>价格追踪覆盖率</span>
            <b class="lime-text">{{ priceCoverage }}%</b>
          </div>
          <div class="kpi-track">
            <div class="kpi-fill" :style="{ width: `${priceCoverage}%` }" />
          </div>
          <small>已记录行情 {{ trackedPriceCount }} / {{ pendingItems.length }} 件待购心愿</small>
        </div>
      </section>

      <!-- Unified Filter & View Control Bar -->
      <div class="wish-toolbar">
        <div class="wish-seg-tabs" role="tablist" aria-label="心愿状态筛选">
          <button type="button" :class="{ active: statusFilter === '全部' }" @click="statusFilter = '全部'">
            全部 <span class="tab-count">{{ items.length }}</span>
          </button>
          <button type="button" :class="{ active: statusFilter === '未购买' }" @click="statusFilter = '未购买'">
            计划中 <span class="tab-count">{{ pendingItems.length }}</span>
          </button>
          <button type="button" :class="{ active: statusFilter === '已购买' }" @click="statusFilter = '已购买'">
            已购买 <span class="tab-count">{{ purchasedItems.length }}</span>
          </button>
        </div>

        <div class="wish-toolbar-right">
          <div class="priority-pills" role="group" aria-label="优先级筛选">
            <button type="button" :class="{ active: priorityFilter === 0 }" @click="priorityFilter = 0">全部优先级</button>
            <button type="button" :class="{ active: priorityFilter === 3 }" @click="priorityFilter = 3">高优</button>
            <button type="button" :class="{ active: priorityFilter === 2 }" @click="priorityFilter = 2">中优</button>
            <button type="button" :class="{ active: priorityFilter === 1 }" @click="priorityFilter = 1">低优</button>
          </div>

          <div class="wish-search">
            <el-input v-model="keyword" placeholder="搜索名称、品牌、型号或来源" clearable />
          </div>

          <div class="view-toggle" role="group" aria-label="视图模式">
            <button type="button" :class="{ active: viewMode === 'list' }" @click="viewMode = 'list'">列表</button>
            <button type="button" :class="{ active: viewMode === 'thumbnail' }" @click="viewMode = 'thumbnail'">卡片</button>
          </div>
        </div>
      </div>

      <!-- Main Wishlist Card Container -->
      <section class="card wish-board">
        <div class="board-head">
          <div class="board-title-group">
            <h2>心愿清单</h2>
            <span class="soft-pill">{{ sortedItems.length }} 条记录</span>
          </div>
          <span class="board-sub">按创建时间倒序 · 点击任意心愿查看完整详情与价格走势</span>
        </div>

        <!-- List Mode -->
        <template v-if="viewMode === 'list'">
          <div v-if="sortedItems.length" class="wish-list">
            <div class="wish-row wish-head">
              <span>心愿物品</span>
              <span>分类</span>
              <span>来源 / 创建</span>
              <span class="num">目标价</span>
              <span class="num">最新关注价</span>
              <span>状态</span>
              <span class="num">操作</span>
            </div>

            <div
              v-for="item in sortedItems"
              :key="item.id"
              class="wish-row wish-item-row"
              role="button"
              tabindex="0"
              @click="openDetail(item)"
              @keydown.enter="openDetail(item)"
            >
              <div class="wish-identity">
                <div class="wish-thumb">
                  <img v-if="item.imageUrl" :src="item.imageUrl" :alt="item.name" />
                  <strong v-else>{{ initials(item.name) }}</strong>
                </div>
                <div class="wish-copy">
                  <div class="wish-title-line">
                    <strong>{{ item.name }}</strong>
                    <span class="prio-badge" :class="priorityTone(item.priority)">{{ priorityLabel(item.priority) }}</span>
                  </div>
                  <small>
                    {{ [item.brandName, item.model].filter(Boolean).join(' · ') || '未填写品牌 / 型号' }}
                  </small>
                </div>
              </div>

              <div class="wish-cat-cell">
                <span class="cat-pill">{{ item.categoryName || '未分类' }}</span>
              </div>

              <div class="wish-meta-cell">
                <span class="truncate">{{ item.source || '—' }}</span>
                <small>{{ formatDate(item.createdAt) }}</small>
              </div>

              <div class="wish-price-cell num">
                <span class="target-price">{{ money(item.expectedPrice) }}</span>
              </div>

              <div class="wish-price-cell num">
                <strong class="current-price">{{ money(item.currentPrice) }}</strong>
                <span v-if="targetDelta(item)" class="delta-pill" :class="targetDelta(item)!.tone">
                  {{ targetDelta(item)!.text }}
                </span>
                <small v-else-if="item.lastPriceAt">{{ formatDate(item.lastPriceAt) }}</small>
              </div>

              <div>
                <span class="status-pill" :class="{ done: item.status === '已购买' }">
                  <i />{{ item.status === '已购买' ? '已购买' : '心愿中' }}
                </span>
              </div>

              <div class="row-actions" @click.stop>
                <button
                  type="button"
                  class="mini-action-pill"
                  @click="openPrice(item)"
                >
                  记价
                </button>
                <el-dropdown trigger="click" popper-class="dl-dropdown" placement="bottom-end">
                  <button type="button" class="mini-more-btn" aria-label="更多操作">⋯</button>
                  <template #dropdown>
                    <el-dropdown-menu>
                      <el-dropdown-item @click="openEditor(item)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z"/></svg>
                          编辑心愿
                        </span>
                      </el-dropdown-item>
                      <el-dropdown-item @click="openPrice(item)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2v20M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/></svg>
                          更新关注价格
                        </span>
                      </el-dropdown-item>
                      <el-dropdown-item @click="openHistory(item)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="22 12 18 12 15 21 9 3 6 12 2 12"/></svg>
                          价格历史
                        </span>
                      </el-dropdown-item>
                      <el-dropdown-item v-if="item.status !== '已购买'" @click="openPurchase(item)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
                          标记已购买
                        </span>
                      </el-dropdown-item>
                      <el-dropdown-item v-if="item.convertedAssetId" @click="router.push(`/assets/${item.convertedAssetId}`)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" y1="14" x2="21" y2="3"/></svg>
                          查看已购物品
                        </span>
                      </el-dropdown-item>
                      <el-dropdown-item divided class="dl-dropdown-danger" @click="remove(item)">
                        <span class="dl-dropdown-item-inner">
                          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/></svg>
                          删除心愿
                        </span>
                      </el-dropdown-item>
                    </el-dropdown-menu>
                  </template>
                </el-dropdown>
              </div>
            </div>
          </div>
          <div v-else class="table-empty">未找到匹配的心愿</div>
        </template>

        <!-- Card Grid Mode -->
        <template v-else>
          <div v-if="sortedItems.length" class="wish-card-grid">
            <article
              v-for="item in sortedItems"
              :key="item.id"
              class="wish-grid-card"
              role="button"
              tabindex="0"
              @click="openDetail(item)"
              @keydown.enter="openDetail(item)"
            >
              <div class="grid-card-media">
                <img v-if="item.imageUrl" :src="item.imageUrl" :alt="item.name" />
                <div v-else class="grid-media-orb"><strong>{{ initials(item.name) }}</strong></div>
                <span class="prio-badge overlay-left" :class="priorityTone(item.priority)">{{ priorityLabel(item.priority) }}</span>
                <span class="glass-status" :class="{ done: item.status === '已购买' }">
                  <i />{{ item.status === '已购买' ? '已购买' : '心愿中' }}
                </span>
              </div>

              <div class="grid-card-body">
                <div class="grid-card-meta">
                  <span class="cat-pill">{{ item.categoryName || '未分类' }}</span>
                  <small>{{ formatDate(item.createdAt) }}</small>
                </div>
                <h3 class="grid-card-title">{{ item.name }}</h3>
                <p class="grid-card-sub">{{ [item.brandName, item.model].filter(Boolean).join(' · ') || item.source || '未填写品牌与型号' }}</p>

                <div class="grid-price-box">
                  <div>
                    <span>关注价</span>
                    <strong>{{ money(item.currentPrice) }}</strong>
                  </div>
                  <div class="right">
                    <span>目标价</span>
                    <b>{{ money(item.expectedPrice) }}</b>
                  </div>
                </div>

                <div class="grid-card-foot" @click.stop>
                  <span v-if="targetDelta(item)" class="delta-pill" :class="targetDelta(item)!.tone">
                    {{ targetDelta(item)!.text }}
                  </span>
                  <span v-else class="foot-hint">{{ item.source || '点击查看详情' }}</span>

                  <div class="foot-btns">
                    <button type="button" class="mini-action-pill" @click="openPrice(item)">记价</button>
                    <button type="button" class="mini-action-pill ghost" @click="openEditor(item)">编辑</button>
                  </div>
                </div>
              </div>
            </article>
          </div>
          <div v-else class="table-empty">未找到匹配的心愿</div>
        </template>
      </section>
    </AsyncState>

    <!-- 1. Add / Edit Wishlist Dialog -->
    <el-dialog
      v-model="editorOpen"
      :title="editing ? '编辑心愿' : '添加心愿'"
      width="min(760px, calc(100vw - 24px))"
      class="dl-dialog"
      align-center
      destroy-on-close
    >
      <el-form label-position="top" class="dialog-form modal-stack">
        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">01</span>
            <strong>基础信息</strong>
            <div class="seg-toggle" role="radiogroup" aria-label="心愿优先级">
              <button type="button" :class="{ active: wishForm.priority === 3 }" @click="wishForm.priority = 3">高优</button>
              <button type="button" :class="{ active: wishForm.priority === 2 }" @click="wishForm.priority = 2">中优</button>
              <button type="button" :class="{ active: wishForm.priority === 1 }" @click="wishForm.priority = 1">低优</button>
            </div>
          </div>

          <div class="dialog-grid">
            <el-form-item label="心愿名称" required>
              <el-input v-model="wishForm.name" placeholder="例如：Sony WH-1000XM6" />
            </el-form-item>
            <el-form-item label="分类">
              <QuickCategorySelect v-model="wishForm.categoryId" :categories="categories" @created="addCategory" />
            </el-form-item>
            <el-form-item label="品牌">
              <QuickBrandSelect v-model="wishForm.brandId" :brands="brands" @created="addBrand" />
            </el-form-item>
            <el-form-item label="型号">
              <el-input v-model="wishForm.model" placeholder="选填，例如：WH-1000XM6" />
            </el-form-item>
            <el-form-item label="心愿来源" style="margin-bottom: 0">
              <el-input v-model="wishForm.source" placeholder="朋友推荐、评测视频、线下体验…" />
            </el-form-item>
            <el-form-item label="商品链接" style="margin-bottom: 0">
              <el-input v-model="wishForm.link" placeholder="https:// 官网或电商页面（选填）" />
            </el-form-item>
          </div>
        </div>

        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">02</span>
            <strong>价格目标</strong>
            <span v-if="editorPriceHint" class="head-status-pill" :class="editorPriceHint.tone">{{ editorPriceHint.text }}</span>
          </div>

          <div class="dialog-grid">
            <el-form-item label="目标预算价" style="margin-bottom: 0">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="wishForm.expectedPrice" :min="0" :precision="2" :controls="false" placeholder="心理预期入手价" />
              </div>
            </el-form-item>
            <el-form-item label="当前关注价格" style="margin-bottom: 0">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="wishForm.currentPrice" :min="0" :precision="2" :controls="false" placeholder="目前看到的市场价" />
              </div>
            </el-form-item>
          </div>
        </div>

        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">03</span>
            <strong>参考图片与备注</strong>
            <span class="md-badge">Markdown</span>
          </div>

          <el-form-item label="心愿图片">
            <div class="wish-cover-row">
              <div class="wish-cover-preview" :class="{ filled: Boolean(wishForm.imageUrl) }">
                <img v-if="wishForm.imageUrl" :src="wishForm.imageUrl" alt="心愿图片" />
                <span v-else>暂无图片</span>
                <button v-if="wishForm.imageUrl" type="button" class="cover-clear-btn" title="清除图片" @click="wishForm.imageUrl = ''">×</button>
              </div>
              <AttachmentDropzone
                accept="image/*"
                :multiple="false"
                compact
                label="上传心愿封面图"
                hint="拖拽图片、点击选择，或直接 Ctrl+V 粘贴截图"
                :disabled="uploading"
                @files="uploadCover"
              />
            </div>
          </el-form-item>

          <el-form-item label="备注（支持 Markdown）" style="margin-bottom: 0">
            <MarkdownNotesEditor
              v-model="wishForm.notes"
              :rows="4"
              placeholder="记录种草理由、对比备选、大促凑单思路或待确认参数…"
            />
          </el-form-item>
        </div>
      </el-form>

      <template #footer>
        <div class="dialog-footer-actions">
          <button type="button" class="dl-btn-cancel" @click="editorOpen = false">取消</button>
          <button type="button" class="dl-btn-save" :disabled="saving" @click="saveWish">
            {{ saving ? '保存中…' : editing ? '保存修改' : '保存心愿' }}
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 2. Update Current Price Dialog -->
    <el-dialog
      v-model="priceOpen"
      title="更新关注价格"
      width="min(480px, calc(100vw - 24px))"
      class="dl-dialog"
      align-center
    >
      <div class="modal-stack">
        <div v-if="selected" class="dl-modal-banner">
          <div class="banner-copy">
            <span>{{ selected.name }}</span>
            <small>
              目标价 <strong>{{ money(selected.expectedPrice) }}</strong>
              <template v-if="selected.currentPrice != null"> · 上次关注 {{ money(selected.currentPrice) }}</template>
            </small>
          </div>
        </div>

        <div class="dl-modal-card">
          <el-form label-position="top" class="dialog-form">
            <el-form-item label="最新关注价格（元）" required style="margin-bottom: 0">
              <div class="dl-unit-input hero-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="currentPrice" :min="0" :precision="2" :controls="false" placeholder="请输入最新行情价" />
              </div>
              <div v-if="priceModalHint" class="live-diff-bar" :class="priceModalHint.tone">
                <span>{{ priceModalHint.text }}</span>
                <span v-if="priceModalHint.badge" class="diff-chip">{{ priceModalHint.badge }}</span>
              </div>
            </el-form-item>
          </el-form>
        </div>
      </div>

      <template #footer>
        <div class="dialog-footer-actions">
          <button type="button" class="dl-btn-cancel" @click="priceOpen = false">取消</button>
          <button type="button" class="dl-btn-save" :disabled="saving" @click="savePrice">
            {{ saving ? '保存中…' : '保存价格' }}
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 3. Price History Dialog (with SVG Trend Chart) -->
    <el-dialog
      v-model="historyOpen"
      title="心愿价格历史"
      width="min(640px, calc(100vw - 24px))"
      class="dl-dialog"
      align-center
    >
      <div class="modal-stack">
        <div v-if="selected" class="dl-modal-banner history-banner">
          <div class="calc-item">
            <span>最新关注价</span>
            <strong>{{ money(historySummary.latest ?? selected.currentPrice) }}</strong>
          </div>
          <div class="calc-item">
            <span>目标预算价</span>
            <b>{{ money(selected.expectedPrice) }}</b>
          </div>
          <div class="calc-item">
            <span>历史最低</span>
            <b>{{ money(historySummary.lowest) }}</b>
          </div>
          <div class="calc-item">
            <span>观测次数</span>
            <b>{{ history.length }} 次</b>
          </div>
        </div>

        <div class="dl-modal-card">
          <div v-if="historyLoading" class="small-loading">正在加载价格历史…</div>
          <template v-else-if="history.length">
            <!-- SVG Mini Trend Chart when >= 2 points -->
            <div v-if="historyChart.points.length >= 2" class="history-chart-box">
              <svg class="history-svg" viewBox="0 0 560 150" role="img" aria-label="心愿价格趋势图">
                <defs>
                  <linearGradient id="wishAreaGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="0%" stop-color="#b7ff3c" stop-opacity="0.42" />
                    <stop offset="100%" stop-color="#b7ff3c" stop-opacity="0.02" />
                  </linearGradient>
                </defs>
                <g v-for="tick in historyChart.yTicks" :key="tick.value">
                  <line x1="48" :y1="tick.y" x2="540" :y2="tick.y" stroke="#ebefe6" stroke-width="1" />
                  <text x="42" :y="tick.y + 3.5" text-anchor="end" fill="#8b9487" font-size="9.5">¥{{ Math.round(tick.value) }}</text>
                </g>
                <g v-if="historyChart.targetY !== null">
                  <line x1="48" :y1="historyChart.targetY" x2="540" :y2="historyChart.targetY" stroke="#1f9d60" stroke-width="1.3" stroke-dasharray="4 4" />
                  <text x="536" :y="historyChart.targetY - 5" text-anchor="end" fill="#1f9d60" font-size="9" font-weight="700">目标价 {{ money(selected?.expectedPrice) }}</text>
                </g>
                <path :d="historyChart.areaPath" fill="url(#wishAreaGrad)" />
                <path :d="historyChart.linePath" fill="none" stroke="#171915" stroke-width="2.2" stroke-linejoin="round" stroke-linecap="round" />
                <g v-for="pt in historyChart.points" :key="pt.capturedAt">
                  <circle :cx="pt.x" :cy="pt.y" :r="pt.isLowest ? 5.5 : 4" :fill="pt.isLowest ? '#0f100e' : '#9ee827'" stroke="#fff" stroke-width="2" />
                  <text :x="pt.x" :y="pt.y - 9" text-anchor="middle" fill="#171915" font-size="9.5" font-weight="700">¥{{ Math.round(pt.price) }}</text>
                  <text :x="pt.x" y="142" text-anchor="middle" fill="#7c8277" font-size="9">{{ pt.shortDate }}</text>
                </g>
              </svg>
            </div>

            <div class="history-list">
              <div v-for="(point, idx) in historyDesc" :key="`${point.capturedAt}-${idx}`" class="history-row">
                <div class="history-row-left">
                  <strong>{{ money(point.price) }}</strong>
                  <span v-if="point.isLowest" class="mini-dark-pill">史低</span>
                  <span v-if="point.diffPrev !== null" class="delta-pill" :class="point.diffPrev < 0 ? 'drop' : point.diffPrev > 0 ? 'rise' : 'flat'">
                    {{ point.diffPrev > 0 ? '+' : '-' }}{{ money(Math.abs(point.diffPrev)) }}
                  </span>
                </div>
                <time>{{ formatTime(point.capturedAt) }}</time>
              </div>
            </div>
          </template>
          <div v-else class="small-loading">暂无价格记录，点击下方按钮记下第一条行情。</div>
        </div>
      </div>

      <template #footer>
        <div class="dialog-footer-actions">
          <button type="button" class="dl-btn-cancel" @click="historyOpen = false">关闭</button>
          <button
            v-if="selected"
            type="button"
            class="dl-btn-save"
            @click="historyOpen = false; openPrice(selected)"
          >
            ＋ 记录新价格
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 4. Mark Purchased Dialog -->
    <el-dialog
      v-model="purchaseOpen"
      title="确认已购买并建档"
      width="min(700px, calc(100vw - 24px))"
      class="dl-dialog"
      align-center
    >
      <div class="modal-stack">
        <div v-if="selected" class="dl-modal-banner purchase-banner">
          <div class="calc-item">
            <span>即将入库心愿</span>
            <b style="font-size: 15px">{{ selected.name }}</b>
          </div>
          <div class="calc-item">
            <span>实际购入价</span>
            <strong>{{ money(purchaseForm.price) }}</strong>
          </div>
          <div class="calc-item">
            <span>较目标价</span>
            <b :class="purchaseDiffClass">{{ purchaseDiffText }}</b>
          </div>
        </div>

        <el-form label-position="top" class="dialog-form modal-stack">
          <div class="dl-modal-card">
            <div class="modal-card-head">
              <span class="dl-step-badge">01</span>
              <strong>主购交易信息</strong>
              <span class="head-tip">保存后自动新建物品档案，心愿保留为「已购买」</span>
            </div>

            <div class="dialog-grid">
              <el-form-item v-if="selected && !selected.categoryId" label="物品分类（建档必填）" required class="wide-col">
                <QuickCategorySelect v-model="purchaseForm.categoryId" :categories="categories" @created="addCategory" />
              </el-form-item>
              <el-form-item label="购买日期" required>
                <el-date-picker v-model="purchaseForm.purchaseDate" value-format="YYYY-MM-DD" :shortcuts="dateShortcuts" />
              </el-form-item>
              <el-form-item label="实际购买价格" required>
                <div class="dl-unit-input">
                  <span class="unit-affix">¥</span>
                  <el-input-number v-model="purchaseForm.price" :min="0" :precision="2" :controls="false" placeholder="0.00" />
                </div>
              </el-form-item>
              <el-form-item label="购买平台">
                <el-select v-model="purchaseForm.platformId" clearable filterable placeholder="请选择平台">
                  <template v-if="selectedPurchasePlatform" #prefix>
                    <DictIconBadge :icon="selectedPurchasePlatform.icon" :name="selectedPurchasePlatform.name" kind="platform" size="xs" />
                  </template>
                  <el-option v-for="platform in platforms" :key="platform.id" :label="platform.name" :value="platform.id">
                    <span class="dl-icon-option">
                      <DictIconBadge :icon="platform.icon" :name="platform.name" kind="platform" size="xs" />
                      <span>{{ platform.name }}</span>
                    </span>
                  </el-option>
                </el-select>
              </el-form-item>
              <el-form-item label="卖家 / 店铺">
                <el-input v-model="purchaseForm.seller" placeholder="选填，如官方旗舰店" />
              </el-form-item>
            </div>

            <el-form-item label="购买链接" style="margin-bottom: 0">
              <el-input v-model="purchaseForm.productLink" placeholder="https:// 订单或商品链接（选填）" />
            </el-form-item>
          </div>

          <div class="dl-modal-card">
            <div class="modal-card-head">
              <span class="dl-step-badge">02</span>
              <strong>订单凭证与购买备注</strong>
            </div>

            <el-form-item label="购买附件">
              <div class="purchase-attachments">
                <AttachmentDropzone
                  compact
                  label="上传订单、发票或支付截图"
                  hint="支持拖拽、点击选择或直接 Ctrl+V 粘贴"
                  @files="uploadPurchaseAttachments"
                />
                <div v-if="purchaseForm.attachments.length" class="attachment-chip-row">
                  <span v-for="(attachment, index) in purchaseForm.attachments" :key="attachment" class="attachment-chip">
                    附件 {{ index + 1 }}
                    <button type="button" @click="purchaseForm.attachments.splice(index, 1)">×</button>
                  </span>
                </div>
              </div>
            </el-form-item>

            <el-form-item label="购买备注" style="margin-bottom: 0">
              <el-input v-model="purchaseForm.notes" type="textarea" :rows="2" placeholder="记录实付拆解、优惠券或赠品信息（选填）" />
            </el-form-item>
          </div>
        </el-form>
      </div>

      <template #footer>
        <div class="modal-footer-split">
          <div class="modal-live-pill">
            <span>实付金额</span>
            <strong>{{ money(purchaseForm.price) }}</strong>
          </div>
          <div class="dialog-footer-actions">
            <button type="button" class="dl-btn-cancel" @click="purchaseOpen = false">取消</button>
            <button type="button" class="dl-btn-save" :disabled="saving" @click="savePurchase">
              {{ saving ? '建档中…' : '确认已购买' }}
            </button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- 5. Wishlist Detail Drawer (Matches Redesigned Asset Detail & Editor Aesthetic) -->
    <el-drawer
      v-model="detailOpen"
      size="min(640px, calc(100vw - 24px))"
      class="asset-editor-drawer wish-detail-drawer"
      destroy-on-close
    >
      <template #header>
        <div v-if="selected" class="drawer-header-inner">
          <div class="drawer-title-group">
            <div class="drawer-title-row">
              <strong>心愿详情</strong>
              <span class="status-pill" :class="{ done: selected.status === '已购买' }">
                <i />{{ selected.status === '已购买' ? '已购买' : '心愿中' }}
              </span>
            </div>
            <span>{{ selected.categoryName || '未分类' }} · 创建于 {{ formatDate(selected.createdAt) }}</span>
          </div>
          <button type="button" class="mini-header-btn" @click="openEditor(selected)">编辑心愿</button>
        </div>
      </template>

      <div v-if="selected" class="wish-detail-stack">
        <!-- Hero Card -->
        <section class="detail-card detail-hero-card">
          <div class="detail-cover">
            <img v-if="selected.imageUrl" :src="selected.imageUrl" :alt="selected.name" />
            <div v-else class="detail-cover-orb"><strong>{{ initials(selected.name) }}</strong></div>
          </div>

          <div class="detail-hero-copy">
            <div class="detail-pills">
              <span class="cat-pill">{{ selected.categoryName || '未分类' }}</span>
              <span class="prio-badge" :class="priorityTone(selected.priority)">{{ priorityLabel(selected.priority) }}</span>
            </div>
            <h2>{{ selected.name }}</h2>
            <p class="detail-brand-model">
              {{ [selected.brandName, selected.model].filter(Boolean).join(' · ') || '未填写品牌与型号' }}
            </p>
            <a
              v-if="selected.link"
              :href="safeHref(selected.link)"
              target="_blank"
              rel="noreferrer"
              class="official-link-chip"
            >
              打开商品链接 ↗
            </a>
          </div>
        </section>

        <!-- Obsidian Price KPI Strip -->
        <section class="detail-kpi-bar">
          <div class="dkpi-item">
            <span>目标预算价</span>
            <strong class="lime">{{ money(selected.expectedPrice) }}</strong>
            <small>心理预期价位</small>
          </div>
          <div class="dkpi-item">
            <span>最新关注价</span>
            <strong>{{ money(selected.currentPrice) }}</strong>
            <small>{{ selected.lastPriceAt ? `更新于 ${formatDate(selected.lastPriceAt)}` : '尚未更新行情' }}</small>
          </div>
          <div v-if="selected.status === '已购买'" class="dkpi-item">
            <span>购入价差</span>
            <strong :class="(selected.purchasePriceDiff || 0) <= 0 ? 'emerald' : 'warn'">
              {{ selected.purchasePriceDiff == null ? '—' : `${selected.purchasePriceDiff > 0 ? '+' : ''}${money(selected.purchasePriceDiff)}` }}
            </strong>
            <small>{{ selected.purchasedAt ? `购于 ${selected.purchasedAt}` : '已转为物品' }}</small>
          </div>
          <div v-else class="dkpi-item">
            <span>距目标价</span>
            <strong :class="targetDelta(selected)?.tone === 'drop' ? 'emerald' : 'muted'">
              {{ targetDelta(selected)?.short || '—' }}
            </strong>
            <small>{{ targetDelta(selected)?.text || '补齐双价后自动比对' }}</small>
          </div>
        </section>

        <!-- Structured Attributes -->
        <section class="detail-card">
          <dl class="detail-meta-grid">
            <div>
              <dt>心愿来源</dt>
              <dd :class="{ empty: !selected.source }">{{ selected.source || '未填写' }}</dd>
            </div>
            <div>
              <dt>创建时间</dt>
              <dd>{{ formatTime(selected.createdAt) }}</dd>
            </div>
            <div v-if="selected.status === '已购买'">
              <dt>购买时间</dt>
              <dd>{{ selected.purchasedAt || '—' }}</dd>
            </div>
            <div v-if="selected.status === '已购买'">
              <dt>实际购买价</dt>
              <dd>{{ money(selected.purchasedPrice) }}</dd>
            </div>
          </dl>
        </section>

        <!-- Markdown Notes Card -->
        <section class="detail-card">
          <div class="notes-card-head">
            <h3>备注</h3>
            <span class="md-badge">Markdown</span>
          </div>
          <div v-if="renderedSelectedNotes" class="notes-md-box">
            <div class="dl-markdown" v-html="renderedSelectedNotes" />
          </div>
          <div v-else class="notes-empty">暂无备注，点击右上角「编辑心愿」补充种草理由或对比记录。</div>
        </section>
      </div>

      <template #footer>
        <div v-if="selected" class="drawer-footer-inner">
          <div class="drawer-footer-left">
            <button type="button" class="dl-btn-cancel" @click="openHistory(selected)">价格历史</button>
            <button
              type="button"
              class="dl-btn-cancel"
              @click="openPrice(selected)"
            >
              更新价格
            </button>
          </div>
          <div class="drawer-footer-right">
            <button
              v-if="selected.convertedAssetId"
              type="button"
              class="dl-btn-save"
              @click="router.push(`/assets/${selected.convertedAssetId}`)"
            >
              查看已购物品 →
            </button>
            <button
              v-else-if="selected.status !== '已购买'"
              type="button"
              class="dl-btn-save"
              @click="openPurchase(selected)"
            >
              标记已购买
            </button>
          </div>
        </div>
      </template>
    </el-drawer>

    <!-- 6. Convert to Asset Dialog (Legacy compatibility, unified style) -->
    <el-dialog v-model="convertOpen" title="转为物品" width="min(620px, calc(100vw - 24px))" class="dl-dialog" align-center>
      <div class="dl-modal-card">
        <el-form label-position="top" class="dialog-form">
          <div class="dialog-grid">
            <el-form-item label="物品名称" required>
              <el-input v-model="convertForm.name" />
            </el-form-item>
            <el-form-item label="分类" required>
              <QuickCategorySelect v-model="convertForm.categoryId" :categories="categories" @created="addCategory" />
            </el-form-item>
            <el-form-item label="状态" style="margin-bottom: 0">
              <el-select v-model="convertForm.status">
                <el-option label="使用中" value="使用中" />
                <el-option label="已闲置" value="已闲置" />
              </el-select>
            </el-form-item>
            <el-form-item label="购买日期" style="margin-bottom: 0">
              <el-date-picker v-model="convertForm.purchaseDate" value-format="YYYY-MM-DD" placeholder="请选择购买日期" :shortcuts="dateShortcuts" />
            </el-form-item>
          </div>
        </el-form>
      </div>
      <template #footer>
        <div class="dialog-footer-actions">
          <button type="button" class="dl-btn-cancel" @click="convertOpen = false">取消</button>
          <button type="button" class="dl-btn-save" :disabled="saving" @click="saveConvert">
            {{ saving ? '创建中…' : '创建物品' }}
          </button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import {
  convertWishlist,
  createWishlist,
  deleteWishlist,
  fetchPriceHistory,
  fetchWishlist,
  markWishlistPurchased,
  updateWishlist,
  updateWishlistPrice
} from '@/api/wishlist'
import { fetchBrands, fetchCategories, fetchPlatforms } from '@/api/settings'
import { uploadFile } from '@/api/files'
import type { AssetPayload, BrandItem, CategoryNode, PlatformItem, PricePoint, WishlistItem, WishlistPayload } from '@/types'
import PageHeader from '@/components/PageHeader.vue'
import AsyncState from '@/components/AsyncState.vue'
import QuickCategorySelect from '@/components/QuickCategorySelect.vue'
import QuickBrandSelect from '@/components/QuickBrandSelect.vue'
import AttachmentDropzone from '@/components/AttachmentDropzone.vue'
import MarkdownNotesEditor from '@/components/MarkdownNotesEditor.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import { renderSafeMarkdown } from '@/utils/markdown'
import plusIcon from '@/assets/icons/plus.svg'

const router = useRouter()
const items = ref<WishlistItem[]>([])
const categories = ref<CategoryNode[]>([])
const brands = ref<BrandItem[]>([])
const platforms = ref<PlatformItem[]>([])
const loading = ref(true)
const error = ref('')
const saving = ref(false)
const uploading = ref(false)
const editorOpen = ref(false)
const priceOpen = ref(false)
const historyOpen = ref(false)
const convertOpen = ref(false)
const purchaseOpen = ref(false)
const detailOpen = ref(false)
const historyLoading = ref(false)
const editing = ref<WishlistItem>()
const selected = ref<WishlistItem>()
const currentPrice = ref(0)
const history = ref<PricePoint[]>([])
const statusFilter = ref<'全部' | '未购买' | '已购买'>('全部')
const priorityFilter = ref<0 | 1 | 2 | 3>(0)
const keyword = ref('')
const viewMode = ref<'list' | 'thumbnail'>('list')

const wishForm = reactive<WishlistPayload>({ name: '', priority: 2 })
const convertForm = reactive<AssetPayload>({ name: '', categoryId: undefined as unknown as number, status: '使用中', purchases: [] })
const purchaseForm = reactive({
  categoryId: undefined as number | undefined,
  purchaseDate: new Date().toISOString().slice(0, 10),
  price: 0,
  platformId: undefined as number | undefined,
  seller: '',
  productLink: '',
  attachments: [] as string[],
  notes: ''
})
const dateShortcuts = [{ text: '今天', value: () => new Date() }]
const selectedPurchasePlatform = computed(() => platforms.value.find(item => item.id === purchaseForm.platformId))

const pendingItems = computed(() => items.value.filter(v => v.status !== '已购买'))
const purchasedItems = computed(() => items.value.filter(v => v.status === '已购买'))
const totalBudget = computed(() => pendingItems.value.reduce((n, v) => n + Number(v.expectedPrice || 0), 0))
const highPriority = computed(() => pendingItems.value.filter(v => (v.priority || 0) >= 3).length)
const trackedPriceCount = computed(() => pendingItems.value.filter(v => v.currentPrice != null).length)
const priceCoverage = computed(() => (pendingItems.value.length ? Math.round((trackedPriceCount.value / pendingItems.value.length) * 100) : 0))
const reachedTargetCount = computed(() =>
  pendingItems.value.filter(v => v.expectedPrice != null && v.currentPrice != null && Number(v.currentPrice) <= Number(v.expectedPrice)).length
)

const sortedItems = computed(() =>
  items.value
    .filter(v => {
      const query = keyword.value.trim().toLocaleLowerCase()
      const searchable = [v.name, v.source, v.brandName, v.model, v.categoryName].filter(Boolean).join(' ').toLocaleLowerCase()
      const statusMatch = statusFilter.value === '全部' || (statusFilter.value === '已购买' ? v.status === '已购买' : v.status !== '已购买')
      const priorityMatch = priorityFilter.value === 0 || (v.priority || 1) === priorityFilter.value
      return statusMatch && priorityMatch && (!query || searchable.includes(query))
    })
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
)

const renderedSelectedNotes = computed(() => renderSafeMarkdown(selected.value?.notes))

const money = (n?: number | null) =>
  n == null ? '—' : `¥ ${Number(n).toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: 2 })}`
const initials = (n: string) => n.slice(0, 2)
const priorityLabel = (n = 2) => (n >= 3 ? '高优' : n === 2 ? '中优' : '低优')
const priorityTone = (n = 2) => (n >= 3 ? 'high' : n === 2 ? 'mid' : 'low')
const formatTime = (v: string) => new Date(v).toLocaleString('zh-CN')
const formatDate = (v: string) => new Date(v).toLocaleDateString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit' })
const safeHref = (url: string) => (/^https?:\/\//i.test(url.trim()) ? url.trim() : `https://${url.trim()}`)

function targetDelta(item: WishlistItem): { tone: 'drop' | 'rise' | 'flat'; text: string; short: string } | null {
  if (item.expectedPrice == null || item.currentPrice == null) return null
  const diff = Number(item.currentPrice) - Number(item.expectedPrice)
  if (diff < 0) {
    const abs = money(Math.abs(diff))
    return { tone: 'drop', text: `低于目标 ${abs}`, short: `-${abs}` }
  }
  if (diff > 0) {
    const abs = money(diff)
    return { tone: 'rise', text: `高于目标 ${abs}`, short: `+${abs}` }
  }
  return { tone: 'drop', text: '已达目标价', short: '持平目标' }
}

const editorPriceHint = computed(() => {
  if (wishForm.expectedPrice == null || wishForm.currentPrice == null) return null
  const diff = Number(wishForm.currentPrice) - Number(wishForm.expectedPrice)
  if (diff <= 0) return { tone: 'drop', text: `当前已达目标价（低 ${money(Math.abs(diff))}）` }
  return { tone: 'rise', text: `距目标价还差 ${money(diff)}` }
})

const priceModalHint = computed(() => {
  if (!selected.value || selected.value.expectedPrice == null || currentPrice.value == null) return null
  const diff = Number(currentPrice.value) - Number(selected.value.expectedPrice)
  if (diff < 0) {
    return { tone: 'drop', text: `低于目标价 ${money(Math.abs(diff))}，已进入理想入手区间`, badge: '好价达成' }
  }
  if (diff === 0) {
    return { tone: 'drop', text: '正好达到你的目标预算价', badge: '达成目标' }
  }
  return { tone: 'rise', text: `高于目标价 ${money(diff)}，可继续观望`, badge: '' }
})

const purchaseDiffText = computed(() => {
  if (!selected.value || selected.value.expectedPrice == null) return '未设目标价'
  const diff = Number(purchaseForm.price || 0) - Number(selected.value.expectedPrice)
  if (diff < 0) return `省下 ${money(Math.abs(diff))}`
  if (diff > 0) return `超预算 +${money(diff)}`
  return '与目标价一致'
})
const purchaseDiffClass = computed(() => {
  if (!selected.value || selected.value.expectedPrice == null) return ''
  const diff = Number(purchaseForm.price || 0) - Number(selected.value.expectedPrice)
  return diff <= 0 ? 'lime-text' : 'warn-text'
})

const historyChronological = computed(() =>
  [...history.value].sort((a, b) => new Date(a.capturedAt).getTime() - new Date(b.capturedAt).getTime())
)
const historySummary = computed(() => {
  const pts = historyChronological.value
  if (!pts.length) return { latest: null as number | null, lowest: null as number | null }
  const prices = pts.map(p => Number(p.price))
  return {
    latest: prices[prices.length - 1],
    lowest: Math.min(...prices)
  }
})
const historyDesc = computed(() => {
  const asc = historyChronological.value
  const lowest = historySummary.value.lowest
  return asc
    .map((pt, idx) => ({
      ...pt,
      isLowest: lowest != null && Number(pt.price) === lowest,
      diffPrev: idx > 0 ? Number(pt.price) - Number(asc[idx - 1].price) : null
    }))
    .reverse()
})
const historyChart = computed(() => {
  const pts = historyChronological.value
  if (pts.length < 2) return { points: [] as Array<{ x: number; y: number; price: number; capturedAt: string; shortDate: string; isLowest: boolean }>, yTicks: [] as Array<{ value: number; y: number }>, linePath: '', areaPath: '', targetY: null as number | null }
  const target = selected.value?.expectedPrice != null ? Number(selected.value.expectedPrice) : null
  const values = pts.map(p => Number(p.price))
  const allVals = target != null ? [...values, target] : values
  const minP = Math.min(...allVals)
  const maxP = Math.max(...allVals)
  const span = Math.max(maxP - minP, Math.max(maxP * 0.12, 20))
  const yMin = Math.max(0, minP - span * 0.18)
  const yMax = maxP + span * 0.18
  const range = Math.max(yMax - yMin, 1)
  const padL = 56
  const padR = 24
  const padT = 22
  const padB = 26
  const plotW = 560 - padL - padR
  const plotH = 150 - padT - padB
  const xOf = (i: number) => padL + (plotW * i) / (pts.length - 1)
  const yOf = (val: number) => padT + plotH - ((val - yMin) / range) * plotH
  const lowest = Math.min(...values)
  const coords = pts.map((p, i) => {
    const d = new Date(p.capturedAt)
    const shortDate = `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
    return { x: xOf(i), y: yOf(Number(p.price)), price: Number(p.price), capturedAt: p.capturedAt, shortDate, isLowest: Number(p.price) === lowest }
  })
  const linePath = coords.map((c, i) => `${i === 0 ? 'M' : 'L'} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`).join(' ')
  const areaPath = `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(padT + plotH).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(padT + plotH).toFixed(1)} Z`
  const yTicks = [yMin, (yMin + yMax) / 2, yMax].map(value => ({ value, y: yOf(value) }))
  return { points: coords, yTicks, linePath, areaPath, targetY: target != null ? yOf(target) : null }
})

function insertCategory(nodes: CategoryNode[], category: CategoryNode): CategoryNode[] {
  if (!category.parentId) return [...nodes, category]
  return nodes.map(node =>
    node.id === category.parentId
      ? { ...node, children: [...(node.children || []), category] }
      : { ...node, children: insertCategory(node.children || [], category) }
  )
}
function addCategory(category: CategoryNode) { categories.value = insertCategory(categories.value, category) }
function addBrand(brand: BrandItem) { brands.value = [...brands.value, brand].sort((a, b) => a.name.localeCompare(b.name, 'zh-CN')) }

async function load() {
  loading.value = true
  error.value = ''
  try {
    items.value = await fetchWishlist()
    if (selected.value) {
      const fresh = items.value.find(v => v.id === selected.value!.id)
      if (fresh) selected.value = fresh
    }
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function openEditor(item?: WishlistItem) {
  editing.value = item
  Object.assign(
    wishForm,
    { name: '', priority: 2, expectedPrice: undefined, currentPrice: undefined, categoryId: undefined, brandId: undefined, model: '', imageUrl: '', link: '', source: '', notes: '' },
    item || {}
  )
  editorOpen.value = true
}

async function run(task: () => Promise<unknown>, close: () => void) {
  saving.value = true
  try {
    await task()
    ElMessage.success('操作已保存')
    close()
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}

const saveWish = () => {
  if (!wishForm.name.trim()) {
    ElMessage.warning('请输入心愿名称')
    return
  }
  run(
    () => (editing.value ? updateWishlist(editing.value.id, wishForm) : createWishlist(wishForm)),
    () => { editorOpen.value = false }
  )
}

function openPrice(item: WishlistItem) {
  selected.value = item
  currentPrice.value = item.currentPrice ?? item.expectedPrice ?? 0
  priceOpen.value = true
}

const savePrice = () =>
  selected.value && run(() => updateWishlistPrice(selected.value!.id, currentPrice.value), () => { priceOpen.value = false })

async function uploadCover(files: File[]) {
  const file = files[0]
  if (!file) return
  uploading.value = true
  try {
    wishForm.imageUrl = (await uploadFile(file)).url
    ElMessage.success('心愿图片已上传')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    uploading.value = false
  }
}

async function openHistory(item: WishlistItem) {
  selected.value = item
  historyOpen.value = true
  historyLoading.value = true
  try {
    history.value = await fetchPriceHistory(item.id)
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    historyLoading.value = false
  }
}

function openPurchase(item: WishlistItem) {
  selected.value = item
  Object.assign(purchaseForm, {
    categoryId: item.categoryId,
    purchaseDate: new Date().toISOString().slice(0, 10),
    price: item.currentPrice ?? item.expectedPrice ?? 0,
    platformId: undefined,
    seller: '',
    productLink: item.link || '',
    attachments: [],
    notes: ''
  })
  purchaseOpen.value = true
}

async function uploadPurchaseAttachments(files: File[]) {
  try {
    const results = await Promise.all(files.map(uploadFile))
    purchaseForm.attachments.push(...results.map(result => result.url))
    ElMessage.success(`已上传 ${results.length} 个附件`)
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

const savePurchase = () => {
  if (!selected.value) return
  const resolvedCategoryId = selected.value.categoryId || purchaseForm.categoryId
  if (!resolvedCategoryId) {
    ElMessage.warning('请先选择物品分类，才能创建已购物品')
    return
  }
  const wish = selected.value
  const payload: AssetPayload = {
    name: wish.name,
    categoryId: resolvedCategoryId,
    brandId: wish.brandId,
    model: wish.model,
    status: '使用中',
    purchaseDate: purchaseForm.purchaseDate,
    coverImageUrl: wish.imageUrl,
    notes: wish.notes,
    tagIds: wish.tags?.map(tag => tag.id),
    purchases: [
      {
        type: 'PRIMARY',
        price: purchaseForm.price,
        purchaseDate: purchaseForm.purchaseDate,
        platformId: purchaseForm.platformId,
        seller: purchaseForm.seller || undefined,
        productLink: purchaseForm.productLink || undefined,
        attachments: [...purchaseForm.attachments],
        notes: purchaseForm.notes || undefined,
        quantity: 1
      }
    ]
  }
  run(async () => {
    const assetId = await markWishlistPurchased(wish.id, payload)
    purchaseOpen.value = false
    detailOpen.value = false
    await router.push(`/assets/${assetId}`)
  }, () => undefined)
}

function openDetail(item: WishlistItem) {
  selected.value = item
  detailOpen.value = true
}

async function remove(item: WishlistItem) {
  try {
    await dlConfirm({
      title: '删除心愿',
      message: `确认删除「${item.name}」？`,
      detail: '删除后该条心愿及其目标价记录将被移除，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
    await run(() => deleteWishlist(item.id), () => {
      if (selected.value?.id === item.id) detailOpen.value = false
    })
  } catch (e) {
    if (e !== 'cancel' && e !== 'close') ElMessage.error((e as Error).message)
  }
}

const saveConvert = () => {
  if (!selected.value || !convertForm.categoryId) {
    ElMessage.warning('请选择物品分类')
    return
  }
  run(async () => {
    const id = await convertWishlist(selected.value!.id, convertForm)
    convertOpen.value = false
    await router.push(`/assets/${id}`)
  }, () => undefined)
}

onMounted(() => {
  Promise.allSettled([fetchCategories(), fetchBrands(), fetchPlatforms()]).then(([categoryResult, brandResult, platformResult]) => {
    if (categoryResult.status === 'fulfilled') categories.value = categoryResult.value
    if (brandResult.status === 'fulfilled') brands.value = brandResult.value
    if (platformResult.status === 'fulfilled') platforms.value = platformResult.value
  })
  load()
})
</script>

<style scoped>
.wish-primary-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 40px;
  padding: 0 18px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: transform 0.14s, box-shadow 0.16s;
}
.wish-primary-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 7px 18px rgba(135, 201, 27, 0.28);
}
.wish-primary-btn img {
  width: 14px;
  height: 14px;
}

/* Signature Obsidian 4-KPI Strip */
.wish-kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  background: var(--dl-black);
  color: #fff;
  border-radius: 22px;
  padding: 20px 6px;
  box-shadow: 0 12px 30px rgba(15, 16, 14, 0.12);
}
.kpi-cell {
  padding: 0 20px;
  border-right: 1px solid rgba(255, 255, 255, 0.1);
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-width: 0;
}
.kpi-cell:last-child {
  border-right: 0;
}
.kpi-cell > span {
  font-size: 11.5px;
  color: #9ba196;
}
.kpi-cell strong {
  display: block;
  margin-top: 6px;
  font-size: 26px;
  line-height: 1.2;
  letter-spacing: -0.025em;
  white-space: nowrap;
}
.kpi-cell strong.lime { color: var(--dl-lime); }
.kpi-cell strong.emerald { color: #4ce098; }
.kpi-cell strong.muted { color: #7c8277; }
.kpi-cell small {
  display: block;
  margin-top: 6px;
  font-size: 11px;
  color: #82887d;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.lime-text { color: var(--dl-lime); font-weight: 700; }
.warn-text { color: #ffbe6b; font-weight: 700; }

.kpi-progress-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11.5px;
  color: #9ba196;
}
.kpi-progress-head b { font-size: 15px; }
.kpi-track {
  margin-top: 10px;
  height: 7px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  overflow: hidden;
}
.kpi-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #29c477 0%, var(--dl-lime) 100%);
  transition: width 0.25s ease;
}

/* Unified Toolbar */
.wish-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin: 18px 0 16px;
}
.wish-seg-tabs {
  display: inline-flex;
  align-items: center;
  padding: 3px;
  border-radius: 999px;
  background: #e9ece5;
  gap: 2px;
}
.wish-seg-tabs button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 13px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}
.wish-seg-tabs button.active {
  background: var(--dl-black);
  color: #fff;
}
.tab-count {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: rgba(15, 16, 14, 0.08);
  font-size: 10.5px;
  font-weight: 700;
}
.wish-seg-tabs button.active .tab-count {
  background: var(--dl-lime);
  color: var(--dl-black);
}

.wish-toolbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-left: auto;
}
.priority-pills {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e4e8df;
}
.priority-pills button {
  height: 30px;
  padding: 0 10px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
}
.priority-pills button.active {
  background: var(--dl-accent-soft);
  color: #3d5f0b;
  font-weight: 700;
}
.wish-search {
  width: 228px;
}
.wish-search :deep(.el-input__wrapper) {
  min-height: 38px;
  border-radius: 999px;
  background: #fff;
  box-shadow: 0 0 0 1px #e4e8df inset;
}
.view-toggle {
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e4e8df;
  gap: 2px;
}
.view-toggle button {
  height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.view-toggle button.active {
  background: var(--dl-black);
  color: var(--dl-lime);
}

/* Main Wishlist Board */
.wish-board {
  padding: 20px 22px 16px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
}
.board-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 14px;
  border-bottom: 1px solid #eff1eb;
}
.board-title-group {
  display: flex;
  align-items: center;
  gap: 9px;
}
.board-head h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}
.soft-pill {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  background: #eef0eb;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}
.board-sub {
  font-size: 11.5px;
  color: var(--dl-muted);
}

/* List Mode */
.wish-row {
  display: grid;
  grid-template-columns: minmax(240px, 1.9fr) minmax(96px, 0.85fr) minmax(110px, 0.95fr) 106px minmax(126px, 1fr) 88px 98px;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 13px 8px;
  border-bottom: 1px solid #f0f2ec;
  text-align: left;
}
.wish-row:last-child {
  border-bottom: 0;
}
.wish-row.wish-head {
  padding: 10px 8px;
  font-size: 11px;
  font-weight: 600;
  color: var(--dl-muted);
  border-bottom: 1px solid #e5e8e0;
}
.wish-item-row {
  cursor: pointer;
  border-radius: 12px;
  transition: background 0.15s;
}
.wish-item-row:hover {
  background: #f8faf5;
}
.num {
  text-align: right;
}

.wish-identity {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.wish-thumb {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  overflow: hidden;
  background: #eef1ea;
  border: 1px solid #e6eae1;
  display: grid;
  place-items: center;
  flex: none;
}
.wish-thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.wish-thumb strong {
  font-size: 14px;
  color: var(--dl-text-secondary);
}
.wish-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.wish-title-line {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}
.wish-title-line strong {
  font-size: 13.5px;
  color: var(--dl-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-copy small {
  font-size: 11px;
  color: var(--dl-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.prio-badge {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
  flex: none;
}
.prio-badge.high { background: #fff0e6; color: #c75314; }
.prio-badge.mid { background: #eef1ea; color: #565d51; }
.prio-badge.low { background: #f3f4f1; color: #8c9287; }

.cat-pill {
  display: inline-flex;
  align-items: center;
  height: 23px;
  padding: 0 9px;
  border-radius: 999px;
  background: var(--dl-accent-soft);
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 700;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.wish-meta-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  font-size: 12px;
  color: var(--dl-text-secondary);
}
.wish-meta-cell small {
  font-size: 10.5px;
  color: var(--dl-muted);
}
.truncate {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wish-price-cell {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
}
.target-price {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--dl-text-secondary);
}
.current-price {
  font-size: 14px;
  font-weight: 800;
  color: var(--dl-text);
}
.wish-price-cell small {
  font-size: 10.5px;
  color: var(--dl-muted);
}
.delta-pill {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 7px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
}
.delta-pill.drop { background: #e7f7ee; color: #1f9d60; }
.delta-pill.rise { background: #fff3e3; color: #c46d11; }
.delta-pill.flat { background: #eef0eb; color: var(--dl-text-secondary); }

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  background: #f2f5ed;
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.status-pill i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #84c51e;
}
.status-pill.done {
  background: #e7f7ee;
  color: #1f9d60;
}
.status-pill.done i {
  background: #1f9d60;
}

.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 6px;
}
.mini-action-pill {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #d5e2c2;
  background: #f4fce7;
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}
.mini-action-pill:hover {
  background: var(--dl-lime);
  border-color: var(--dl-lime);
  color: var(--dl-black);
}
.mini-action-pill.ghost {
  background: #fff;
  border-color: #dce0d6;
  color: var(--dl-text-secondary);
}
.mini-action-pill.ghost:hover {
  background: #eef1ea;
  border-color: #cbd2c5;
  color: var(--dl-text);
}
.mini-more-btn {
  width: 28px;
  height: 28px;
  border-radius: 999px;
  border: 1px solid #e2e6dd;
  background: #fff;
  color: var(--dl-text-secondary);
  font-size: 15px;
  line-height: 1;
  display: grid;
  place-items: center;
  cursor: pointer;
}
.mini-more-btn:hover {
  background: #eff2eb;
  color: var(--dl-text);
}

/* Card Grid Mode */
.wish-card-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  padding-top: 16px;
}
.wish-grid-card {
  display: flex;
  flex-direction: column;
  border-radius: 18px;
  border: 1px solid #e7ebe2;
  background: #fff;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}
.wish-grid-card:hover {
  transform: translateY(-2px);
  border-color: #c2e580;
  box-shadow: 0 12px 26px rgba(15, 16, 14, 0.08);
}
.grid-card-media {
  position: relative;
  height: 148px;
  background: #f0f2ec;
  display: grid;
  place-items: center;
  overflow: hidden;
}
.grid-card-media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.grid-media-orb {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.8);
  box-shadow: inset 0 0 0 10px rgba(183, 255, 60, 0.35);
  display: grid;
  place-items: center;
}
.grid-media-orb strong {
  font-size: 22px;
}
.overlay-left {
  position: absolute;
  top: 10px;
  left: 10px;
}
.glass-status {
  position: absolute;
  top: 10px;
  right: 10px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 999px;
  background: rgba(15, 16, 14, 0.76);
  color: var(--dl-lime);
  font-size: 10.5px;
  font-weight: 700;
}
.glass-status i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--dl-lime);
}
.glass-status.done {
  color: #6df0af;
}
.glass-status.done i {
  background: #6df0af;
}

.grid-card-body {
  padding: 13px 14px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}
.grid-card-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.grid-card-meta small {
  font-size: 10.5px;
  color: var(--dl-muted);
}
.grid-card-title {
  margin: 0;
  font-size: 14.5px;
  font-weight: 700;
  color: var(--dl-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.grid-card-sub {
  margin: -3px 0 0;
  font-size: 11px;
  color: var(--dl-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.grid-price-box {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  padding: 9px 11px;
  border-radius: 12px;
  background: #f6f7f4;
  border: 1px solid #ecefe8;
}
.grid-price-box span {
  display: block;
  font-size: 10px;
  color: var(--dl-muted);
}
.grid-price-box strong {
  display: block;
  margin-top: 2px;
  font-size: 15px;
  color: var(--dl-text);
}
.grid-price-box .right {
  text-align: right;
}
.grid-price-box b {
  display: block;
  margin-top: 3px;
  font-size: 12.5px;
  color: var(--dl-text-secondary);
}
.grid-card-foot {
  margin-top: auto;
  padding-top: 4px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.foot-hint {
  font-size: 11px;
  color: var(--dl-muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.foot-btns {
  display: flex;
  gap: 6px;
}

.table-empty {
  height: 110px;
  display: grid;
  place-items: center;
  color: var(--dl-muted);
  font-size: 12.5px;
}

/* Modal & Dialog Shared Styles */
.modal-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.modal-card-head {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid #f0f2ec;
  flex-wrap: wrap;
}
.modal-card-head strong {
  font-size: 14px;
  color: var(--dl-text);
}
.head-tip {
  margin-left: auto;
  font-size: 11px;
  color: var(--dl-muted);
}
.head-status-pill {
  margin-left: auto;
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
}
.head-status-pill.drop { background: #e7f7ee; color: #1f9d60; }
.head-status-pill.rise { background: #fff3e3; color: #c46d11; }
.md-badge {
  margin-left: auto;
  padding: 2px 8px;
  border-radius: 999px;
  background: #eceff7;
  color: #364a85;
  font-family: var(--dl-font-mono);
  font-size: 10.5px;
  font-weight: 700;
}
.seg-toggle {
  margin-left: auto;
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  background: #eef0eb;
  gap: 2px;
}
.seg-toggle button {
  height: 26px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.seg-toggle button.active {
  background: var(--dl-black);
  color: var(--dl-lime);
}

.dialog-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}
.wide-col {
  grid-column: 1 / -1;
}
.dialog-form :deep(.el-select),
.dialog-form :deep(.el-date-editor) {
  width: 100%;
}

.wish-cover-row {
  width: 100%;
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: 12px;
  align-items: stretch;
}
.wish-cover-preview {
  position: relative;
  width: 96px;
  height: 82px;
  border-radius: 14px;
  border: 1px dashed #cfd6c8;
  background: #f6f7f4;
  display: grid;
  place-items: center;
  overflow: hidden;
  font-size: 11px;
  color: var(--dl-muted);
}
.wish-cover-preview.filled {
  border-style: solid;
  border-color: #e3e7de;
}
.wish-cover-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.cover-clear-btn {
  position: absolute;
  top: 4px;
  right: 4px;
  width: 18px;
  height: 18px;
  border: 0;
  border-radius: 50%;
  background: rgba(15, 16, 14, 0.78);
  color: #fff;
  font-size: 12px;
  display: grid;
  place-items: center;
  cursor: pointer;
}

/* Price & Purchase Modals */
.banner-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.banner-copy > span {
  font-size: 14.5px;
  font-weight: 700;
  color: #fff;
}
.banner-copy > small {
  font-size: 11.5px;
  color: #9ba196;
}
.hero-unit-input {
  height: 46px;
}
.hero-unit-input :deep(.el-input__inner) {
  font-size: 19px;
  font-weight: 800;
}
.live-diff-bar {
  width: 100%;
  margin-top: 8px;
  padding: 8px 12px;
  border-radius: 12px;
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.live-diff-bar.drop { background: #e7f7ee; color: #1b7a50; }
.live-diff-bar.rise { background: #fff3e3; color: #b8620c; }
.diff-chip {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10px;
  font-weight: 700;
}

.history-banner {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}
.purchase-banner {
  display: grid;
  grid-template-columns: 1.3fr 1fr 0.9fr;
  gap: 12px;
}
.calc-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.calc-item span {
  font-size: 10.5px;
  color: #9ba196;
}
.calc-item strong {
  font-size: 19px;
  letter-spacing: -0.02em;
}
.calc-item b {
  font-size: 14px;
  color: #fff;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.history-chart-box {
  padding: 10px 10px 4px;
  border-radius: 14px;
  background: #fafbf8;
  border: 1px solid #ecefe8;
  margin-bottom: 12px;
}
.history-svg {
  width: 100%;
  height: auto;
  display: block;
}
.history-list {
  display: flex;
  flex-direction: column;
}
.history-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 11px 4px;
  border-bottom: 1px solid #f0f2ec;
}
.history-row:last-child {
  border-bottom: 0;
}
.history-row-left {
  display: flex;
  align-items: center;
  gap: 8px;
}
.history-row-left strong {
  font-size: 14.5px;
  color: var(--dl-text);
}
.mini-dark-pill {
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10px;
  font-weight: 700;
}
.history-row time {
  font-size: 11.5px;
  color: var(--dl-muted);
}
.small-loading {
  min-height: 110px;
  display: grid;
  place-items: center;
  color: var(--dl-muted);
  font-size: 12px;
}

.purchase-attachments {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.attachment-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.attachment-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  background: #eef1ea;
  border: 1px solid #dfe4da;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 600;
}
.attachment-chip button {
  width: 16px;
  height: 16px;
  border: 0;
  border-radius: 50%;
  background: #fff;
  color: var(--dl-danger);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.modal-footer-split {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.modal-live-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 14px;
  border-radius: 999px;
  background: var(--dl-black);
  color: #fff;
  font-size: 11.5px;
}
.modal-live-pill span { color: #9ba196; }
.modal-live-pill strong { color: var(--dl-lime); font-size: 13.5px; }
.dialog-footer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

/* Detail Drawer */
.drawer-header-inner {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-right: 12px;
}
.drawer-title-group {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.drawer-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.drawer-title-row strong {
  font-size: 18px;
  font-weight: 800;
  color: var(--dl-text);
}
.drawer-title-group > span {
  font-size: 11.5px;
  color: var(--dl-muted);
}
.mini-header-btn {
  height: 32px;
  padding: 0 13px;
  border-radius: 999px;
  border: 1px solid #dce0d6;
  background: #fff;
  color: var(--dl-text);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.mini-header-btn:hover {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: #fff;
}

.wish-detail-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.detail-card {
  background: #fff;
  border: 1px solid #eef0ea;
  border-radius: 20px;
  padding: 18px;
  box-shadow: 0 4px 16px rgba(15, 16, 14, 0.03);
}
.detail-hero-card {
  display: grid;
  grid-template-columns: 140px minmax(0, 1fr);
  gap: 18px;
  align-items: center;
}
.detail-cover {
  width: 140px;
  height: 140px;
  border-radius: 16px;
  overflow: hidden;
  background: #eff1eb;
  border: 1px solid #e6eae1;
  display: grid;
  place-items: center;
}
.detail-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.detail-cover-orb {
  width: 82px;
  height: 82px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.85);
  box-shadow: inset 0 0 0 12px rgba(183, 255, 60, 0.35);
  display: grid;
  place-items: center;
}
.detail-cover-orb strong { font-size: 26px; }
.detail-hero-copy {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
}
.detail-pills {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.detail-hero-copy h2 {
  margin: 0;
  font-size: 21px;
  line-height: 1.3;
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}
.detail-brand-model {
  margin: 0;
  font-size: 12.5px;
  color: var(--dl-muted);
}
.official-link-chip {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  border-radius: 999px;
  background: #eef6e3;
  color: #3d5f0b;
  font-size: 11.5px;
  font-weight: 700;
  text-decoration: none;
}
.official-link-chip:hover { background: #dff3c2; }

.detail-kpi-bar {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  background: var(--dl-black);
  color: #fff;
  border-radius: 18px;
  padding: 15px 4px;
}
.dkpi-item {
  padding: 0 16px;
  border-right: 1px solid rgba(255, 255, 255, 0.1);
  min-width: 0;
}
.dkpi-item:last-child { border-right: 0; }
.dkpi-item span { display: block; font-size: 11px; color: #9ba196; }
.dkpi-item strong { display: block; margin-top: 5px; font-size: 19px; white-space: nowrap; }
.dkpi-item strong.lime { color: var(--dl-lime); }
.dkpi-item strong.emerald { color: #4ce098; }
.dkpi-item strong.warn { color: #ffbe6b; }
.dkpi-item strong.muted { color: #9ba196; }
.dkpi-item small { display: block; margin-top: 4px; font-size: 10.5px; color: #7c8277; }

.detail-meta-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  margin: 0;
}
.detail-meta-grid > div {
  padding: 11px 13px;
  border-radius: 12px;
  background: #f6f7f4;
  border: 1px solid #ecefe8;
}
.detail-meta-grid dt { font-size: 11px; color: var(--dl-muted); }
.detail-meta-grid dd { margin: 5px 0 0; font-size: 13px; font-weight: 600; color: var(--dl-text); word-break: break-word; }
.detail-meta-grid dd.empty { color: #a3a99e; font-weight: 500; }

.notes-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.notes-card-head h3 { margin: 0; font-size: 14.5px; font-weight: 700; }
.notes-md-box {
  padding: 13px 15px;
  border-radius: 14px;
  background: #fafcf7;
  border: 1px solid #e7efda;
}
.dl-markdown {
  font-size: 13px;
  line-height: 1.7;
  color: var(--dl-text-secondary);
  word-break: break-word;
}
.dl-markdown :deep(p) { margin: 0 0 8px; }
.dl-markdown :deep(p:last-child) { margin-bottom: 0; }
.dl-markdown :deep(ul), .dl-markdown :deep(ol) { margin: 0 0 8px; padding-left: 18px; }
.dl-markdown :deep(code) { padding: 1px 6px; border-radius: 6px; background: #eef3e5; color: #2f4d08; font-family: var(--dl-font-mono); font-size: 11.5px; font-weight: 700; }
.dl-markdown :deep(blockquote) { margin: 6px 0; padding: 8px 12px; border-radius: 10px; background: #fff; border-left: 3px solid var(--dl-lime); color: var(--dl-text); }
.notes-empty {
  padding: 16px;
  border-radius: 12px;
  background: #f6f7f4;
  border: 1px dashed #d6ddd0;
  color: var(--dl-muted);
  font-size: 12px;
  text-align: center;
}

.drawer-footer-inner {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.drawer-footer-left, .drawer-footer-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

@media (max-width: 1160px) {
  .wish-kpi-strip { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px 0; }
  .kpi-cell:nth-child(2) { border-right: 0; }
  .wish-card-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
  .wish-row { grid-template-columns: minmax(210px, 1.8fr) 92px 100px 112px 84px 92px; }
  .wish-row > :nth-child(3) { display: none; }
}
@media (max-width: 760px) {
  .wish-kpi-strip, .detail-kpi-bar, .detail-hero-card, .dialog-grid, .history-banner, .purchase-banner, .wish-cover-row, .detail-meta-grid {
    grid-template-columns: 1fr;
  }
  .kpi-cell, .dkpi-item { border-right: 0; padding: 6px 16px; }
  .wish-toolbar-right { width: 100%; }
  .wish-search { flex: 1; width: auto; }
  .wish-card-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .wish-row { grid-template-columns: minmax(0, 1fr) 104px 86px; }
  .wish-row > :nth-child(2), .wish-row > :nth-child(3), .wish-row > :nth-child(4), .wish-row > :nth-child(6) { display: none; }
  .detail-cover { width: 100%; height: 180px; }
}
</style>
