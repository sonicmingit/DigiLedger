<template>
  <div class="page detail-page">
    <header class="detail-topbar">
      <div class="detail-crumb">
        <RouterLink class="back-pill" :to="{ name: 'assets', query: route.query }">← 物品中心</RouterLink>
        <template v-if="asset">
          <template v-for="category in categoryCrumbs" :key="category.id">
            <span class="crumb-sep" aria-hidden="true">/</span>
            <RouterLink class="crumb-cat crumb-link" :to="{ name: 'assets', query: { category_id: category.id } }">
              {{ category.name }}
            </RouterLink>
          </template>
          <template v-if="!categoryCrumbs.length">
            <span class="crumb-sep" aria-hidden="true">/</span>
            <span class="crumb-cat">{{ displayCategoryPath }}</span>
          </template>
          <span class="crumb-sep" aria-hidden="true">/</span>
          <span class="crumb-name">{{ asset.name }}</span>
        </template>
      </div>

      <div class="detail-actions">
        <button type="button" class="action-pill ghost" :disabled="!asset" @click="openRecordPrice">记录价格</button>
        <button
          type="button"
          class="action-pill ghost"
          :disabled="!canStartSale"
          :title="canStartSale ? '登记出售交易' : '主商品与配件均已出售，暂无可出售记录'"
          @click="openCreateSale"
        >
          出售向导
        </button>
        <button type="button" class="action-pill status-pill" :disabled="!asset" @click="statusDialog = true">
          <span class="status-dot" :class="statusToneClass" />
          变更状态
        </button>
        <button type="button" class="action-pill primary" :disabled="!asset" @click="edit">编辑物品</button>
      </div>
    </header>

    <AsyncState :loading="loading" :error="error" :empty="!asset" @retry="load">
      <template v-if="asset">
        <!-- Row 1: Locked Equal-Height Hero Card -->
        <section class="card hero-card" aria-label="物品档案概览">
          <div class="hero-media-col">
            <div class="product-visual">
              <button
                v-if="currentImage"
                type="button"
                class="product-image-button"
                :aria-label="`放大查看 ${asset.name} 的完整图片`"
                @click="openCoverPreview"
              >
                <img :src="currentImage" :alt="asset.name" />
                <span class="zoom-badge">查看原图</span>
              </button>
              <div v-else class="product-orbit"><strong>{{ initials(asset.name) }}</strong></div>
              <span class="photo-status-pill" :class="statusToneClass"><i />{{ asset.status }}</span>
            </div>
            <AssetImageThumbnails v-model="activeImageIndex" :images="assetImages" />

            <div class="warranty-box">
              <div class="warranty-head">
                <span>保修周期</span>
                <span class="warranty-badge" :class="warrantyInfo.tone">{{ warrantyInfo.badge }}</span>
              </div>
              <div class="warranty-track">
                <div class="warranty-fill" :class="warrantyInfo.tone" :style="{ width: `${warrantyInfo.percent}%` }" />
              </div>
              <div class="warranty-dates">
                <span>购入 <strong>{{ displayPurchaseDate }}</strong></span>
                <span>至 <strong>{{ displayWarrantyExpireDate }}</strong></span>
              </div>
            </div>
          </div>

          <div class="hero-info-col">
            <div class="hero-header-block">
              <div class="hero-eyebrow">
                <span class="category-pill" :style="categoryStyle">{{ displayCategoryPath }}</span>
                <span
                  v-for="tag in asset.tags || []"
                  :key="tag.id"
                  class="asset-tag"
                  :style="tagStyle(tag)"
                >
                  <span v-if="displayTagIcon(tag)" class="tag-icon">{{ displayTagIcon(tag) }}</span>{{ tag.name }}
                </span>
                <button v-if="!asset.tags?.length" type="button" class="asset-tag empty-btn" @click="edit">＋ 添加标签</button>
              </div>

              <h1 class="hero-title">{{ asset.name }}</h1>

              <div class="hero-subline">
                <span class="brand-model">
                  <strong>{{ brandLabel }}</strong>
                  <template v-if="asset.model"> · {{ asset.model }}</template>
                </span>
                <template v-if="displayRelatedLinks.length">
                  <span class="sub-dot">•</span>
                  <a
                    v-for="link in displayRelatedLinks"
                    :key="`${link.url}-${link.description || ''}`"
                    :href="link.url"
                    target="_blank"
                    rel="noreferrer"
                    class="official-link-chip"
                  >
                    {{ link.description || link.url }} ↗
                  </a>
                </template>
              </div>
            </div>

            <div class="hero-kpi-strip" aria-label="物品使用指标">
              <div class="hero-kpi-item">
                <span>总投入</span>
                <strong class="lime">{{ money(asset.totalInvest) }}</strong>
                <small>包含主商品、配件与服务</small>
              </div>
              <div class="hero-kpi-item">
                <span>日均成本</span>
                <strong>{{ money(asset.avgCostPerDay) }}</strong>
                <small>按当前使用天数折算</small>
              </div>
              <div class="hero-kpi-item">
                <span>使用天数</span>
                <strong>{{ safeNumber(asset.useDays) }} 天</strong>
                <small>{{ displayPurchaseDate !== '未填写' ? `${displayPurchaseDate} 购入起` : '从首次购买日期起算' }}</small>
              </div>
              <div class="hero-kpi-item">
                <span>出售净收入</span>
                <strong :class="safeNumber(asset.lastNetIncome) > 0 ? 'emerald' : 'muted'">{{ money(asset.lastNetIncome) }}</strong>
                <small>{{ saleRecords.length ? `已成交 ${saleRecords.length} 笔记录` : '暂无出售记录' }}</small>
              </div>
            </div>

            <dl class="meta-grid-4">
              <div class="meta-cell">
                <dt>购买平台</dt>
                <dd :class="{ empty: !displayPlatform }">{{ displayPlatform || '未填写' }}</dd>
              </div>
              <div class="meta-cell">
                <dt>购买数量</dt>
                <dd>{{ primaryPurchase?.quantity || 1 }} 件</dd>
              </div>
              <div class="meta-cell">
                <dt>序列号</dt>
                <dd :class="{ empty: !asset.serialNo }" :title="asset.serialNo || ''">{{ asset.serialNo || '未填写' }}</dd>
              </div>
              <div class="meta-cell">
                <dt>手动使用时间</dt>
                <dd :class="{ empty: !manualUseDuration }">{{ manualUseDuration || '未填写' }}</dd>
              </div>
            </dl>
          </div>
        </section>

        <!-- Row 2: Equal-Height 2-Column Bento (Structured Specs List + Markdown Notes) -->
        <section class="detail-bento-row" aria-label="配置规格与备注">
          <article class="card bento-card">
            <div class="section-head">
              <div class="section-title-group">
                <h3>配置规格</h3>
                <span v-if="parsedSpecItems.length" class="soft-pill lime">{{ parsedSpecItems.length }} 项参数</span>
              </div>
              <button type="button" class="text-link-btn" @click="edit">编辑规格</button>
            </div>

            <div v-if="parsedSpecItems.length" class="spec-list">
              <div
                v-for="(item, index) in parsedSpecItems"
                :key="`${item.label || 'raw'}-${index}`"
                class="spec-row"
                :class="{ unlabeled: !item.label }"
              >
                <span v-if="item.label" class="spec-key">{{ item.label }}</span>
                <span class="spec-val">{{ item.value }}</span>
              </div>
            </div>
            <div v-else class="bento-empty">
              <span>暂未填写配置规格，点击右上角「编辑规格」按参数列表录入。</span>
            </div>
          </article>

          <article class="card bento-card">
            <div class="section-head">
              <div class="section-title-group">
                <h3>备注</h3>
                <span class="soft-pill md">Markdown</span>
              </div>
              <button type="button" class="text-link-btn" @click="edit">编辑备注</button>
            </div>

            <div v-if="renderedNotesHtml" class="notes-md-shell">
              <div class="dl-markdown" v-html="renderedNotesHtml" />
            </div>
            <div v-else class="bento-empty">
              <span>暂无备注，支持使用 Markdown 记录购入渠道、优惠明细与使用心得。</span>
            </div>
          </article>
        </section>

        <!-- Row 3: Harmonized Predecessor Summary -->
        <AssetPredecessorSummary
          :predecessor="asset.predecessorAsset"
          :asset-id="asset.id"
          :upgrade-context="asset.upgradeContext"
          :current-purchase="primaryPurchase"
          @manage="managePredecessor"
          @preview="previewPredecessor"
        />
        <AssetPredecessorManageDialog
          v-if="asset"
          v-model="predecessorManageOpen"
          :asset="asset"
          :category-label="displayCategoryPath"
          @saved="load"
        />

        <!-- Row 4: Unified Tabbed Transaction Ledger (Purchase / Sale) -->
        <section class="card records-card" aria-label="交易记录">
          <div class="card-heading">
            <div class="ledger-title-bar">
              <h3>交易记录</h3>
              <div class="ledger-tabs" role="tablist" aria-label="交易记录切换">
                <button
                  type="button"
                  role="tab"
                  :aria-selected="activeLedgerTab === 'purchase'"
                  :class="{ active: activeLedgerTab === 'purchase' }"
                  @click="activeLedgerTab = 'purchase'"
                >
                  购买记录 <span class="tab-count">{{ purchaseRecords.length }}</span>
                </button>
                <button
                  type="button"
                  role="tab"
                  :aria-selected="activeLedgerTab === 'sale'"
                  :class="{ active: activeLedgerTab === 'sale' }"
                  @click="activeLedgerTab = 'sale'"
                >
                  出售记录 <span class="tab-count">{{ saleRecords.length }}</span>
                </button>
              </div>
            </div>

            <div class="ledger-actions">
              <button type="button" class="action-pill ghost sm" @click="openCreatePurchase">＋ 添加购买</button>
              <button
                type="button"
                class="action-pill ghost sm"
                :disabled="!canStartSale"
                :title="canStartSale ? '登记出售交易' : '主商品与配件均已出售，暂无可出售记录'"
                @click="openCreateSale"
              >
                ＋ 出售向导
              </button>
            </div>
          </div>

          <div v-if="activeLedgerTab === 'purchase'">
            <div v-if="purchaseRecords.length" class="purchase-type-tabs" role="tablist" aria-label="购买记录类型">
              <button
                v-for="tab in purchaseTypeTabs"
                :key="tab.value"
                type="button"
                role="tab"
                :aria-selected="purchaseTypeFilter === tab.value"
                :class="{ active: purchaseTypeFilter === tab.value }"
                @click="purchaseTypeFilter = tab.value"
              >
                {{ tab.label }} <span class="tab-count">{{ tab.count }}</span>
              </button>
            </div>
            <div v-if="displayPurchaseRecords.length" class="table-scroll">
              <table>
                <thead>
                  <tr>
                    <th>类型</th>
                    <th>名称</th>
                    <th>平台/卖家</th>
                    <th class="num">价格</th>
                    <th class="num">运费</th>
                    <th class="num">数量</th>
                    <th>购买日期</th>
                    <th>质保到期</th>
                    <th>商品链接</th>
                    <th>附件</th>
                    <th class="num">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="record in displayPurchaseRecords" :key="record.id || `${record.type}-${record.purchaseDate}`">
                    <td><span class="record-tag" :class="{ primary: record.type === 'PRIMARY', accessory: record.type === 'ACCESSORY' }">{{ typeLabel(record.type) }}</span></td>
                    <td>
                      <div class="purchase-name-cell">
                        <strong>{{ record.type === 'PRIMARY' ? asset.name : record.name || '未命名记录' }}</strong>
                        <span v-if="record.type !== 'PRIMARY' && record.brandName" class="purchase-brand-pill">
                          <DictIconBadge :icon="findBrand(record.brandId)?.icon" :name="record.brandName" :initial="findBrand(record.brandId)?.initial" kind="brand" size="xs" />
                          <span>{{ record.brandName }}</span>
                        </span>
                      </div>
                    </td>
                    <td>{{ record.platformName || record.seller || '—' }}</td>
                    <td class="num"><b>{{ money(record.price) }}</b></td>
                    <td class="num">{{ money(record.shippingCost) }}</td>
                    <td class="num">{{ record.quantity || 1 }}</td>
                    <td>{{ record.purchaseDate || '—' }}</td>
                    <td>{{ record.type === 'ACCESSORY' ? '—' : record.warrantyExpireDate || '—' }}</td>
                    <td><a v-if="record.productLink" :href="record.productLink" target="_blank" rel="noreferrer">查看商品</a><span v-else>—</span></td>
                    <td><button v-if="record.attachments?.length" type="button" class="attach-chip" @click="openAttachmentDialog(recordName(record), record.attachments)">附件 {{ record.attachments.length }}</button><span v-else>—</span></td>
                    <td class="num"><div class="row-actions end"><button type="button" class="text-button" @click="openEditPurchase(record)">编辑</button><button type="button" class="text-button danger" @click="confirmDeletePurchase(record)">删除</button></div></td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div v-else class="compact-empty">
              <div>
                <strong>暂无购买记录</strong>
                <p>添加主商品、配件或延保服务购买记录，自动核算物品总投入与日均成本。</p>
              </div>
              <button type="button" class="action-pill ghost sm" @click="openCreatePurchase">＋ 添加购买</button>
            </div>
          </div>

          <div v-else>
            <div v-if="saleRecords.length" class="table-scroll">
              <table class="sale-table">
                <thead>
                  <tr>
                    <th>类别</th>
                    <th>名称</th>
                    <th>出售日期</th>
                    <th>平台</th>
                    <th>买家</th>
                    <th class="num">售价</th>
                    <th class="num">费用</th>
                    <th class="num">净收入</th>
                    <th class="num">使用天数</th>
                    <th>成本指标</th>
                    <th>附件</th>
                    <th class="num">操作</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="record in saleRecords" :key="record.id">
                    <td><span class="record-tag sale" :class="record.saleScope === 'ASSET' ? 'sale-primary' : 'sale-accessory'">{{ record.saleScope === 'ASSET' ? '主商品' : '配件' }}</span></td>
                    <td><strong>{{ saleRecordName(record) }}</strong></td>
                    <td>{{ record.saleDate || '—' }}</td>
                    <td>{{ record.platformName || '—' }}</td>
                    <td>{{ record.buyer || '—' }}</td>
                    <td class="num"><b>{{ money(record.salePrice) }}</b></td>
                    <td class="num">{{ money(safeNumber(record.fee) + safeNumber(record.shippingCost) + safeNumber(record.otherCost)) }}</td>
                    <td class="num"><strong class="income">{{ money(record.netIncome) }}</strong></td>
                    <td class="num">{{ safeNumber(record.useDays) }} 天</td>
                    <td>
                      <div class="cost-metrics">
                        <strong :class="lossClass(record.lossAmount)">{{ lossText(record.lossAmount) }}</strong>
                        <span>日均 {{ money(record.dailyUsageCost) }} · 月均 {{ money(record.monthlyUsageCost) }}</span>
                      </div>
                    </td>
                    <td><button v-if="record.attachments?.length" type="button" class="attach-chip" @click="openAttachmentDialog(`出售记录 · ${asset.name}`, record.attachments)">附件 {{ record.attachments.length }}</button><span v-else>—</span></td>
                    <td class="num"><div class="row-actions end"><button type="button" class="text-button" @click="openEditSale(record)">编辑</button><button type="button" class="text-button danger" @click="confirmDeleteSale(record)">删除</button></div></td>
                  </tr>
                </tbody>
              </table>
            </div>
            <div v-else class="compact-empty">
              <div>
                <strong>暂无出售记录</strong>
                <p>当主商品或任意配件闲置转手时，通过「出售向导」自动核算回血净收入与日均使用成本。</p>
              </div>
              <button type="button" class="action-pill ghost sm" :disabled="!canStartSale" @click="openCreateSale">启动出售向导</button>
            </div>
          </div>
        </section>

        <!-- Row 5: Conditional Price History Panel (hidden when 0 observations; dialog stays mounted) -->
        <AssetPriceHistoryPanel
          ref="priceHistoryPanel"
          :asset-id="asset.id"
          :asset-name="asset.name"
          :platforms="platforms"
          :refresh-trigger="priceHistoryRefreshKey"
          @preview-attachments="openAttachmentDialog"
        />
      </template>
    </AsyncState>

    <el-dialog v-model="coverPreviewOpen" :title="asset ? `${asset.name} · 物品图片` : '物品图片'" width="min(960px, calc(100vw - 32px))" class="dl-dialog cover-image-dialog" align-center destroy-on-close>
      <div class="cover-image-stage" @keydown.left.prevent="turnImage(-1)" @keydown.right.prevent="turnImage(1)">
        <img v-if="currentImage" :src="currentImage" :alt="`${asset?.name} · 第 ${activeImageIndex + 1} 张图片`" />
        <template v-if="assetImages.length > 1">
          <button type="button" class="gallery-step previous" aria-label="上一张" @click="turnImage(-1)">‹</button>
          <button type="button" class="gallery-step next" aria-label="下一张" @click="turnImage(1)">›</button>
        </template>
      </div>
      <AssetImageThumbnails v-model="activeImageIndex" :images="assetImages" class="gallery-dialog-thumbnails" />
    </el-dialog>

    <AssetPreviewDialog v-model="predecessorPreviewOpen" :asset-id="predecessorPreviewId" :category-label="displayCategoryPath" />

    <!-- 变更物品状态弹窗 -->
    <el-dialog v-model="statusDialog" title="变更物品状态" width="min(480px, calc(100vw - 24px))" class="dl-dialog" align-center>
      <div class="modal-stack">
        <div v-if="asset" class="dl-modal-banner">
          <div class="banner-copy">
            <span>{{ asset.name }}</span>
            <small>当前状态：<strong>{{ asset.status }}</strong></small>
          </div>
        </div>

        <div class="status-option-list" role="radiogroup" aria-label="选择新状态">
          <button
            v-for="item in statusOptions"
            :key="item.value"
            type="button"
            class="status-option-card"
            :class="{ active: nextStatus === item.value }"
            @click="nextStatus = item.value"
          >
            <span class="status-dot" :class="item.tone" />
            <div class="status-option-copy">
              <strong>{{ item.value }}</strong>
              <small>{{ item.desc }}</small>
            </div>
            <span class="status-check">{{ nextStatus === item.value ? '✓' : '' }}</span>
          </button>
        </div>
      </div>
      <template #footer>
        <div class="dialog-footer-actions">
          <button type="button" class="dl-btn-cancel" @click="statusDialog = false">取消</button>
          <button type="button" class="dl-btn-save" :disabled="saving" @click="saveStatus">
            {{ saving ? '保存中…' : '确认变更' }}
          </button>
        </div>
      </template>
    </el-dialog>

    <!-- 添加 / 编辑购买记录弹窗 -->
    <el-dialog v-model="purchaseDialog" :title="purchase.id ? '编辑购买记录' : '添加购买记录'" width="min(740px, calc(100vw - 24px))" class="dl-dialog" align-center>
      <el-form label-position="top" class="dialog-form modal-stack">
        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">01</span>
            <strong>交易基础信息</strong>
            <div class="seg-toggle" role="radiogroup" aria-label="购买类型">
              <button type="button" :class="{ active: purchase.type === 'PRIMARY' }" @click="purchase.type = 'PRIMARY'">主商品</button>
              <button type="button" :class="{ active: purchase.type === 'ACCESSORY' }" @click="purchase.type = 'ACCESSORY'">配件</button>
              <button type="button" :class="{ active: purchase.type === 'SERVICE' }" @click="purchase.type = 'SERVICE'">服务</button>
            </div>
          </div>

          <div class="dialog-grid">
            <el-form-item label="名称">
              <el-input v-model="purchase.name" :placeholder="purchase.type === 'PRIMARY' ? asset?.name : '配件或服务名称'" :disabled="purchase.type === 'PRIMARY'" />
            </el-form-item>
            <el-form-item v-if="purchase.type !== 'PRIMARY'" label="品牌（选填）">
              <QuickBrandSelect v-model="purchase.brandId" :brands="brands" @created="addBrand" />
            </el-form-item>
            <el-form-item label="购买日期">
              <el-date-picker v-model="purchase.purchaseDate" value-format="YYYY-MM-DD" placeholder="请选择购买日期" :shortcuts="dateShortcuts" />
            </el-form-item>
            <el-form-item label="平台">
              <el-select v-model="purchase.platformId" clearable filterable placeholder="请选择平台">
                <template v-if="findPlatform(purchase.platformId)" #prefix>
                  <DictIconBadge :icon="findPlatform(purchase.platformId)?.icon" :name="findPlatform(purchase.platformId)?.name" kind="platform" size="xs" />
                </template>
                <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id">
                  <span class="dl-icon-option">
                    <DictIconBadge :icon="p.icon" :name="p.name" kind="platform" size="xs" />
                    <span>{{ p.name }}</span>
                  </span>
                </el-option>
              </el-select>
            </el-form-item>
            <el-form-item label="卖家 / 店铺">
              <el-input v-model="purchase.seller" placeholder="选填，如官方旗舰店" />
            </el-form-item>
          </div>
          <el-form-item label="商品链接" style="margin-bottom: 0">
            <el-input v-model="purchase.productLink" placeholder="https:// 订单页或商品链接（选填）" />
          </el-form-item>
        </div>

        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">02</span>
            <strong>金额与质保</strong>
          </div>

          <div class="dialog-grid-3">
            <el-form-item label="金额" :style="purchase.type === 'ACCESSORY' ? 'margin-bottom:0' : ''">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="purchase.price" :min="0" :precision="2" :controls="false" placeholder="0.00" />
              </div>
            </el-form-item>
            <el-form-item label="运费" :style="purchase.type === 'ACCESSORY' ? 'margin-bottom:0' : ''">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="purchase.shippingCost" :min="0" :precision="2" :controls="false" placeholder="0.00" />
              </div>
            </el-form-item>
            <el-form-item label="数量" :style="purchase.type === 'ACCESSORY' ? 'margin-bottom:0' : ''">
              <div class="dl-unit-input">
                <el-input-number v-model="purchase.quantity" :min="1" :precision="0" :controls="false" placeholder="1" />
                <span class="unit-affix">件</span>
              </div>
            </el-form-item>
          </div>

          <div v-if="purchase.type !== 'ACCESSORY'" class="dialog-grid">
            <el-form-item label="质保月数" style="margin-bottom: 0">
              <div class="dl-unit-input">
                <el-input-number v-model="purchase.warrantyMonths" :min="0" :precision="0" :controls="false" placeholder="12" />
                <span class="unit-affix">个月</span>
              </div>
            </el-form-item>
            <el-form-item label="质保到期" style="margin-bottom: 0">
              <el-date-picker v-model="purchase.warrantyExpireDate" value-format="YYYY-MM-DD" clearable placeholder="请选择质保到期日" :shortcuts="dateShortcuts" />
            </el-form-item>
          </div>
        </div>

        <div class="dl-modal-card">
          <div class="modal-card-head">
            <span class="dl-step-badge">03</span>
            <strong>备注与购买凭证</strong>
          </div>
          <el-form-item label="备注">
            <el-input v-model="purchase.notes" type="textarea" :rows="2" placeholder="记录订单号、优惠拆解或补充说明（选填）" />
          </el-form-item>
          <el-form-item label="附件" style="margin-bottom: 0">
            <div class="attachment-editor">
              <AttachmentDropzone compact label="上传订单或发票附件" hint="拖拽、点击或直接 Ctrl+V 粘贴截图" @files="uploadPurchaseAttachments" />
              <span v-for="(item, index) in purchase.attachments || []" :key="`${item}-${index}`" class="attachment-chip">
                附件 {{ index + 1 }}
                <button type="button" @click="removeAttachment(purchase, item)">×</button>
              </span>
            </div>
          </el-form-item>
        </div>
      </el-form>

      <template #footer>
        <div class="modal-footer-split">
          <div class="modal-live-pill">
            <span>本次支出合计</span>
            <strong>{{ money(purchaseDialogTotal) }}</strong>
          </div>
          <div class="dialog-footer-actions">
            <button type="button" class="dl-btn-cancel" @click="purchaseDialog = false">取消</button>
            <button type="button" class="dl-btn-save" :disabled="saving" @click="savePurchase">
              {{ saving ? '保存中…' : '保存记录' }}
            </button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- 出售向导 / 编辑出售记录弹窗 -->
    <el-dialog v-model="sellDialog" :title="sale.id ? '编辑出售记录' : '出售向导'" width="min(740px, calc(100vw - 24px))" class="dl-dialog" align-center>
      <div class="modal-stack">
        <div class="dl-modal-banner sale-calc-banner">
          <div class="calc-item">
            <span>预计回血净收入</span>
            <strong>{{ money(saleEstimatedNetIncome) }}</strong>
          </div>
          <div class="calc-item">
            <span>出售金额</span>
            <b>{{ money(sale.salePrice) }}</b>
          </div>
          <div class="calc-item">
            <span>总扣费（手续费 + 运费 + 其他）</span>
            <b>{{ money(saleEstimatedFees) }}</b>
          </div>
        </div>

        <el-form label-position="top" class="dialog-form modal-stack">
          <div class="dl-modal-card">
            <div class="modal-card-head">
              <span class="dl-step-badge">01</span>
              <strong>出售对象与成交渠道</strong>
              <div class="seg-toggle" role="radiogroup" aria-label="出售范围">
                <button type="button" :disabled="!canEditAsMain" :class="{ active: sale.saleScope === 'ASSET' }" @click="canEditAsMain && (sale.saleScope = 'ASSET')">主商品</button>
                <button type="button" :disabled="!availableAccessories.length" :class="{ active: sale.saleScope === 'ACCESSORY' }" @click="availableAccessories.length && (sale.saleScope = 'ACCESSORY')">配件</button>
              </div>
            </div>

            <el-form-item v-if="sale.saleScope === 'ACCESSORY'" label="关联配件">
              <el-select v-model="sale.purchaseId" clearable placeholder="请选择要出售的配件">
                <el-option v-for="p in availableAccessories" :key="p.id" :label="recordName(p)" :value="p.id" />
              </el-select>
            </el-form-item>

            <div class="dialog-grid-3">
              <el-form-item label="出售日期" style="margin-bottom: 0">
                <el-date-picker v-model="sale.saleDate" value-format="YYYY-MM-DD" placeholder="请选择出售日期" :shortcuts="dateShortcuts" />
              </el-form-item>
              <el-form-item label="出售平台" style="margin-bottom: 0">
                <el-select v-model="sale.platformId" clearable filterable placeholder="请选择平台">
                  <template v-if="findPlatform(sale.platformId)" #prefix>
                    <DictIconBadge :icon="findPlatform(sale.platformId)?.icon" :name="findPlatform(sale.platformId)?.name" kind="platform" size="xs" />
                  </template>
                  <el-option v-for="p in platforms" :key="p.id" :label="p.name" :value="p.id">
                    <span class="dl-icon-option">
                      <DictIconBadge :icon="p.icon" :name="p.name" kind="platform" size="xs" />
                      <span>{{ p.name }}</span>
                    </span>
                  </el-option>
                </el-select>
              </el-form-item>
              <el-form-item label="买家（选填）" style="margin-bottom: 0">
                <el-input v-model="sale.buyer" placeholder="闲鱼昵称或买家说明" />
              </el-form-item>
            </div>
          </div>

          <div class="dl-modal-card">
            <div class="modal-card-head">
              <span class="dl-step-badge">02</span>
              <strong>成交金额与各项费用</strong>
            </div>

            <el-form-item label="出售金额">
              <div class="dl-unit-input sale-hero-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="sale.salePrice" :min="0" :precision="2" :controls="false" placeholder="0.00" />
              </div>
            </el-form-item>

            <div class="dialog-grid-3">
              <el-form-item label="手续费" style="margin-bottom: 0">
                <div class="dl-unit-input">
                  <span class="unit-affix">¥</span>
                  <el-input-number v-model="sale.fee" :min="0" :precision="2" :controls="false" placeholder="0.00" />
                </div>
              </el-form-item>
              <el-form-item label="运费" style="margin-bottom: 0">
                <div class="dl-unit-input">
                  <span class="unit-affix">¥</span>
                  <el-input-number v-model="sale.shippingCost" :min="0" :precision="2" :controls="false" placeholder="0.00" />
                </div>
              </el-form-item>
              <el-form-item label="其他费用" style="margin-bottom: 0">
                <div class="dl-unit-input">
                  <span class="unit-affix">¥</span>
                  <el-input-number v-model="sale.otherCost" :min="0" :precision="2" :controls="false" placeholder="0.00" />
                </div>
              </el-form-item>
            </div>
          </div>

          <div class="dl-modal-card">
            <div class="modal-card-head">
              <span class="dl-step-badge">03</span>
              <strong>备注与成交凭证</strong>
            </div>
            <el-form-item label="备注">
              <el-input v-model="sale.notes" type="textarea" :rows="2" placeholder="记录成色描述、快递单号或回款说明（选填）" />
            </el-form-item>
            <el-form-item label="附件" style="margin-bottom: 0">
              <div class="attachment-editor">
                <AttachmentDropzone compact label="上传成交或回款截图" hint="拖拽、点击或直接 Ctrl+V 粘贴截图" @files="uploadSaleAttachments" />
                <span v-for="(item, index) in sale.attachments || []" :key="`${item}-${index}`" class="attachment-chip">
                  附件 {{ index + 1 }}
                  <button type="button" @click="removeAttachment(sale, item)">×</button>
                </span>
              </div>
            </el-form-item>
          </div>
        </el-form>
      </div>

      <template #footer>
        <div class="modal-footer-split">
          <div class="modal-live-pill">
            <span>预计净收入</span>
            <strong>{{ money(saleEstimatedNetIncome) }}</strong>
          </div>
          <div class="dialog-footer-actions">
            <button type="button" class="dl-btn-cancel" @click="sellDialog = false">取消</button>
            <button type="button" class="dl-btn-save" :disabled="saving" @click="saveSale">
              {{ saving ? '保存中…' : '保存出售' }}
            </button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- 附件查看器弹窗 -->
    <el-dialog v-model="attachmentDialog.visible" :title="attachmentDialog.title" width="min(780px, calc(100vw - 24px))" class="dl-dialog" align-center @closed="resetAttachmentDialog">
      <div v-if="attachmentDialog.items.length" class="dl-modal-card attachment-viewer">
        <aside class="attachment-list">
          <button
            v-for="(item, index) in attachmentDialog.items"
            :key="`${item}-${index}`"
            class="attachment-list-item"
            :class="{ active: index === attachmentDialog.activeIndex }"
            @click="attachmentDialog.activeIndex = index"
          >
            <span>{{ isImageAttachment(item) ? '图片' : '文件' }}</span>
            <strong>附件 {{ index + 1 }}</strong>
          </button>
        </aside>
        <div class="attachment-preview">
          <el-image
            v-if="currentAttachment && isImageAttachment(currentAttachment)"
            :src="currentAttachmentUrl"
            :preview-src-list="attachmentPreviewList"
            fit="contain"
            class="preview-image"
          />
          <iframe v-else-if="currentAttachmentUrl" :src="currentAttachmentUrl" class="preview-frame" title="附件预览" />
          <div v-else class="inline-empty">暂无可预览附件</div>
        </div>
      </div>
      <div v-else class="dl-modal-card inline-empty">暂无附件</div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import {
  createPurchase,
  deletePurchase,
  deleteSale,
  fetchAsset,
  sellAsset,
  updateAssetStatus,
  updatePurchase,
  updateSale,
  type SellPayload
} from '@/api/assets'
import { uploadFile } from '@/api/files'
import { fetchBrands, fetchCategories, fetchPlatforms } from '@/api/settings'
import type { AssetDetail, AssetStatus, BrandItem, CategoryNode, PlatformItem, PurchaseRecord, SaleRecord, TagItem } from '@/types'
import { useWorkspaceStore } from '@/stores/workspace'
import AsyncState from '@/components/AsyncState.vue'
import AttachmentDropzone from '@/components/AttachmentDropzone.vue'
import AssetPredecessorSummary from '@/components/AssetPredecessorSummary.vue'
import AssetPredecessorManageDialog from '@/components/AssetPredecessorManageDialog.vue'
import AssetPriceHistoryPanel from '@/components/AssetPriceHistoryPanel.vue'
import AssetPreviewDialog from '@/components/AssetPreviewDialog.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import QuickBrandSelect from '@/components/QuickBrandSelect.vue'
import { primaryPurchaseRecord } from '@/utils/predecessor'
import AssetImageThumbnails from '@/components/AssetImageThumbnails.vue'
import { parseSpecItems } from '@/utils/specifications'
import { renderSafeMarkdown } from '@/utils/markdown'

type EditablePurchase = PurchaseRecord & { assetId?: number }
type EditableSale = SellPayload & { id?: number; attachments: string[] }

const route = useRoute()
const workspace = useWorkspaceStore()
const asset = ref<AssetDetail>()
const categories = ref<CategoryNode[]>([])
const platforms = ref<PlatformItem[]>([])
const brands = ref<BrandItem[]>([])
const findPlatform = (id?: number) => platforms.value.find((item) => item.id === id)
const findBrand = (id?: number) => brands.value.find((item) => item.id === id)
function addBrand(brand: BrandItem) {
  brands.value = [...brands.value, brand].sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'))
}
const loading = ref(true)
const error = ref('')
const saving = ref(false)
const statusDialog = ref(false)
const coverPreviewOpen = ref(false)
const activeImageIndex = ref(0)
const assetImages = computed(() => asset.value?.imageUrls?.length
  ? asset.value.imageUrls
  : asset.value?.coverImageUrl ? [asset.value.coverImageUrl] : [])
const currentImage = computed(() => assetImages.value[activeImageIndex.value])
const predecessorPreviewOpen = ref(false)
const predecessorPreviewId = ref<number>()
const predecessorManageOpen = ref(false)
const priceHistoryPanel = ref<{ openCreate: () => void; reload: () => Promise<void> }>()
const priceHistoryRefreshKey = ref(0)
const activeLedgerTab = ref<'purchase' | 'sale'>('purchase')
const purchaseTypeFilter = ref<'ALL' | 'PRIMARY' | 'ACCESSORY' | 'SERVICE'>('ALL')
let loadId = 0

function previewPredecessor(id: number) { predecessorPreviewId.value = id; predecessorPreviewOpen.value = true }
function openRecordPrice() { priceHistoryPanel.value?.openCreate() }

const purchaseDialog = ref(false)
const sellDialog = ref(false)
const statusOptions: Array<{ value: AssetStatus; tone: string; desc: string }> = [
  { value: '使用中', tone: 'tone-active', desc: '正常服役使用中，持续累计使用天数与日均成本' },
  { value: '已闲置', tone: 'tone-idle', desc: '暂时收纳闲置，仍在库中保留资产记录' },
  { value: '待出售', tone: 'tone-warn', desc: '计划回血转手，可通过出售向导登记成交' },
  { value: '已出售', tone: 'tone-sold', desc: '已完成转手，建议同时补齐出售成交明细' },
  { value: '已丢弃', tone: 'tone-discarded', desc: '报废或遗失；变更后将清理关联出售记录' }
]
const nextStatus = ref<AssetStatus>('使用中')
const today = () => new Date().toISOString().slice(0, 10)
const dateShortcuts = [{ text: '今天', value: () => new Date() }]
const blankPurchase = (): EditablePurchase => ({ type: 'ACCESSORY', name: '', brandId: undefined, price: 0, shippingCost: 0, quantity: 1, purchaseDate: today(), attachments: [] })
const blankSale = (): EditableSale => ({ saleScope: 'ASSET', salePrice: 0, saleDate: today(), buyer: '', fee: 0, shippingCost: 0, otherCost: 0, attachments: [], notes: '' })
const purchase = reactive<EditablePurchase>(blankPurchase())
const sale = reactive<EditableSale>(blankSale())
const editingSaleScope = ref<'ASSET' | 'ACCESSORY'>()
const editingSalePurchaseId = ref<number>()
const purchaseDialogTotal = computed(() => safeNumber(purchase.price) + safeNumber(purchase.shippingCost))
const saleEstimatedFees = computed(() => safeNumber(sale.fee) + safeNumber(sale.shippingCost) + safeNumber(sale.otherCost))
const saleEstimatedNetIncome = computed(() => safeNumber(sale.salePrice) - saleEstimatedFees.value)

const primaryPurchase = computed(() => primaryPurchaseRecord(asset.value?.purchases))
const displayPurchaseDate = computed(() => asset.value?.purchaseDate || primaryPurchase.value?.purchaseDate || '未填写')
const displayWarrantyExpireDate = computed(() => primaryPurchase.value?.warrantyExpireDate || '未填写')
const displayPlatform = computed(() => {
  const platform = primaryPurchase.value?.platformName?.trim()
  const seller = primaryPurchase.value?.seller?.trim()
  if (platform && seller && platform !== seller) return `${platform} · ${seller}`
  return platform || seller || ''
})

const warrantyInfo = computed(() => {
  const expireRaw = primaryPurchase.value?.warrantyExpireDate
  const startRaw = asset.value?.purchaseDate || primaryPurchase.value?.purchaseDate
  if (!expireRaw) {
    return { badge: '未填质保', tone: 'neutral', percent: 0 }
  }
  const dayMs = 86400000
  const now = new Date()
  const todayUtc = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate())
  const parseUtc = (str: string) => {
    const [y, m, d] = str.split('-').map(Number)
    return y && m && d ? Date.UTC(y, m - 1, d) : NaN
  }
  const expireUtc = parseUtc(expireRaw)
  if (!Number.isFinite(expireUtc)) return { badge: '未填质保', tone: 'neutral', percent: 0 }
  const remainingDays = Math.ceil((expireUtc - todayUtc) / dayMs)
  if (remainingDays < 0) {
    return { badge: `已过保 ${Math.abs(remainingDays)} 天`, tone: 'expired', percent: 0 }
  }
  const startUtc = startRaw ? parseUtc(startRaw) : NaN
  let percent = 100
  if (Number.isFinite(startUtc) && expireUtc > startUtc) {
    const totalDays = Math.max(1, Math.round((expireUtc - startUtc) / dayMs))
    percent = Math.max(4, Math.min(100, Math.round((remainingDays / totalDays) * 100)))
  }
  if (remainingDays === 0) return { badge: '今日到期', tone: 'warning', percent: 5 }
  if (remainingDays <= 30) return { badge: `在保 · 剩 ${remainingDays} 天`, tone: 'warning', percent }
  return { badge: `在保 · 剩 ${remainingDays} 天`, tone: 'active', percent }
})

const statusToneClass = computed(() => {
  switch (asset.value?.status) {
    case '使用中': return 'tone-active'
    case '待出售': return 'tone-warn'
    case '已闲置': return 'tone-idle'
    case '已出售': return 'tone-sold'
    case '已丢弃': return 'tone-discarded'
    default: return 'tone-active'
  }
})

const parsedSpecItems = computed(() => parseSpecItems(asset.value?.specifications, asset.value?.specItems))
const renderedNotesHtml = computed(() => renderSafeMarkdown(asset.value?.notes))

const displayRelatedLinks = computed(() => [
  ...(primaryPurchase.value?.productLink ? [{ url: primaryPurchase.value.productLink, description: '购买链接' }] : []),
  ...(asset.value?.relatedLinks || [])
])
const manualUseDuration = computed(() => {
  const total = asset.value?.manualUseMonths || 0
  if (!total) return ''
  const years = Math.floor(total / 12)
  const months = total % 12
  return `${years ? `${years} 年` : ''}${months ? `${months} 个月` : ''}`
})
const purchaseRecords = computed(() => [...(asset.value?.purchases || [])].sort((a, b) => dateValue(a.purchaseDate) - dateValue(b.purchaseDate)))
const saleRecords = computed(() => [...(asset.value?.sales || [])].sort((a, b) => dateValue(a.saleDate) - dateValue(b.saleDate)))
const hasAssetSale = computed(() => saleRecords.value.some(record => record.saleScope === 'ASSET'))
const soldAccessoryIds = computed(() => new Set(
  saleRecords.value
    .filter(record => record.saleScope === 'ACCESSORY' && record.purchaseId != null)
    .map(record => record.purchaseId!)
))
const accessoryPurchases = computed(() => purchaseRecords.value.filter(record => record.type === 'ACCESSORY' && record.id != null))
const unsoldAccessories = computed(() => accessoryPurchases.value.filter(record => !soldAccessoryIds.value.has(record.id!)))
const availableAccessories = computed(() => accessoryPurchases.value.filter(
  record => !soldAccessoryIds.value.has(record.id!) || (sale.id != null && editingSalePurchaseId.value === record.id)
))
const canSellMain = computed(() => Boolean(asset.value && asset.value.status !== '已丢弃' && !hasAssetSale.value))
const canEditAsMain = computed(() => canSellMain.value || (sale.id != null && editingSaleScope.value === 'ASSET'))
const canStartSale = computed(() => Boolean(asset.value && (canSellMain.value || unsoldAccessories.value.length > 0)))
const brandLabel = computed(() => asset.value?.brand?.alias || asset.value?.brand?.name || asset.value?.brandName || '未填品牌')

const findCategoryPath = (nodes: CategoryNode[], id: number, parents: CategoryNode[] = []): CategoryNode[] | undefined => {
  for (const node of nodes) {
    const current = [...parents, node]
    if (node.id === id) return current
    const childPath = findCategoryPath(node.children || [], id, current)
    if (childPath) return childPath
  }
}
const categoryCrumbs = computed(() => {
  const categoryId = asset.value?.categoryId
  if (!categoryId) return []
  const path = findCategoryPath(categories.value, categoryId)
  if (path) return path
  return asset.value?.categoryPath ? [{ id: categoryId, name: asset.value.categoryPath }] : []
})
const displayCategoryPath = computed(() =>
  categoryCrumbs.value.map(category => category.name).join(' / ') || asset.value?.categoryPath || '未分类'
)
const categoryStyle = computed(() => colorStyle(seedColor(asset.value?.categoryId || displayCategoryPath.value.length)))

const safeNumber = (value: unknown) => { const parsed = Number(value); return Number.isFinite(parsed) ? parsed : 0 }
const money = (value: unknown = 0) => `¥ ${safeNumber(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
const initials = (name: string) => name.slice(0, 2)
const typeLabel = (type: string) => ({ PRIMARY: '主商品', ACCESSORY: '配件', SERVICE: '服务' }[type] || type)
const dateValue = (date?: string) => date ? new Date(date).getTime() : 0
const purchaseTypeOrder: Record<string, number> = { PRIMARY: 0, ACCESSORY: 1, SERVICE: 2 }
// 默认按 主商品 → 配件 → 服务 分组，组内按购买日期倒序
const sortedPurchaseRecords = computed(() => [...purchaseRecords.value].sort((a, b) =>
  (purchaseTypeOrder[a.type] ?? 9) - (purchaseTypeOrder[b.type] ?? 9) || dateValue(b.purchaseDate) - dateValue(a.purchaseDate)))
const displayPurchaseRecords = computed(() => purchaseTypeFilter.value === 'ALL'
  ? sortedPurchaseRecords.value
  : sortedPurchaseRecords.value.filter(record => record.type === purchaseTypeFilter.value))
const purchaseTypeTabs = computed(() => [
  { value: 'ALL' as const, label: '全部', count: purchaseRecords.value.length },
  { value: 'PRIMARY' as const, label: '主商品', count: purchaseRecords.value.filter(r => r.type === 'PRIMARY').length },
  { value: 'ACCESSORY' as const, label: '配件', count: purchaseRecords.value.filter(r => r.type === 'ACCESSORY').length },
  { value: 'SERVICE' as const, label: '服务', count: purchaseRecords.value.filter(r => r.type === 'SERVICE').length }
])
const recordName = (record: PurchaseRecord) => record.type === 'PRIMARY' ? asset.value?.name || '主商品' : record.name || '未命名记录'
const saleRecordName = (record: SaleRecord) => {
  if (record.saleScope === 'ASSET') return asset.value?.name || '主商品'
  return asset.value?.purchases?.find(purchase => purchase.id === record.purchaseId)?.name || '未命名配件'
}
const lossText = (value: unknown) => { const amount = safeNumber(value); return amount > 0 ? `亏损 ${money(amount)}` : amount < 0 ? `收益 ${money(Math.abs(amount))}` : '持平' }
const lossClass = (value: unknown) => safeNumber(value) > 0 ? 'loss' : safeNumber(value) < 0 ? 'gain' : 'neutral'

const palette = ['#b7ff3c', '#8be9d1', '#ffd166', '#b8c7ff', '#ffb7d5', '#c8f7a1']
function seedColor(seed: number) { return palette[Math.abs(seed) % palette.length] }
function colorStyle(color: string) {
  return { backgroundColor: `${color}55`, borderColor: `${color}99`, color: '#171915' }
}
function tagStyle(tag: TagItem) {
  return colorStyle(tag.color || seedColor(tag.id))
}
function displayTagIcon(tag: TagItem) {
  const icon = tag.icon?.trim()
  if (!icon || /^(mdi|el|lucide)-/i.test(icon)) return ''
  return icon
}

async function load() {
  const current = ++loadId
  const id = Number(route.params.id)
  loading.value = true
  error.value = ''
  asset.value = undefined
  activeImageIndex.value = 0
  coverPreviewOpen.value = false
  predecessorPreviewOpen.value = false
  try {
    const [detail, dictionary, platformList, brandList] = await Promise.all([
      fetchAsset(id),
      fetchCategories().catch(() => [] as CategoryNode[]),
      fetchPlatforms().catch(() => [] as PlatformItem[]),
      fetchBrands().catch(() => [] as BrandItem[])
    ])
    if (current !== loadId) return
    asset.value = detail
    categories.value = dictionary
    platforms.value = platformList
    brands.value = brandList
    nextStatus.value = asset.value.status
    priceHistoryRefreshKey.value++
  } catch (e) {
    if (current === loadId) error.value = (e as Error).message
  } finally {
    if (current === loadId) loading.value = false
  }
}

function edit() { if (asset.value) workspace.openAssetEditor(asset.value) }
function managePredecessor() { predecessorManageOpen.value = true }
function openCoverPreview() { if (currentImage.value) coverPreviewOpen.value = true }
function turnImage(direction: number) {
  const count = assetImages.value.length
  if (count > 1) activeImageIndex.value = (activeImageIndex.value + direction + count) % count
}

async function execute(task: () => Promise<unknown>, done: () => void, message = '操作已保存') {
  saving.value = true
  try {
    await task()
    ElMessage.success(message)
    done()
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}
const saveStatus = () => asset.value && execute(() => updateAssetStatus(asset.value!.id, nextStatus.value), () => { statusDialog.value = false })

function openCreatePurchase() {
  Object.assign(purchase, blankPurchase())
  purchaseDialog.value = true
}
function openEditPurchase(record: PurchaseRecord) {
  Object.assign(purchase, blankPurchase(), { ...record, attachments: [...(record.attachments || [])] })
  purchaseDialog.value = true
}
function purchasePayload() {
  return {
    ...purchase,
    brandId: purchase.type === 'PRIMARY' ? undefined : purchase.brandId || undefined,
    warrantyMonths: purchase.type === 'ACCESSORY' ? undefined : purchase.warrantyMonths,
    warrantyExpireDate: purchase.type === 'ACCESSORY' ? undefined : purchase.warrantyExpireDate,
    assetId: asset.value!.id,
    name: purchase.type === 'PRIMARY' ? undefined : purchase.name || undefined,
    attachments: [...(purchase.attachments || [])]
  }
}
const savePurchase = () => {
  if (!asset.value) return
  const payload = purchasePayload()
  if (!payload.price && payload.price !== 0) {
    ElMessage.warning('请填写购买金额')
    return
  }
  const task = purchase.id ? () => updatePurchase(purchase.id!, payload) : () => createPurchase(payload)
  return execute(task, () => { purchaseDialog.value = false; activeLedgerTab.value = 'purchase' }, '购买记录已保存')
}
async function confirmDeletePurchase(record: PurchaseRecord) {
  if (!record.id) return
  try {
    await dlConfirm({
      title: '删除购买记录',
      message: '确认删除该购买记录？',
      detail: '删除后会重新计算物品投入与日均成本，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
  } catch { return }
  await execute(() => deletePurchase(record.id!), () => undefined, '购买记录已删除')
}

function openCreateSale() {
  if (!canStartSale.value) {
    ElMessage.warning('主商品与配件均已出售，暂无可出售记录')
    return
  }
  editingSaleScope.value = undefined
  editingSalePurchaseId.value = undefined
  const initialScope = canSellMain.value ? 'ASSET' : 'ACCESSORY'
  Object.assign(sale, blankSale(), {
    saleScope: initialScope,
    purchaseId: initialScope === 'ACCESSORY' ? unsoldAccessories.value[0]?.id : undefined
  })
  sellDialog.value = true
}
function openEditSale(record: SaleRecord) {
  editingSaleScope.value = record.saleScope
  editingSalePurchaseId.value = record.purchaseId
  Object.assign(sale, blankSale(), { ...record, attachments: [...(record.attachments || [])] })
  sellDialog.value = true
}
function salePayload(): SellPayload {
  return {
    platformId: sale.platformId,
    saleScope: sale.saleScope,
    purchaseId: sale.saleScope === 'ACCESSORY' ? sale.purchaseId : undefined,
    buyer: sale.buyer || undefined,
    salePrice: sale.salePrice,
    fee: sale.fee || 0,
    shippingCost: sale.shippingCost || 0,
    otherCost: sale.otherCost || 0,
    saleDate: sale.saleDate,
    attachments: [...(sale.attachments || [])],
    notes: sale.notes || undefined
  }
}
const saveSale = () => {
  if (!asset.value) return
  if (sale.saleScope === 'ACCESSORY' && !sale.purchaseId) {
    ElMessage.warning('请选择要出售的配件')
    return
  }
  const payload = salePayload()
  const task = sale.id ? () => updateSale(asset.value!.id, sale.id!, payload) : () => sellAsset(asset.value!.id, payload)
  return execute(task, () => { sellDialog.value = false; activeLedgerTab.value = 'sale' }, '出售记录已保存')
}
async function confirmDeleteSale(record: SaleRecord) {
  if (!asset.value) return
  try {
    await dlConfirm({
      title: '删除出售记录',
      message: '确认删除该出售记录？',
      detail: '删除后会恢复物品相关状态并重新计算投入与成本，此操作无法撤销。',
      badge: '不可撤销',
      confirmText: '确认删除',
    })
  } catch { return }
  await execute(() => deleteSale(asset.value!.id, record.id), () => undefined, '出售记录已删除')
}

async function uploadAttachments(files: File[], target: { attachments?: string[] }) {
  try {
    if (!target.attachments) target.attachments = []
    const results = await Promise.all(files.map(uploadFile))
    target.attachments.push(...results.map(result => result.url))
    ElMessage.success(`已上传 ${results.length} 个附件`)
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}
const uploadPurchaseAttachments = (files: File[]) => uploadAttachments(files, purchase)
const uploadSaleAttachments = (files: File[]) => uploadAttachments(files, sale)
function removeAttachment(target: { attachments?: string[] }, item: string) {
  target.attachments = (target.attachments || []).filter(value => value !== item)
}

const attachmentDialog = reactive({ visible: false, title: '', items: [] as string[], activeIndex: 0 })
const currentAttachment = computed(() => attachmentDialog.items[attachmentDialog.activeIndex])
const currentAttachmentUrl = computed(() => currentAttachment.value || '')
const attachmentPreviewList = computed(() => attachmentDialog.items.filter(isImageAttachment))
function isImageAttachment(value: string) {
  const path = (value || '').split('?')[0].toLowerCase()
  return /\.(png|jpe?g|gif|bmp|webp|svg)$/.test(path)
}
function openAttachmentDialog(title: string, attachments?: string[]) {
  if (!attachments?.length) {
    ElMessage.info('暂无附件可查看')
    return
  }
  attachmentDialog.title = title
  attachmentDialog.items = [...attachments]
  attachmentDialog.activeIndex = 0
  attachmentDialog.visible = true
}
function resetAttachmentDialog() {
  attachmentDialog.items = []
  attachmentDialog.activeIndex = 0
}

watch(() => workspace.refreshKey, load)
watch(() => route.params.id, () => {
  activeLedgerTab.value = 'purchase'
  load()
})
watch(() => sale.saleScope, scope => {
  if (scope === 'ASSET') sale.purchaseId = undefined
  if (scope === 'ACCESSORY' && (!sale.purchaseId || !availableAccessories.value.some(p => p.id === sale.purchaseId))) {
    sale.purchaseId = availableAccessories.value[0]?.id
  }
})
onMounted(load)
</script>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
}

/* Zone 0: Clean Breadcrumb + Tiered Actions */
.detail-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}
.detail-crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  font-size: 12.5px;
  color: var(--dl-muted);
}
.back-pill {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 13px;
  border-radius: 999px;
  border: 1px solid #e3e6de;
  background: #fff;
  color: var(--dl-text);
  font-size: 12.5px;
  font-weight: 600;
  text-decoration: none;
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.15s, border-color 0.15s;
}
.back-pill:hover {
  background: #eef1ea;
  border-color: #d4dad0;
}
.crumb-sep {
  opacity: 0.45;
}
.crumb-cat {
  white-space: nowrap;
}
.crumb-link {
  color: inherit;
  text-decoration: underline;
  text-underline-offset: 3px;
}
.crumb-link:hover,
.crumb-link:focus-visible {
  color: var(--dl-text);
}
.crumb-name {
  color: var(--dl-text-secondary);
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 280px;
}

.detail-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.action-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 36px;
  padding: 0 15px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  border: 1px solid transparent;
  white-space: nowrap;
  transition: background 0.15s, border-color 0.15s, transform 0.12s, opacity 0.15s;
}
.action-pill:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.action-pill.ghost {
  background: #fff;
  border-color: #e3e6de;
  color: var(--dl-text);
}
.action-pill.ghost:hover:not(:disabled) {
  background: #eff2eb;
  border-color: #d3d9ce;
}
.action-pill.status-pill {
  background: #fff;
  border-color: #e3e6de;
  color: var(--dl-text);
  padding-left: 12px;
}
.action-pill.status-pill:hover:not(:disabled) {
  background: #eff2eb;
}
.action-pill.primary {
  background: var(--dl-black);
  color: #fff;
  padding: 0 18px;
}
.action-pill.primary:hover:not(:disabled) {
  background: #262923;
}
.action-pill.sm {
  height: 32px;
  padding: 0 13px;
  font-size: 12px;
}
.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--dl-success);
  box-shadow: 0 0 0 3px rgba(41, 196, 119, 0.2);
}
.status-dot.tone-warn {
  background: var(--dl-warning);
  box-shadow: 0 0 0 3px rgba(245, 166, 35, 0.22);
}
.status-dot.tone-idle {
  background: #7c8277;
  box-shadow: 0 0 0 3px rgba(124, 130, 119, 0.2);
}
.status-dot.tone-sold {
  background: #4e6ef2;
  box-shadow: 0 0 0 3px rgba(78, 110, 242, 0.18);
}
.status-dot.tone-discarded {
  background: var(--dl-danger);
  box-shadow: 0 0 0 3px rgba(217, 75, 75, 0.2);
}

/* Row 1: Locked Equal-Height Hero Card */
.hero-card {
  padding: 20px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 24px;
  align-items: stretch;
}
.hero-media-col {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}
.product-visual {
  position: relative;
  flex: 1;
  min-height: 248px;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 16px;
  background: #eff1eb;
  border: 1px solid #e7eae2;
}
.product-image-button {
  position: relative;
  width: 100%;
  height: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: zoom-in;
}
.product-image-button img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.24s ease;
}
.product-image-button:hover img {
  transform: scale(1.025);
}
.zoom-badge {
  position: absolute;
  right: 12px;
  bottom: 12px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(15, 16, 14, 0.72);
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  opacity: 0;
  transition: opacity 0.18s;
}
.product-image-button:hover .zoom-badge,
.product-image-button:focus-visible .zoom-badge {
  opacity: 1;
}
.photo-status-pill {
  position: absolute;
  top: 12px;
  right: 12px;
  z-index: 1;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(15, 16, 14, 0.78);
  backdrop-filter: blur(8px);
  color: var(--dl-lime);
  font-size: 11px;
  font-weight: 700;
  pointer-events: none;
}
.photo-status-pill i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--dl-lime);
}
.photo-status-pill.tone-warn { color: #ffd07a; }
.photo-status-pill.tone-warn i { background: #ffd07a; }
.photo-status-pill.tone-idle { color: #d6dad2; }
.photo-status-pill.tone-idle i { background: #d6dad2; }
.photo-status-pill.tone-sold { color: #a9c1ff; }
.photo-status-pill.tone-sold i { background: #a9c1ff; }
.photo-status-pill.tone-discarded { color: #ffaba8; }
.photo-status-pill.tone-discarded i { background: #ffaba8; }

.product-orbit {
  width: 170px;
  height: 170px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.76);
  box-shadow: inset 0 0 0 22px rgba(183, 255, 60, 0.36);
}
.product-orbit strong {
  font-size: 48px;
}

.warranty-box {
  background: #f6f7f4;
  border: 1px solid #ecefe8;
  border-radius: 14px;
  padding: 10px 13px;
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.warranty-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--dl-muted);
  font-weight: 600;
}
.warranty-badge {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 10.5px;
  font-weight: 700;
}
.warranty-badge.active { background: #e7f7ee; color: #1f9d60; }
.warranty-badge.warning { background: #fff3e3; color: #c46d11; }
.warranty-badge.expired { background: #eceee9; color: var(--dl-muted); }
.warranty-badge.neutral { background: #eceee9; color: var(--dl-muted); }
.warranty-track {
  height: 5px;
  border-radius: 999px;
  background: #e2e6dc;
  overflow: hidden;
}
.warranty-fill {
  height: 100%;
  border-radius: inherit;
  transition: width 0.25s ease;
}
.warranty-fill.active { background: linear-gradient(90deg, #29c477 0%, #99e82b 100%); }
.warranty-fill.warning { background: #f5a623; }
.warranty-fill.expired,
.warranty-fill.neutral { background: #c5cbc0; }
.warranty-dates {
  display: flex;
  justify-content: space-between;
  font-size: 10.5px;
  color: var(--dl-muted);
}
.warranty-dates strong {
  color: var(--dl-text-secondary);
}

.hero-info-col {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
}
.hero-header-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.hero-eyebrow {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
}
.category-pill,
.asset-tag {
  display: inline-flex;
  min-height: 25px;
  align-items: center;
  border: 1px solid transparent;
  border-radius: 999px;
  padding: 0 11px;
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.asset-tag.empty-btn {
  background: transparent;
  border: 1px dashed #cfd5c9;
  color: var(--dl-muted);
  font-weight: 600;
  cursor: pointer;
}
.asset-tag.empty-btn:hover {
  border-color: #9dc554;
  color: #3d5f0b;
}
.tag-icon {
  margin-right: 4px;
}
.hero-title {
  margin: 0;
  font-size: 27px;
  line-height: 1.25;
  letter-spacing: -0.025em;
  overflow-wrap: anywhere;
}
.hero-subline {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
  color: var(--dl-text-secondary);
}
.brand-model strong {
  color: var(--dl-text);
}
.sub-dot {
  color: #c5cbc0;
}
.official-link-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border-radius: 999px;
  background: #eef6e3;
  color: #3d5f0b;
  font-size: 11.5px;
  font-weight: 600;
  text-decoration: none;
  transition: background 0.15s;
}
.official-link-chip:hover {
  background: #dff3c2;
}

.hero-kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  background: var(--dl-black);
  color: #fff;
  border-radius: 16px;
  padding: 15px 4px;
}
.hero-kpi-item {
  padding: 0 16px;
  border-right: 1px solid rgba(255, 255, 255, 0.1);
  min-width: 0;
}
.hero-kpi-item:last-child {
  border-right: 0;
}
.hero-kpi-item span {
  display: block;
  font-size: 11px;
  color: #9ba196;
}
.hero-kpi-item strong {
  display: block;
  margin-top: 5px;
  font-size: 21px;
  line-height: 1.25;
  letter-spacing: -0.02em;
  white-space: nowrap;
}
.hero-kpi-item strong.lime { color: var(--dl-lime); }
.hero-kpi-item strong.emerald { color: #4ce098; }
.hero-kpi-item strong.muted { color: #7c8277; }
.hero-kpi-item small {
  display: block;
  margin-top: 4px;
  font-size: 10.5px;
  color: #798074;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.meta-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  padding: 13px 16px;
  border-radius: 14px;
  background: #f6f7f4;
  border: 1px solid #ecefe8;
  margin: 0;
}
.meta-cell {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.meta-cell dt {
  font-size: 11px;
  color: var(--dl-muted);
}
.meta-cell dd {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--dl-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.meta-cell dd.empty {
  color: #a3a99e;
  font-weight: 500;
}

/* Row 2: Equal-Height 2-Column Bento (Specs List + Markdown Notes) */
.detail-bento-row {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr);
  gap: 18px;
  margin-top: 18px;
  align-items: stretch;
}
.bento-card {
  padding: 20px 22px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
  display: flex;
  flex-direction: column;
}
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}
.section-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.section-title-group h3 {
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
.soft-pill.lime {
  background: var(--dl-accent-soft);
  color: #3d5f0b;
}
.soft-pill.md {
  background: #eceff7;
  color: #364a85;
  font-family: var(--dl-font-mono);
  font-size: 10.5px;
}
.text-link-btn {
  border: 0;
  background: none;
  padding: 4px 2px;
  color: #46691b;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.text-link-btn:hover {
  text-decoration: underline;
}

.spec-list {
  display: flex;
  flex-direction: column;
  border: 1px solid #ecefe8;
  border-radius: 14px;
  overflow: hidden;
  background: #f6f7f4;
  flex: 1;
}
.spec-row {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr);
  gap: 14px;
  align-items: baseline;
  padding: 10px 14px;
  border-bottom: 1px solid #ebeee6;
  font-size: 12.5px;
  line-height: 1.55;
}
.spec-row.unlabeled {
  grid-template-columns: 1fr;
}
.spec-row:nth-child(even) {
  background: #ffffff;
}
.spec-row:last-child {
  border-bottom: 0;
}
.spec-key {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--dl-muted);
}
.spec-val {
  color: var(--dl-text);
  font-weight: 600;
  overflow-wrap: anywhere;
}

.notes-md-shell {
  flex: 1;
  padding: 14px 16px;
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
.dl-markdown :deep(h1),
.dl-markdown :deep(h2),
.dl-markdown :deep(h3),
.dl-markdown :deep(h4) {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--dl-text);
}
.dl-markdown :deep(p) {
  margin: 0 0 8px;
}
.dl-markdown :deep(p:last-child) {
  margin-bottom: 0;
}
.dl-markdown :deep(ul),
.dl-markdown :deep(ol) {
  margin: 0 0 8px;
  padding-left: 18px;
}
.dl-markdown :deep(li) {
  margin-bottom: 4px;
}
.dl-markdown :deep(li::marker) {
  color: #7da628;
}
.dl-markdown :deep(strong) {
  color: var(--dl-text);
}
.dl-markdown :deep(code) {
  padding: 1px 6px;
  border-radius: 6px;
  background: #eef3e5;
  color: #2f4d08;
  font-family: var(--dl-font-mono);
  font-size: 12px;
  font-weight: 700;
}
.dl-markdown :deep(blockquote) {
  margin: 8px 0;
  padding: 9px 13px;
  border-radius: 10px;
  background: #ffffff;
  border: 1px solid #e3ecd3;
  border-left: 3px solid var(--dl-lime);
  color: var(--dl-text);
}
.dl-markdown :deep(a) {
  color: #3d5f0b;
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 2px;
}
.dl-markdown :deep(input[type='checkbox']) {
  accent-color: #0f100e;
  margin-right: 6px;
}

.bento-empty {
  flex: 1;
  min-height: 112px;
  display: grid;
  place-items: center;
  padding: 16px;
  border-radius: 14px;
  background: #f6f7f4;
  border: 1px dashed #d6ddd0;
  color: var(--dl-muted);
  font-size: 12px;
  text-align: center;
}

/* Row 4: Unified Tabbed Transaction Ledger */
.records-card {
  margin-top: 18px;
  padding: 20px 22px;
  border-radius: 22px;
  border: 1px solid #eef0ea;
}
.card-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.ledger-title-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.records-card h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}
.ledger-tabs {
  display: inline-flex;
  align-items: center;
  padding: 3px;
  border-radius: 999px;
  background: #eef0eb;
  gap: 2px;
}
.ledger-tabs button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 13px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}
.ledger-tabs button.active {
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
.ledger-tabs button.active .tab-count {
  background: var(--dl-lime);
  color: var(--dl-black);
}
.purchase-type-tabs {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 14px;
}
.purchase-type-tabs button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border: 1px solid var(--dl-border, #e3e6df);
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
  transition: background 0.15s, color 0.15s, border-color 0.15s;
}
.purchase-type-tabs button.active {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: #fff;
}
.purchase-type-tabs button.active .tab-count {
  background: var(--dl-lime);
  color: var(--dl-black);
}
.ledger-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.table-scroll {
  margin-top: 14px;
  overflow-x: auto;
}
.records-card table {
  width: 100%;
  min-width: 880px;
  border-collapse: collapse;
  font-size: 12px;
}
.records-card table.sale-table {
  min-width: 960px;
}
.records-card th {
  padding: 9px 10px;
  border-bottom: 1px solid #e3e7de;
  color: var(--dl-muted);
  font-size: 11px;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}
.records-card th.num,
.records-card td.num {
  text-align: right;
}
.records-card td {
  padding: 12px 10px;
  border-bottom: 1px solid #eff1eb;
  color: var(--dl-text-secondary);
  vertical-align: middle;
  white-space: nowrap;
}
.records-card tbody tr:last-child td {
  border-bottom: 0;
}
.records-card tbody tr:hover td {
  background: #fafbf8;
}
.records-card td strong,
.records-card td b {
  color: var(--dl-text);
}
.records-card a {
  color: #3d5f0b;
  font-weight: 600;
  text-decoration: none;
}
.records-card a:hover {
  text-decoration: underline;
}
.record-tag {
  display: inline-flex;
  min-height: 23px;
  align-items: center;
  padding: 0 9px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}
.record-tag.primary,
.record-tag.sale-primary {
  background: var(--dl-accent-soft);
  color: #3d5f0b;
}
.record-tag.accessory,
.record-tag.sale-accessory {
  background: #fff3e0;
  color: #9c600b;
}
.purchase-name-cell {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
}
.purchase-brand-pill {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 7px 2px 4px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.2;
}
.attach-chip {
  display: inline-flex;
  align-items: center;
  padding: 3px 9px;
  border: 0;
  border-radius: 8px;
  background: #f1f3ee;
  color: var(--dl-text);
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.attach-chip:hover {
  background: #e4e9df;
}
.income {
  color: var(--dl-success) !important;
}
.cost-metrics {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.cost-metrics span {
  color: var(--dl-muted);
  font-size: 10.5px;
}
.cost-metrics .loss { color: var(--dl-danger); }
.cost-metrics .gain { color: var(--dl-success); }
.cost-metrics .neutral { color: var(--dl-text-secondary); }
.row-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.row-actions.end {
  justify-content: flex-end;
}

.compact-empty {
  margin-top: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 16px 18px;
  border-radius: 14px;
  background: #f6f7f4;
  border: 1px dashed #d6ddd0;
}
.compact-empty strong {
  display: block;
  font-size: 13px;
  color: var(--dl-text);
}
.compact-empty p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--dl-muted);
}

/* Dialogs */
.cover-image-stage {
  position: relative;
  display: grid;
  place-items: center;
  min-height: 300px;
  max-height: 74vh;
  overflow: auto;
  border-radius: 18px;
  background: #f5f6f2;
}
.gallery-step {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 40px;
  height: 40px;
  border: 0;
  border-radius: 50%;
  background: #141a16;
  color: #fff;
  font-size: 24px;
  line-height: 1;
  cursor: pointer;
}
.gallery-step.previous { left: 12px; }
.gallery-step.next { right: 12px; }
.gallery-dialog-thumbnails { margin-top: 12px; }
.cover-image-stage img {
  display: block;
  max-width: 100%;
  max-height: 74vh;
  object-fit: contain;
}
.dialog-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 16px;
}
.dialog-form :deep(.el-input-number),
.dialog-form :deep(.el-date-editor),
.dialog-form :deep(.el-select) {
  width: 100%;
}
.modal-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.banner-copy {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.banner-copy > span {
  font-size: 14px;
  font-weight: 700;
  color: #fff;
}
.banner-copy > small {
  font-size: 11.5px;
  color: #9ba196;
}
.status-option-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.status-option-card {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 14px;
  border: 1px solid #e4e8df;
  background: #fff;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s, box-shadow 0.15s;
}
.status-option-card:hover {
  border-color: #c7d1bd;
  background: #fbfcf9;
}
.status-option-card.active {
  border-color: var(--dl-black);
  background: #f6fce9;
  box-shadow: 0 0 0 1px var(--dl-black);
}
.status-option-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.status-option-copy strong {
  font-size: 13px;
  color: var(--dl-text);
}
.status-option-copy small {
  font-size: 11px;
  color: var(--dl-muted);
  line-height: 1.45;
}
.status-check {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 1px solid #d5dcd0;
  display: grid;
  place-items: center;
  font-size: 12px;
  font-weight: 800;
  color: var(--dl-lime);
  flex: none;
}
.status-option-card.active .status-check {
  background: var(--dl-black);
  border-color: var(--dl-black);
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
.seg-toggle button:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.dialog-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0 14px;
}
.sale-calc-banner {
  display: grid;
  grid-template-columns: 1.2fr 0.9fr 1.1fr;
  gap: 12px;
}
.calc-item {
  display: flex;
  flex-direction: column;
  gap: 3px;
}
.calc-item span {
  font-size: 10.5px;
  color: #9ba196;
}
.calc-item strong {
  font-size: 20px;
  letter-spacing: -0.02em;
}
.calc-item b {
  font-size: 15px;
  color: #fff;
}
.sale-hero-input {
  height: 44px;
}
.sale-hero-input :deep(.el-input__inner) {
  font-size: 18px;
  font-weight: 800;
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
.modal-live-pill span {
  color: #9ba196;
}
.modal-live-pill strong {
  color: var(--dl-lime);
  font-size: 13.5px;
}
.dialog-footer-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.attachment-editor {
  display: flex;
  flex-wrap: wrap;
  align-items: stretch;
  gap: 10px;
}
.attachment-editor :deep(.attachment-dropzone) {
  flex: 1 1 100%;
}
.attachment-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 32px;
  padding: 0 10px;
  border-radius: 999px;
  background: #f1f3ee;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
}
.attachment-chip button {
  width: 18px;
  height: 18px;
  border: 0;
  border-radius: 50%;
  background: #fff;
  color: var(--dl-danger);
  cursor: pointer;
}
.attachment-viewer {
  display: grid;
  grid-template-columns: 170px 1fr;
  gap: 18px;
  min-height: 430px;
}
.attachment-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 430px;
  overflow: auto;
}
.attachment-list-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px;
  border: 1px solid #e1e4dd;
  border-radius: 18px;
  background: #f7f8f5;
  color: var(--dl-text-secondary);
  cursor: pointer;
  text-align: left;
}
.attachment-list-item.active {
  border-color: #9ed936;
  background: var(--dl-accent-soft);
  color: var(--dl-text);
}
.attachment-list-item span { font-size: 10px; }
.attachment-list-item strong { font-size: 12px; }
.attachment-preview {
  min-width: 0;
  height: 430px;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 24px;
  background: #f5f6f2;
}
.preview-image {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
}
.preview-image :deep(img) {
  max-width: 100%;
  max-height: 430px;
  object-fit: contain;
}
.preview-frame {
  width: 100%;
  height: 100%;
  border: 0;
  background: #fff;
}
.inline-empty {
  height: 88px;
  display: grid;
  place-items: center;
  color: var(--dl-muted);
  font-size: 12px;
}

@media (max-width: 1080px) {
  .hero-card {
    grid-template-columns: 1fr;
  }
  .product-visual {
    min-height: 280px;
  }
  .detail-bento-row {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 760px) {
  .hero-kpi-strip,
  .meta-grid-4,
  .dialog-grid,
  .dialog-grid-3,
  .sale-calc-banner,
  .attachment-viewer {
    grid-template-columns: 1fr;
  }
  .hero-kpi-item {
    border-right: 0;
    padding: 8px 14px;
  }
  .attachment-preview {
    height: 320px;
  }
  .preview-image :deep(img) {
    max-height: 320px;
  }
}
</style>
