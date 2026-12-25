<template>
  <el-drawer
    v-model="workspace.assetEditorOpen"
    size="min(860px, calc(100vw - 24px))"
    class="asset-editor-drawer"
    destroy-on-close
    @closed="reset"
  >
    <template #header>
      <div class="drawer-header-inner">
        <div class="drawer-title-group">
          <div class="drawer-title-row">
            <strong>{{ workspace.editingAsset ? '编辑物品' : '新增物品' }}</strong>
            <span class="drawer-mode-pill">{{ workspace.editingAsset ? 'EDIT' : 'NEW' }}</span>
          </div>
          <span>按模块录入档案与主购信息，所有选填项均可随时补充</span>
        </div>
        <nav class="drawer-step-nav" aria-label="模块快捷跳转">
          <button type="button" @click="scrollToSection('ed-sec-basic')">01 基础</button>
          <button type="button" @click="scrollToSection('ed-sec-purchase')">02 购买</button>
          <button type="button" @click="scrollToSection('ed-sec-media')">03 媒体</button>
          <button type="button" @click="scrollToSection('ed-sec-notes')">04 备注</button>
          <button type="button" @click="scrollToSection('ed-sec-extra')">05 附加</button>
        </nav>
      </div>
    </template>

    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="dl-form">
      <!-- 01 基础档案 -->
      <section id="ed-sec-basic" class="form-card">
        <div class="card-head">
          <div class="card-head-left">
            <span class="dl-step-badge">01</span>
            <div>
              <h3>基础档案</h3>
              <small>建立物品的核心身份标识与结构化参数</small>
            </div>
          </div>
          <span class="head-pill">* 为必填项</span>
        </div>

        <div class="grid-2">
          <el-form-item label="物品名称" prop="name">
            <el-input v-model="form.name" placeholder="例如：Sony WH-1000XM5" />
          </el-form-item>
          <el-form-item label="分类" prop="categoryId">
            <QuickCategorySelect v-model="form.categoryId" :categories="categoryOptions" @created="addCategory" />
          </el-form-item>
          <el-form-item label="品牌">
            <QuickBrandSelect v-model="form.brandId" :brands="brands" @created="addBrand" />
          </el-form-item>
          <el-form-item label="型号">
            <el-input v-model="form.model" placeholder="例如：WH-1000XM5" />
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="form.status">
              <el-option v-for="s in statuses" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <el-form-item label="序列号（SN）">
            <el-input v-model="form.serialNo" placeholder="选填，便于查重与售后核验" />
          </el-form-item>
        </div>

        <el-form-item label="标签">
          <el-select v-model="form.tagIds" multiple filterable clearable collapse-tags :max-collapse-tags="4" placeholder="选择标签（可多选）">
            <el-option v-for="tag in flatTags" :key="tag.id" :label="tag.name" :value="tag.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="配置规格（参数列表，选填）">
          <SpecListEditor v-model="specItems" />
        </el-form-item>

        <el-form-item label="上代产品（选填）" class="last-item">
          <p v-if="workspace.editingAsset?.upgradeContext?.editable === false" class="field-note">请在升级路线中调整前代。</p>
          <AssetPredecessorPicker
            v-else
            v-model="form.predecessorAssetId"
            :category-id="form.categoryId"
            :exclude-asset-id="workspace.editingAsset?.id"
            :selected="workspace.editingAsset?.predecessorAsset"
            :current-purchase="primaryPurchase"
            @preview="previewPredecessor"
          />
        </el-form-item>
      </section>

      <!-- 02 主购与质保 -->
      <section id="ed-sec-purchase" class="form-card">
        <div class="card-head">
          <div class="card-head-left">
            <span class="dl-step-badge">02</span>
            <div>
              <h3>主购与质保</h3>
              <small>主商品购入信息与保修期，到期日随月数自动计算</small>
            </div>
          </div>
          <span v-if="primaryPurchase.warrantyExpireDate" class="head-pill green">
            保修至 {{ primaryPurchase.warrantyExpireDate }}
          </span>
        </div>

        <div class="grid-3">
          <el-form-item label="购买日期">
            <el-date-picker v-model="form.purchaseDate" value-format="YYYY-MM-DD" placeholder="请选择购买日期" :shortcuts="dateShortcuts" />
          </el-form-item>
          <el-form-item label="购买平台">
            <el-select v-model="primaryPurchase.platformId" clearable filterable placeholder="请选择平台">
              <template v-if="findPlatform(primaryPurchase.platformId)" #prefix>
                <DictIconBadge :icon="findPlatform(primaryPurchase.platformId)?.icon" :name="findPlatform(primaryPurchase.platformId)?.name" kind="platform" size="xs" />
              </template>
              <el-option v-for="platform in platforms" :key="platform.id" :label="platform.name" :value="platform.id">
                <span class="dl-icon-option">
                  <DictIconBadge :icon="platform.icon" :name="platform.name" kind="platform" size="xs" />
                  <span>{{ platform.name }}</span>
                </span>
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="卖家 / 店铺（选填）">
            <el-input v-model="primaryPurchase.seller" placeholder="如：官方旗舰店 / 小米之家" />
          </el-form-item>
        </div>

        <div class="grid-3">
          <el-form-item label="购买价格">
            <div class="dl-unit-input">
              <span class="unit-affix">¥</span>
              <el-input-number v-model="primaryPurchase.price" :min="0" :precision="2" :controls="false" placeholder="0.00" />
            </div>
          </el-form-item>
          <el-form-item label="质保月数">
            <div class="dl-unit-input">
              <el-input-number v-model="primaryPurchase.warrantyMonths" :min="0" :precision="0" :controls="false" placeholder="12" />
              <span class="unit-affix">个月</span>
            </div>
          </el-form-item>
          <el-form-item label="质保到期（自动计算）">
            <el-date-picker
              v-model="primaryPurchase.warrantyExpireDate"
              value-format="YYYY-MM-DD"
              disabled
              placeholder="根据日期与月数自动计算"
              class="readonly-date"
            />
          </el-form-item>
        </div>

        <div class="grid-link-time">
          <el-form-item label="主商品购买链接（选填）" class="last-item">
            <el-input v-model="primaryPurchase.productLink" placeholder="https://... 方便日后回看订单或商品页" />
          </el-form-item>
          <el-form-item label="手动使用时间（选填）" class="last-item">
            <div class="duration-inline-box">
              <label class="dur-part">
                <el-input-number v-model="manualUseYears" :min="0" :precision="0" :controls="false" placeholder="0" />
                <span>年</span>
              </label>
              <span class="dur-sep">+</span>
              <label class="dur-part">
                <el-input-number v-model="manualUseRemainingMonths" :min="0" :max="11" :precision="0" :controls="false" placeholder="0" />
                <span>个月</span>
              </label>
            </div>
          </el-form-item>
        </div>
      </section>

      <!-- 03 封面、附件与相关链接 -->
      <section id="ed-sec-media" class="form-card">
        <div class="card-head">
          <div class="card-head-left">
            <span class="dl-step-badge">03</span>
            <div>
              <h3>封面、附件与相关链接</h3>
              <small>封面居中方图展示效果最佳；订单/发票截图归档到主购附件</small>
            </div>
          </div>
        </div>

        <el-form-item label="物品图片">
          <div class="cover-showcase-row">
            <button v-if="form.coverImageUrl" type="button" class="cover-preview has-image" @click="coverPreviewOpen = true">
              <img :src="form.coverImageUrl" alt="物品封面预览" />
              <span>放大预览</span>
            </button>
            <div v-else class="cover-preview empty">
              <strong>尚未添加封面</strong>
              <small>上传图片或外接搜图</small>
            </div>
            <div class="cover-right-col">
              <AttachmentDropzone
                label="上传物品图片"
                hint="拖拽文件、点击选择，或直接 Ctrl+V 粘贴截图"
                accept="image/*"
                compact
                :disabled="uploading"
                @files="uploadCover"
              />
              <div class="cover-btn-grid">
                <button type="button" class="cover-action-button search" @click="openImageSearch">
                  <span>⌕</span>从外接服务搜图
                </button>
                <button
                  type="button"
                  class="cover-action-button remove-bg"
                  :disabled="!form.coverImageUrl || removeBgLoading"
                  @click="openRemoveBgPreview"
                >
                  <span>✦</span>{{ removeBgLoading ? '正在抠图…' : 'remove.bg 抠图' }}
                </button>
              </div>
            </div>
          </div>
          <div v-if="form.imageUrls?.length" class="item-gallery">
            <div v-for="(image, index) in form.imageUrls" :key="image" class="item-gallery-card">
              <button type="button" class="item-gallery-preview" :aria-label="`预览第 ${index + 1} 张物品图片`" @click="previewGalleryImage(index)">
                <img :src="image" loading="lazy" alt="" />
              </button>
              <div class="item-gallery-actions">
                <strong v-if="image === form.coverImageUrl">封面</strong>
                <button v-else type="button" @click="form.coverImageUrl = image">设为封面</button>
                <button type="button" :aria-label="`移除第 ${index + 1} 张物品图片`" @click="removeGalleryImage(image)">移除</button>
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="主购记录附件">
          <div class="asset-attachments">
            <AttachmentDropzone
              label="添加图片或凭证附件"
              hint="可多选：订单截图、发票、铭牌包装照（归入主购记录附件）"
              compact
              :disabled="uploading"
              @files="files => uploadPurchaseAttachments(files, primaryPurchase)"
            />
            <div v-if="primaryPurchase.attachments?.length" class="attachment-thumb-grid">
              <div
                v-for="(attachment, attachmentIndex) in primaryPurchase.attachments"
                :key="`${attachment}-${attachmentIndex}`"
                class="asset-attachment-card"
              >
                <button
                  type="button"
                  class="asset-attachment-preview"
                  :aria-label="`预览附件 ${attachmentIndex + 1}`"
                  @click="openAttachmentPreview(attachmentIndex)"
                >
                  <img v-if="isImageAttachment(attachment)" :src="attachment" :alt="`附件 ${attachmentIndex + 1}`" />
                  <span v-else class="attachment-file-mark">附件</span>
                  <small>附件 {{ attachmentIndex + 1 }}</small>
                </button>
                <button
                  type="button"
                  class="attachment-remove-btn"
                  :aria-label="`移除附件 ${attachmentIndex + 1}`"
                  @click="removePurchaseAttachment(primaryPurchase, attachment)"
                >
                  ×
                </button>
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item class="last-item">
          <template #label>
            <div class="inline-field-label">
              <span>官网与相关链接（选填）</span>
              <button type="button" class="inline-add-chip" @click="addRelatedLink">＋ 添加链接</button>
            </div>
          </template>
          <div class="related-links">
            <div v-for="(link, index) in form.relatedLinks || []" :key="index" class="related-link-row">
              <el-input v-model="link.url" placeholder="https:// 官网产品页或参数页地址" />
              <el-input v-model="link.description" placeholder="链接说明（如：小米官网产品页）" />
              <button type="button" class="remove-link-button" :aria-label="`删除相关链接 ${index + 1}`" @click="removeRelatedLink(index)">×</button>
            </div>
            <div v-if="!form.relatedLinks?.length" class="related-empty">
              暂无其他链接，可点击右上角「＋ 添加链接」保存品牌官网产品页、参数页或评测链接。
            </div>
          </div>
        </el-form-item>
      </section>

      <!-- 04 备注（Markdown） -->
      <section id="ed-sec-notes" class="form-card">
        <div class="card-head">
          <div class="card-head-left">
            <span class="dl-step-badge">04</span>
            <div>
              <h3>备注</h3>
              <small>记录购入渠道、优惠拆解、以旧换新净花费或使用心得</small>
            </div>
          </div>
          <span class="head-pill md">Markdown</span>
        </div>

        <el-form-item class="last-item">
          <MarkdownNotesEditor v-model="form.notes" />
        </el-form-item>
      </section>

      <!-- 05 附加购买记录 -->
      <section id="ed-sec-extra" class="form-card">
        <div class="card-head" :class="{ compact: !extraPurchases.length }">
          <div class="card-head-left">
            <span class="dl-step-badge">05</span>
            <div>
              <h3>附加购买记录</h3>
              <small>可补充配件、延保服务等额外支出</small>
            </div>
          </div>
          <button type="button" class="mini-pill-action" @click="addPurchase">＋ 添加记录</button>
        </div>

        <div v-for="({ purchase, index }, displayIndex) in extraPurchases" :key="index" class="extra-purchase-card">
          <div class="extra-purchase-heading">
            <div class="record-title">
              <span class="record-kind" :class="purchase.type.toLowerCase()">{{ purchaseTypeLabel(purchase.type) }}</span>
              <strong>记录 {{ displayIndex + 1 }}</strong>
            </div>
            <div class="record-summary">
              <span class="record-price">¥ {{ safeAmount(purchase.price) }}</span>
              <span class="record-date">{{ purchase.purchaseDate || '未填写日期' }}</span>
              <button type="button" class="text-button danger" @click="form.purchases.splice(index, 1)">删除</button>
            </div>
          </div>
          <div class="purchase-grid">
            <el-form-item label="类型">
              <el-select v-model="purchase.type">
                <el-option label="配件" value="ACCESSORY" />
                <el-option label="服务" value="SERVICE" />
              </el-select>
            </el-form-item>
            <el-form-item label="名称">
              <el-input v-model="purchase.name" placeholder="配件或服务名称" />
            </el-form-item>
            <el-form-item label="品牌（选填）">
              <QuickBrandSelect v-model="purchase.brandId" :brands="brands" @created="addBrand" />
            </el-form-item>
            <el-form-item label="平台">
              <el-select v-model="purchase.platformId" clearable filterable placeholder="请选择平台">
                <template v-if="findPlatform(purchase.platformId)" #prefix>
                  <DictIconBadge :icon="findPlatform(purchase.platformId)?.icon" :name="findPlatform(purchase.platformId)?.name" kind="platform" size="xs" />
                </template>
                <el-option v-for="platform in platforms" :key="platform.id" :label="platform.name" :value="platform.id">
                  <span class="dl-icon-option">
                    <DictIconBadge :icon="platform.icon" :name="platform.name" kind="platform" size="xs" />
                    <span>{{ platform.name }}</span>
                  </span>
                </el-option>
              </el-select>
            </el-form-item>
            <el-form-item label="金额">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="purchase.price" :min="0" :precision="2" :controls="false" placeholder="0.00" />
              </div>
            </el-form-item>
            <el-form-item label="运费">
              <div class="dl-unit-input">
                <span class="unit-affix">¥</span>
                <el-input-number v-model="purchase.shippingCost" :min="0" :precision="2" :controls="false" placeholder="0.00" />
              </div>
            </el-form-item>
            <el-form-item label="数量">
              <div class="dl-unit-input">
                <el-input-number v-model="purchase.quantity" :min="1" :precision="0" :controls="false" placeholder="1" />
                <span class="unit-affix">件</span>
              </div>
            </el-form-item>
            <el-form-item label="购买日期">
              <el-date-picker v-model="purchase.purchaseDate" value-format="YYYY-MM-DD" placeholder="请选择日期" :shortcuts="dateShortcuts" />
            </el-form-item>
            <el-form-item label="卖家 / 店铺">
              <el-input v-model="purchase.seller" placeholder="选填" />
            </el-form-item>
            <el-form-item label="购买链接">
              <el-input v-model="purchase.productLink" placeholder="选填" />
            </el-form-item>
            <el-form-item v-if="purchase.type !== 'ACCESSORY'" label="质保月数">
              <div class="dl-unit-input">
                <el-input-number v-model="purchase.warrantyMonths" :min="0" :precision="0" :controls="false" placeholder="12" />
                <span class="unit-affix">个月</span>
              </div>
            </el-form-item>
            <el-form-item v-if="purchase.type !== 'ACCESSORY'" label="质保到期">
              <el-date-picker v-model="purchase.warrantyExpireDate" value-format="YYYY-MM-DD" clearable placeholder="请选择质保到期日" :shortcuts="dateShortcuts" />
            </el-form-item>
          </div>
          <div class="purchase-bottom-grid">
            <el-form-item label="备注">
              <el-input v-model="purchase.notes" type="textarea" :rows="3" placeholder="记录补充说明、订单信息或使用场景" />
            </el-form-item>
            <el-form-item label="附件">
              <div class="purchase-attachment">
                <AttachmentDropzone compact label="添加附件" hint="拖拽、点击或直接粘贴截图" @files="files => uploadPurchaseAttachments(files, purchase)" />
                <div v-if="purchase.attachments?.length" class="attachment-chip-row">
                  <span v-for="(attachment, attachmentIndex) in purchase.attachments" :key="`${attachment}-${attachmentIndex}`" class="attachment-chip">
                    附件 {{ attachmentIndex + 1 }}
                    <button type="button" @click="removePurchaseAttachment(purchase, attachment)">×</button>
                  </span>
                </div>
              </div>
            </el-form-item>
          </div>
        </div>
      </section>
    </el-form>

    <template #footer>
      <div class="drawer-footer-inner">
        <div class="footer-live-summary">
          <span>主商品</span>
          <strong>¥ {{ safeAmount(primaryPurchase.price) }}</strong>
          <span class="sep">·</span>
          <span>{{ extraPurchases.length }} 条附加记录</span>
          <template v-if="extraPurchases.length">
            <span class="sep">·</span>
            <span>合计 <b>¥ {{ safeAmount(totalDrawerAmount) }}</b></span>
          </template>
        </div>
        <div class="footer-actions">
          <button type="button" class="dl-btn-cancel" @click="workspace.closeAssetEditor()">取消</button>
          <button type="button" class="dl-btn-save" :disabled="saving || uploading || imageSelecting || removeBgApplying" @click="submit">
            {{ saving ? '保存中…' : '保存物品' }}
          </button>
        </div>
      </div>
    </template>
  </el-drawer>

  <AssetPreviewDialog v-model="predecessorPreviewOpen" :asset-id="predecessorPreviewId" new-tab />

  <el-dialog v-model="imageSearchOpen" title="从外接服务搜图" width="min(780px, calc(100vw - 32px))" class="dl-dialog" align-center>
    <div class="dl-modal-card">
      <div class="image-search-bar">
        <el-select v-model="imageProvider" @change="resetImageSearchResults">
          <el-option v-for="item in enabledImageProviders" :key="item.name" :label="item.displayName" :value="item.name" />
        </el-select>
        <el-input v-model="imageQuery" :placeholder="form.name || '输入品牌 + 型号'" @keyup.enter="searchExternalImage(1)" />
        <button type="button" class="dl-btn-save" :disabled="imageSearching" @click="searchExternalImage(1)">
          {{ imageSearching ? '搜索中…' : '搜索' }}
        </button>
      </div>
      <div v-if="isMtPhotos" class="mt-search-options">
        <span>搜索方式</span>
        <div class="mt-search-mode" role="group" aria-label="MT Photos 搜索方式">
          <button type="button" :class="{ active: imageSearchMode === 'KEYWORD' }" :aria-pressed="imageSearchMode === 'KEYWORD'" @click="setMtSearchMode('KEYWORD')">关键字</button>
          <button type="button" :class="{ active: imageSearchMode === 'CLIP' }" :aria-pressed="imageSearchMode === 'CLIP'" @click="setMtSearchMode('CLIP')">CLIP语义</button>
        </div>
        <small>{{ imageSearchMode === 'CLIP' ? '按画面语义匹配，需图库已完成 CLIP 索引。' : '按文件名、元数据和已识别文本匹配。' }}</small>
      </div>
      <div v-if="isMtPhotos && imageSearched" class="image-search-summary">
        <span>共 {{ imageSearchTotalCount }} 条结果</span>
        <span>{{ imageSearchMode === 'CLIP' ? 'CLIP语义' : '关键字' }} · 第 {{ imageSearchPage }} / {{ imageSearchTotalPages }} 页</span>
      </div>
      <div class="image-search-grid">
        <button v-for="(item, index) in imageResults" :key="item.originalUrl || index" type="button" :disabled="imageSelecting" @click="selectExternalImage(item.originalUrl || undefined)">
          <img :src="item.thumbnailUrl || item.originalUrl || ''" :alt="item.title || '搜索结果'" />
          <span>{{ imageSelecting ? '正在保存图片…' : item.title || '选择此图片' }}</span>
        </button>
        <p v-if="imageSearched && !imageResults.length" class="search-empty">没有可用图片，请检查服务凭据或换一个关键字。</p>
      </div>
      <div v-if="isMtPhotos && imageSearched && imageSearchTotalPages > 1" class="image-search-pagination">
        <button type="button" :disabled="imageSearchPage <= 1 || imageSearching" @click="searchExternalImage(imageSearchPage - 1)">上一页</button>
        <span>第 {{ imageSearchPage }} / {{ imageSearchTotalPages }} 页</span>
        <button type="button" :disabled="imageSearchPage >= imageSearchTotalPages || imageSearching" @click="searchExternalImage(imageSearchPage + 1)">下一页</button>
      </div>
    </div>
  </el-dialog>

  <el-dialog v-model="coverPreviewOpen" title="物品封面预览" width="min(760px, calc(100vw - 32px))" class="dl-dialog" align-center>
    <div class="cover-preview-stage">
      <img v-if="form.coverImageUrl" :src="form.coverImageUrl" alt="物品封面大图预览" />
    </div>
  </el-dialog>
  <el-image-viewer v-if="galleryPreviewIndex !== null" :url-list="form.imageUrls || []" :initial-index="galleryPreviewIndex" teleported @close="galleryPreviewIndex = null" />

  <el-dialog
    v-model="attachmentPreviewOpen"
    :title="`附件 ${attachmentPreviewIndex + 1} / ${primaryPurchase.attachments?.length || 0}`"
    width="min(900px, calc(100vw - 32px))"
    class="dl-dialog"
    align-center
    @closed="attachmentPreviewIndex = 0"
  >
    <div class="attachment-preview-stage">
      <button type="button" class="attachment-nav previous" :disabled="attachmentPreviewIndex === 0" aria-label="上一张附件" @click="attachmentPreviewIndex--">‹</button>
      <img v-if="currentAttachment && isImageAttachment(currentAttachment)" :src="currentAttachment" :alt="`附件 ${attachmentPreviewIndex + 1}`" />
      <iframe v-else-if="currentAttachment" :src="currentAttachment" title="附件预览" />
      <div v-else class="attachment-preview-empty">暂无可预览附件</div>
      <button type="button" class="attachment-nav next" :disabled="attachmentPreviewIndex >= (primaryPurchase.attachments?.length || 1) - 1" aria-label="下一张附件" @click="attachmentPreviewIndex++">›</button>
    </div>
  </el-dialog>

  <el-dialog v-model="removeBgPreviewOpen" title="remove.bg 抠图预览" width="min(620px, calc(100vw - 32px))" class="dl-dialog" align-center @closed="discardRemoveBgPreview">
    <div class="dl-modal-card remove-bg-preview">
      <p>透明背景预览仅用于确认；点击「替换当前封面」后才会上传并保存。</p>
      <img v-if="removeBgPreviewUrl" :src="removeBgPreviewUrl" alt="抠图预览" @error="handlePreviewImageError" />
    </div>
    <template #footer>
      <div class="remove-bg-dialog-footer">
        <button type="button" class="dl-btn-cancel" @click="removeBgPreviewOpen = false">取消并放弃</button>
        <button type="button" class="dl-btn-save" :disabled="removeBgApplying" @click="applyRemoveBgPreview">
          {{ removeBgApplying ? '替换中…' : '替换当前封面' }}
        </button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { createAsset, updateAsset } from '@/api/assets'
import { fetchBrands, fetchCategories, fetchImageSearchProviders, fetchPlatforms, fetchTags, testExternalApiConfig, testMtPhotosSearch } from '@/api/settings'
import { importRemoteImage, previewRemoveBackground, uploadFile } from '@/api/files'
import { useWorkspaceStore } from '@/stores/workspace'
import type { AssetPayload, AssetRelatedLink, AssetSpecItem, AssetStatus, BrandItem, CategoryNode, ExternalApiTestItem, ImageSearchProvider, PlatformItem, PurchaseRecord, TagNode } from '@/types'
import AttachmentDropzone from './AttachmentDropzone.vue'
import QuickBrandSelect from './QuickBrandSelect.vue'
import DictIconBadge from './DictIconBadge.vue'
import QuickCategorySelect from './QuickCategorySelect.vue'
import AssetPredecessorPicker from './AssetPredecessorPicker.vue'
import AssetPreviewDialog from './AssetPreviewDialog.vue'
import SpecListEditor from './SpecListEditor.vue'
import MarkdownNotesEditor from './MarkdownNotesEditor.vue'
import { primaryPurchaseRecord } from '@/utils/predecessor'
import { formatSpecItems, parseSpecItems } from '@/utils/specifications'

type AssetForm = Omit<AssetPayload, 'purchases'> & { purchases: PurchaseRecord[] }
const workspace = useWorkspaceStore()
const formRef = ref<FormInstance>()
const saving = ref(false)
const uploading = ref(false)
const brands = ref<BrandItem[]>([])
const categoryOptions = ref<CategoryNode[]>([])
const platforms = ref<PlatformItem[]>([])
const findPlatform = (id?: number) => platforms.value.find((item) => item.id === id)
const tags = ref<TagNode[]>([])
const statuses: AssetStatus[] = ['使用中', '已闲置', '待出售', '已出售', '已丢弃']
const dateShortcuts = [{ text: '今天', value: () => new Date() }]
const blankPurchase = (): PurchaseRecord => ({ type: 'PRIMARY', price: 0, shippingCost: 0, quantity: 1, purchaseDate: new Date().toISOString().slice(0, 10), warrantyMonths: 12, attachments: [] })
const blank = (): AssetForm => ({ name: '', categoryId: undefined as unknown as number, status: '使用中', predecessorAssetId: null, imageUrls: [], tagIds: [], relatedLinks: [], purchases: [blankPurchase()] })
const form = reactive<AssetForm>(blank())
const specItems = ref<AssetSpecItem[]>([])
const imageSearchOpen = ref(false)
const imageSearching = ref(false)
const imageSearched = ref(false)
const imageSelecting = ref(false)
const imageQuery = ref('')
const imageProvider = ref('')
const imageResults = ref<ExternalApiTestItem[]>([])
const enabledImageProviders = ref<ImageSearchProvider[]>([])
const imageSearchMode = ref<'KEYWORD' | 'CLIP'>('CLIP')
const imageSearchPage = ref(1)
const imageSearchTotalPages = ref(1)
const imageSearchTotalCount = ref(0)
const coverPreviewOpen = ref(false)
const galleryPreviewIndex = ref<number | null>(null)
const MAX_ASSET_IMAGES = 30
const predecessorPreviewOpen = ref(false)
const predecessorPreviewId = ref<number>()
function previewPredecessor(id: number) { predecessorPreviewId.value = id; predecessorPreviewOpen.value = true }
const attachmentPreviewOpen = ref(false)
const attachmentPreviewIndex = ref(0)
const currentAttachment = computed(() => primaryPurchase.value.attachments?.[attachmentPreviewIndex.value])
const removeBgPreviewOpen = ref(false)
const removeBgLoading = ref(false)
const removeBgApplying = ref(false)
const removeBgPreviewUrl = ref('')
const removeBgPreviewFile = ref<File>()
const isMtPhotos = computed(() => imageProvider.value === 'MT_PHOTOS')
const primaryPurchase = computed<PurchaseRecord>(() => primaryPurchaseRecord(form.purchases) || form.purchases[0]!)
const manualUseYears = computed({ get: () => Math.floor((form.manualUseMonths || 0) / 12), set: value => setManualUseDuration(value, manualUseRemainingMonths.value) })
const manualUseRemainingMonths = computed({ get: () => (form.manualUseMonths || 0) % 12, set: value => setManualUseDuration(manualUseYears.value, value) })
const extraPurchases = computed(() => form.purchases.map((purchase, index) => ({ purchase, index })).filter(({ purchase }) => purchase.type !== 'PRIMARY'))
const totalDrawerAmount = computed(() => form.purchases.reduce((sum, item) => sum + Number(item.price || 0) + Number(item.shippingCost || 0), 0))
const flatTags = computed(() => flattenTags(tags.value))
const rules: FormRules = {
  name: [{ required: true, message: '请输入物品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }]
}

function scrollToSection(id: string) {
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function normalizePurchases(purchases: PurchaseRecord[] = []) {
  const copied = purchases.map(purchase => ({ ...purchase }))
  const primaryIndex = copied.indexOf(primaryPurchaseRecord(copied)!)
  if (primaryIndex > 0) copied.unshift(copied.splice(primaryIndex, 1)[0])
  if (primaryIndex < 0) copied.unshift(blankPurchase())
  return copied
}

function replaceForm(values: AssetForm) {
  const target = form as unknown as Record<string, unknown>
  Object.keys(target).forEach(key => delete target[key])
  Object.assign(form, values)
}

function editorValues(): AssetForm {
  if (!workspace.editingAsset) return blank()
  return {
    ...workspace.editingAsset,
    categoryId: workspace.editingAsset.categoryId ?? (undefined as unknown as number),
    brand: undefined,
    brandId: workspace.editingAsset.brand?.id ?? undefined,
    predecessorAssetId: workspace.editingAsset.predecessorAssetId ?? null,
    imageUrls: [...(workspace.editingAsset.imageUrls || (workspace.editingAsset.coverImageUrl ? [workspace.editingAsset.coverImageUrl] : []))],
    tagIds: workspace.editingAsset.tags?.map(tag => tag.id) || [],
    purchases: normalizePurchases(workspace.editingAsset.purchases)
  }
}

watch(() => workspace.assetEditorOpen, open => {
  if (open) {
    replaceForm(editorValues())
    specItems.value = workspace.editingAsset
      ? parseSpecItems(workspace.editingAsset.specifications, workspace.editingAsset.specItems)
      : []
  } else {
    predecessorPreviewOpen.value = false
  }
})

function fillBlankNameFromBrandAndModel() {
  if (form.name.trim()) return
  const brand = brands.value.find(item => item.id === form.brandId)?.name?.trim()
  const model = form.model?.trim()
  if (brand && model) form.name = `${brand}-${model}`
}
watch([() => form.brandId, () => form.model, brands], fillBlankNameFromBrandAndModel)

watch(() => form.purchaseDate, purchaseDate => {
  if (primaryPurchase.value) primaryPurchase.value.purchaseDate = purchaseDate || ''
})

function warrantyExpiryDate(purchaseDate?: string, warrantyMonths?: number) {
  if (!purchaseDate || warrantyMonths === undefined || warrantyMonths === null) return undefined
  const [year, month, day] = purchaseDate.split('-').map(Number)
  if (!year || !month || !day) return undefined
  const targetMonth = month - 1 + warrantyMonths
  const targetYear = year + Math.floor(targetMonth / 12)
  const normalizedMonth = ((targetMonth % 12) + 12) % 12
  const lastDay = new Date(targetYear, normalizedMonth + 1, 0).getDate()
  return `${targetYear}-${String(normalizedMonth + 1).padStart(2, '0')}-${String(Math.min(day, lastDay)).padStart(2, '0')}`
}

watch(
  () => [primaryPurchase.value.purchaseDate, primaryPurchase.value.warrantyMonths] as const,
  ([purchaseDate, warrantyMonths]) => { primaryPurchase.value.warrantyExpireDate = warrantyExpiryDate(purchaseDate, warrantyMonths) }
)

async function loadImageSearchProviders() {
  const response = await fetchImageSearchProviders()
  enabledImageProviders.value = response.providers.filter(provider => provider.available && response.enabledProviders.includes(provider.name))
  if (!enabledImageProviders.value.some(provider => provider.name === imageProvider.value)) {
    imageProvider.value = enabledImageProviders.value[0]?.name || ''
  }
}
async function openImageSearch() {
  try {
    await loadImageSearchProviders()
    resetImageSearchResults()
    imageSearchOpen.value = true
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}

onMounted(async () => {
  const [categories, brandList, platformList, tagList] = await Promise.allSettled([fetchCategories(), fetchBrands(), fetchPlatforms(), fetchTags()])
  if (categories.status === 'fulfilled') categoryOptions.value = categories.value
  if (brandList.status === 'fulfilled') brands.value = brandList.value
  if (platformList.status === 'fulfilled') platforms.value = platformList.value
  if (tagList.status === 'fulfilled') tags.value = tagList.value
})

function flattenTags(nodes: TagNode[]): TagNode[] { return nodes.flatMap(tag => [tag, ...flattenTags(tag.children || [])]) }
const addPurchase = () => form.purchases.push({ type: 'ACCESSORY', name: '', price: 0, shippingCost: 0, quantity: 1, purchaseDate: new Date().toISOString().slice(0, 10), attachments: [] })
function setManualUseDuration(years: number | undefined, months: number | undefined) { const total = Math.max(0, Number(years) || 0) * 12 + Math.max(0, Number(months) || 0); form.manualUseMonths = total || undefined }
function addRelatedLink() { form.relatedLinks = [...(form.relatedLinks || []), { url: '', description: '' }] }
function removeRelatedLink(index: number) { form.relatedLinks = (form.relatedLinks || []).filter((_, currentIndex) => currentIndex !== index) }
function addBrand(brand: BrandItem) { brands.value = [...brands.value, brand].sort((a, b) => a.name.localeCompare(b.name, 'zh-CN')) }
function insertCategory(nodes: CategoryNode[], category: CategoryNode): CategoryNode[] { if (!category.parentId) return [...nodes, category]; return nodes.map(node => node.id === category.parentId ? { ...node, children: [...(node.children || []), category] } : { ...node, children: insertCategory(node.children || [], category) }) }
function addCategory(category: CategoryNode) { categoryOptions.value = insertCategory(categoryOptions.value, category) }
const purchaseTypeLabel = (type: PurchaseRecord['type']) => ({ PRIMARY: '主商品', ACCESSORY: '配件', SERVICE: '服务' }[type])
const safeAmount = (value: unknown) => Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const isImageAttachment = (url: string) => /\.(avif|gif|jpe?g|png|svg|webp)(?:$|[?#])/i.test(url)
function openAttachmentPreview(index: number) { attachmentPreviewIndex.value = index; attachmentPreviewOpen.value = true }
async function uploadPurchaseAttachments(files: File[], purchase: PurchaseRecord) {
  try {
    const results = await Promise.all(files.map(uploadFile))
    purchase.attachments = [...(purchase.attachments || []), ...results.map(result => result.url)]
    ElMessage.success(`已上传 ${results.length} 个附件`)
  } catch (error) {
    ElMessage.error((error as Error).message)
  }
}
function removePurchaseAttachment(purchase: PurchaseRecord, attachment: string) {
  purchase.attachments = (purchase.attachments || []).filter(item => item !== attachment)
}
function previewGalleryImage(index: number) { galleryPreviewIndex.value = index }
function addGalleryImage(url: string) {
  if (!form.imageUrls?.includes(url)) form.imageUrls = [...(form.imageUrls || []), url]
  if (!form.coverImageUrl) form.coverImageUrl = url
}
function removeGalleryImage(url: string) {
  form.imageUrls = (form.imageUrls || []).filter(image => image !== url)
  if (form.coverImageUrl === url) form.coverImageUrl = form.imageUrls[0]
}
const uploadCover = async (files: File[]) => {
  const available = MAX_ASSET_IMAGES - (form.imageUrls?.length || 0)
  const images = files.filter(file => file.type.startsWith('image/'))
  if (images.length !== files.length) ElMessage.warning('请选择图片文件')
  if (images.length > available) ElMessage.warning(`物品图片最多 ${MAX_ASSET_IMAGES} 张`)
  const selected = images.slice(0, available)
  if (!selected.length) return
  uploading.value = true
  const results = await Promise.allSettled(selected.map(file => uploadFile(file)))
  let uploaded = 0
  for (const result of results) {
    if (result.status === 'fulfilled') {
      addGalleryImage(result.value.url)
      uploaded++
    }
  }
  uploading.value = false
  const failure = results.find(result => result.status === 'rejected')
  if (failure) ElMessage.error(`已上传 ${uploaded} 张，失败 ${selected.length - uploaded} 张。 ${failure.reason.message || ''}`)
  else ElMessage.success(`已上传 ${uploaded} 张物品图片`)
}
function resetImageSearchResults() { imageResults.value = []; imageSearched.value = false; imageSearchPage.value = 1; imageSearchTotalPages.value = 1; imageSearchTotalCount.value = 0 }
function setMtSearchMode(mode: 'KEYWORD' | 'CLIP') { if (imageSearchMode.value === mode) return; imageSearchMode.value = mode; resetImageSearchResults() }
async function searchExternalImage(page = 1) {
  if (!imageProvider.value) { ElMessage.warning('请先在系统设置启用一个搜图服务'); return }
  const query = (imageQuery.value || form.name).trim()
  if (!query) { ElMessage.warning('请输入搜索内容'); return }
  imageSearching.value = true
  try {
    if (isMtPhotos.value) {
      const result = await testMtPhotosSearch({ query, mode: imageSearchMode.value, page })
      imageResults.value = result.items.map(item => ({ thumbnailUrl: item.thumbnailUrl, originalUrl: item.thumbnailUrl, title: item.fileName || `MT Photos 文件 #${item.id}`, sourceUrl: `MT Photos · ID ${item.id}` }))
      imageSearchPage.value = result.page; imageSearchTotalPages.value = result.totalPages; imageSearchTotalCount.value = result.totalCount
    } else {
      const result = await testExternalApiConfig(imageProvider.value, { query })
      imageResults.value = result.items; imageSearchPage.value = 1; imageSearchTotalPages.value = 1; imageSearchTotalCount.value = result.resultCount
    }
    imageSearched.value = true
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    imageSearching.value = false
  }
}
async function selectExternalImage(url?: string | null) {
  if (!url || imageSelecting.value) return
  if ((form.imageUrls?.length || 0) >= MAX_ASSET_IMAGES) {
    ElMessage.warning(`物品图片最多 ${MAX_ASSET_IMAGES} 张`)
    return
  }
  imageSelecting.value = true
  try {
    const imported = (await importRemoteImage(url)).url
    addGalleryImage(imported)
    form.coverImageUrl = imported
    imageSearchOpen.value = false
    ElMessage.success('已将搜图结果保存为封面')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    imageSelecting.value = false
  }
}
async function openRemoveBgPreview() {
  if (!form.coverImageUrl) return
  removeBgLoading.value = true
  try {
    const blob = await previewRemoveBackground({ assetId: workspace.editingAsset?.id, coverUrl: form.coverImageUrl })
    discardRemoveBgPreview()
    removeBgPreviewFile.value = new File([blob], 'cover-no-bg.png', { type: blob.type || 'image/png' })
    removeBgPreviewUrl.value = URL.createObjectURL(blob)
    removeBgPreviewOpen.value = true
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    removeBgLoading.value = false
  }
}
async function applyRemoveBgPreview() {
  if (!removeBgPreviewFile.value) return
  removeBgApplying.value = true
  try {
    const oldCover = form.coverImageUrl
    const image = (await uploadFile(removeBgPreviewFile.value)).url
    form.imageUrls = [...new Set((form.imageUrls || []).map(url => url === oldCover ? image : url))]
    addGalleryImage(image)
    form.coverImageUrl = image
    removeBgPreviewOpen.value = false
    ElMessage.success('抠图结果已替换为当前封面')
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    removeBgApplying.value = false
  }
}
function handlePreviewImageError() { ElMessage.error('抠图预览格式无法显示，请检查 remove.bg 服务配置') }
function discardRemoveBgPreview() { if (removeBgPreviewUrl.value) URL.revokeObjectURL(removeBgPreviewUrl.value); removeBgPreviewUrl.value = ''; removeBgPreviewFile.value = undefined }

const reset = () => {
  discardRemoveBgPreview()
  imageSearchOpen.value = false
  coverPreviewOpen.value = false
  galleryPreviewIndex.value = null
  attachmentPreviewOpen.value = false
  attachmentPreviewIndex.value = 0
  removeBgPreviewOpen.value = false
  specItems.value = []
  formRef.value?.resetFields()
  replaceForm(blank())
}

function buildAssetPayload(): AssetPayload {
  const original = workspace.editingAsset
  const changedPredecessor = !original || (form.predecessorAssetId ?? null) !== (original.predecessorAssetId ?? null)
  const cleanedSpecs = specItems.value
    .map(item => ({ label: (item.label || '').trim(), value: (item.value || '').trim() }))
    .filter(item => item.value.length > 0)
  return {
    name: form.name.trim(),
    categoryId: form.categoryId,
    brandId: form.brandId || undefined,
    model: form.model?.trim() || undefined,
    serialNo: form.serialNo?.trim() || undefined,
    specifications: formatSpecItems(cleanedSpecs),
    specItems: cleanedSpecs,
    predecessorAssetId: changedPredecessor ? form.predecessorAssetId ?? null : undefined,
    status: form.status,
    purchaseDate: form.purchaseDate || undefined,
    retiredDate: form.retiredDate || undefined,
    coverImageUrl: form.coverImageUrl || undefined,
    imageUrls: form.imageUrls,
    relatedLinks: (form.relatedLinks || []).filter(link => link.url.trim()).map(link => ({ url: link.url.trim(), description: link.description?.trim() || undefined })) as AssetRelatedLink[],
    manualUseMonths: form.manualUseMonths,
    notes: form.notes?.trim() || undefined,
    tagIds: [...(form.tagIds || [])],
    purchases: form.purchases.map(({ id, type, name, brandId, platformId, seller, price, shippingCost, quantity, purchaseDate, warrantyMonths, warrantyExpireDate, productLink, attachments, notes }) => ({
      id,
      type,
      name: name?.trim() || undefined,
      brandId: type === 'PRIMARY' ? undefined : brandId || undefined,
      platformId: platformId || undefined,
      seller: seller?.trim() || undefined,
      price,
      shippingCost,
      quantity,
      purchaseDate: type === 'PRIMARY' ? form.purchaseDate || purchaseDate : purchaseDate,
      warrantyMonths: type === 'ACCESSORY' ? undefined : warrantyMonths,
      warrantyExpireDate: type === 'ACCESSORY' ? undefined : warrantyExpireDate,
      productLink: productLink?.trim() || undefined,
      attachments: [...(attachments || [])],
      notes: notes?.trim() || undefined
    }))
  }
}

const submit = async () => {
  if (!await formRef.value?.validate().catch(() => false)) return
  saving.value = true
  try {
    const payload = buildAssetPayload()
    if (workspace.editingAsset) await updateAsset(workspace.editingAsset.id, payload)
    else await createAsset(payload)
    ElMessage.success('物品已保存')
    workspace.closeAssetEditor(true)
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
/* Header & Footer */
.drawer-header-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
  width: 100%;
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
  letter-spacing: -0.02em;
}
.drawer-title-group > span {
  font-size: 11.5px;
  font-weight: 500;
  color: var(--dl-muted);
}
.drawer-mode-pill {
  display: inline-flex;
  align-items: center;
  height: 21px;
  padding: 0 8px;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.04em;
}
.drawer-step-nav {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 3px;
  border-radius: 999px;
  background: #f4f5f1;
  border: 1px solid #e7eae2;
}
.drawer-step-nav button {
  border: 0;
  background: transparent;
  padding: 5px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  color: var(--dl-text-secondary);
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}
.drawer-step-nav button:hover {
  background: var(--dl-black);
  color: #fff;
}

.drawer-footer-inner {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.footer-live-summary {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  border-radius: 999px;
  background: var(--dl-black);
  color: #fff;
  font-size: 11.5px;
}
.footer-live-summary span {
  color: #9ba196;
}
.footer-live-summary .sep {
  opacity: 0.45;
}
.footer-live-summary strong {
  color: var(--dl-lime);
  font-size: 13.5px;
}
.footer-live-summary b {
  color: #fff;
}
.footer-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* Unified White Bento Section Cards */
.dl-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.form-card {
  background: #fff;
  border: 1px solid #eef0ea;
  border-radius: 20px;
  padding: 18px 20px 20px;
  box-shadow: 0 4px 18px rgba(15, 16, 14, 0.035);
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f2ec;
}
.card-head.compact {
  padding-bottom: 0;
  border-bottom: 0;
}
.card-head-left {
  display: flex;
  align-items: center;
  gap: 10px;
}
.card-head h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--dl-text);
  letter-spacing: -0.01em;
}
.card-head small {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: var(--dl-muted);
}
.head-pill {
  display: inline-flex;
  align-items: center;
  height: 23px;
  padding: 0 9px;
  border-radius: 999px;
  background: #eef0eb;
  color: var(--dl-text-secondary);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}
.head-pill.green {
  background: #e7f7ee;
  color: #1f9d60;
}
.head-pill.md {
  background: #eceff7;
  color: #364a85;
  font-family: var(--dl-font-mono);
  font-size: 10.5px;
}
.mini-pill-action {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid #d6dcd0;
  background: #fff;
  color: var(--dl-text);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.mini-pill-action:hover {
  background: #eef2e9;
}

/* Grids */
.grid-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 18px;
}
.grid-3 {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0 16px;
}
.grid-link-time {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 0.9fr);
  gap: 0 18px;
  align-items: start;
}
.form-card :deep(.el-form-item) {
  min-width: 0;
  margin-bottom: 14px;
}
.form-card :deep(.el-form-item.last-item) {
  margin-bottom: 0;
}
.form-card :deep(.el-select),
.form-card :deep(.el-date-editor),
.form-card :deep(.el-input-number) {
  width: 100%;
}
.readonly-date :deep(.el-input__wrapper) {
  background: #f6f7f4 !important;
  box-shadow: 0 0 0 1px #e7eae2 inset !important;
}

/* Inline Manual Duration Control (Exact 40px Height, 100% Width) */
.duration-inline-box {
  width: 100%;
  height: 40px;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 6px;
  padding: 0 10px;
  border-radius: 12px;
  border: 1px solid #dce0d6;
  background: #fff;
}
.dur-part {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}
.dur-part :deep(.el-input-number) {
  flex: 1;
  width: 100%;
}
.dur-part :deep(.el-input__wrapper) {
  min-height: 36px !important;
  height: 36px;
  padding: 0 4px !important;
  box-shadow: none !important;
  background: transparent !important;
}
.dur-part :deep(.el-input__inner) {
  text-align: left !important;
  font-weight: 700;
}
.dur-part span {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--dl-muted);
  white-space: nowrap;
}
.dur-sep {
  color: #cfd5c9;
  font-size: 12px;
}

/* Cover & Attachments (100% Full Width) */
.cover-showcase-row {
  width: 100%;
  display: grid;
  grid-template-columns: 118px minmax(0, 1fr);
  gap: 14px;
  align-items: stretch;
}
.cover-preview {
  position: relative;
  width: 118px;
  height: 118px;
  overflow: hidden;
  border: 1px solid #e4e8df;
  border-radius: 16px;
  background: #f6f7f4;
}
.cover-preview.empty {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 4px;
  border-style: dashed;
  border-color: #cfd6c8;
  color: var(--dl-text-secondary);
  text-align: center;
  padding: 8px;
}
.cover-preview.empty strong { font-size: 11.5px; }
.cover-preview.empty small { font-size: 10px; color: var(--dl-muted); line-height: 1.4; }
.cover-preview.has-image { padding: 0; cursor: zoom-in; }
.cover-preview.has-image img { display: block; width: 100%; height: 100%; object-fit: cover; transition: transform 0.2s; }
.cover-preview.has-image:hover img { transform: scale(1.04); }
.cover-preview.has-image span {
  position: absolute; right: 6px; bottom: 6px;
  padding: 2px 7px; border-radius: 999px;
  background: rgba(15, 16, 14, 0.72); color: #fff; font-size: 10px;
  opacity: 0; transition: opacity 0.16s;
}
.cover-preview.has-image:hover span { opacity: 1; }

.cover-right-col {
  min-width: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 10px;
}
.cover-right-col :deep(.attachment-dropzone) {
  flex: 1;
  min-height: 68px;
}
.cover-btn-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.item-gallery { display: grid; grid-template-columns: repeat(auto-fill, minmax(100px, 1fr)); gap: 10px; width: 100%; margin-top: 12px; }
.item-gallery-card { overflow: hidden; border: 1px solid #e0e5da; border-radius: 11px; background: #f4f6f1; }
.item-gallery-preview { display: block; width: 100%; padding: 0; border: 0; background: none; cursor: zoom-in; }
.item-gallery-preview img { display: block; width: 100%; height: 76px; object-fit: cover; }
.item-gallery-actions { display: flex; justify-content: space-between; align-items: center; padding: 3px 7px; font-size: 11px; line-height: 24px; }
.item-gallery-actions button { padding: 0; border: 0; background: none; color: #385915; cursor: pointer; }
.item-gallery-actions strong { color: #385915; }
.cover-action-button {
  height: 38px;
  border-radius: 12px;
  border: 1px solid #d5e2c2;
  background: #f4fce7;
  color: #3d5f0b;
  font-size: 12px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
  transition: background 0.15s, box-shadow 0.15s;
}
.cover-action-button span { font-size: 15px; line-height: 1; }
.cover-action-button.search:hover { background: #e8ffc0; }
.cover-action-button.remove-bg { border-color: #ddd9f0; background: #f7f6ff; color: #5b518c; }
.cover-action-button.remove-bg:hover:not(:disabled) { background: #eeebff; }
.cover-action-button:disabled { opacity: 0.45; cursor: not-allowed; }

.asset-attachments {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.attachment-thumb-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.asset-attachment-card {
  position: relative;
  width: 92px;
  height: 76px;
  overflow: hidden;
  border: 1px solid #e2e6dd;
  border-radius: 12px;
  background: #f6f7f4;
}
.asset-attachment-preview {
  display: grid;
  width: 100%;
  height: 100%;
  padding: 0;
  place-items: center;
  border: 0;
  background: transparent;
  cursor: zoom-in;
}
.asset-attachment-preview img { width: 100%; height: 100%; object-fit: cover; }
.asset-attachment-preview small {
  position: absolute; right: 0; bottom: 0; left: 0;
  padding: 3px 6px; background: rgba(15, 16, 14, 0.72); color: #fff; font-size: 9.5px;
}
.attachment-file-mark {
  display: grid; place-items: center; width: 34px; height: 34px;
  border-radius: 9px; background: #eef4e8; color: #46691b; font-size: 10px; font-weight: 800;
}
.attachment-remove-btn {
  position: absolute; top: 4px; right: 4px;
  width: 18px; height: 18px; border: 0; border-radius: 50%;
  background: rgba(15, 16, 14, 0.78); color: #fff; font-size: 13px;
  display: grid; place-items: center; cursor: pointer; opacity: 0; transition: opacity 0.15s;
}
.asset-attachment-card:hover .attachment-remove-btn { opacity: 1; }

/* Official / Related Links (Full Width) */
.inline-field-label {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.form-card :deep(.el-form-item__label) {
  width: 100%;
}
.inline-add-chip {
  height: 25px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #d5e2c2;
  background: #f4fce7;
  color: #3d5f0b;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
}
.inline-add-chip:hover { background: #e8ffc0; }
.related-links {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.related-link-row {
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 0.85fr) 38px;
  gap: 8px;
  align-items: center;
}
.remove-link-button {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  border: 1px solid #f0dede;
  background: #fdf4f4;
  color: var(--dl-danger);
  font-size: 17px;
  display: grid;
  place-items: center;
  cursor: pointer;
}
.remove-link-button:hover { background: #f9e2e2; }
.related-empty {
  padding: 10px 13px;
  border-radius: 12px;
  background: #f6f7f4;
  border: 1px dashed #dce0d6;
  color: var(--dl-muted);
  font-size: 11.5px;
}

/* Extra Purchases */
.extra-purchase-card {
  display: flex;
  flex-direction: column;
  width: 100%;
  padding: 16px 18px 18px;
  border: 1px solid #e4e8df;
  border-radius: 16px;
  background: #f8f9f6;
}
.extra-purchase-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding-bottom: 12px;
  margin-bottom: 14px;
  border-bottom: 1px solid #e7eae2;
}
.record-title, .record-summary { display: flex; align-items: center; gap: 10px; }
.record-title strong { font-size: 14px; color: var(--dl-text); }
.record-kind {
  display: inline-flex; align-items: center; height: 24px; padding: 0 10px;
  border-radius: 999px; font-size: 11px; font-weight: 700; line-height: 1;
  background: #fff3e0; color: #9c600b;
}
.record-kind.service { background: #eaf3ff; color: #367cc7; }
.record-summary { color: var(--dl-text-secondary); font-size: 12px; font-weight: 600; }
.record-price { color: var(--dl-text); font-weight: 700; }
.record-date { color: var(--dl-muted); }
.purchase-grid {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0 14px;
}
.purchase-bottom-grid {
  width: 100%;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  align-items: start;
}
.purchase-bottom-grid :deep(.el-form-item) { margin-bottom: 0; }
.purchase-attachment { width: 100%; display: flex; flex-direction: column; gap: 8px; }
.purchase-attachment :deep(.attachment-dropzone) { width: 100%; }
.attachment-chip-row { display: flex; flex-wrap: wrap; gap: 8px; }
.attachment-chip {
  display: inline-flex; align-items: center; gap: 6px; align-self: flex-start;
  height: 28px; padding: 0 10px; border-radius: 999px; line-height: 1;
  background: #eef1ea; border: 1px solid #dfe4da; color: var(--dl-text-secondary); font-size: 11px; font-weight: 600;
}
.attachment-chip button {
  width: 16px; height: 16px; border: 0; border-radius: 50%;
  background: #fff; color: var(--dl-danger); display: grid; place-items: center; line-height: 1; cursor: pointer;
}

/* Sub-dialogs */
.image-search-bar {
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr) 112px;
  align-items: center;
  gap: 10px;
}
.mt-search-options {
  display: flex; align-items: center; gap: 10px; margin-top: 12px;
  padding: 9px 12px; border: 1px solid #e4e8df; border-radius: 12px; background: #f6f7f4;
}
.mt-search-options > span { color: var(--dl-text-secondary); font-size: 11px; font-weight: 700; white-space: nowrap; }
.mt-search-options small { margin-left: auto; color: var(--dl-muted); font-size: 11px; }
.mt-search-mode { display: flex; gap: 3px; padding: 3px; border-radius: 9px; background: #e8ebe4; }
.mt-search-mode button { height: 26px; padding: 0 10px; border: 0; border-radius: 7px; background: transparent; color: #636b5e; font-size: 11px; font-weight: 700; cursor: pointer; }
.mt-search-mode button.active { background: var(--dl-black); color: var(--dl-lime); }
.image-search-summary { display: flex; justify-content: space-between; align-items: center; margin-top: 12px; color: var(--dl-muted); font-size: 11px; }
.image-search-summary span:first-child { font-weight: 700; color: var(--dl-text); }
.image-search-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-top: 12px; }
.image-search-grid button { border: 1px solid #e3e7de; border-radius: 12px; background: #fff; overflow: hidden; text-align: left; cursor: pointer; padding: 0; }
.image-search-grid button:hover { border-color: #9ed936; }
.image-search-grid img { width: 100%; height: 104px; object-fit: cover; display: block; }
.image-search-grid span { display: block; padding: 7px 8px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 11px; }
.search-empty { grid-column: 1 / -1; text-align: center; color: var(--dl-muted); font-size: 12px; margin: 16px 0; }
.image-search-pagination { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 14px; padding-top: 12px; border-top: 1px solid #edf0ea; }
.image-search-pagination button { height: 30px; padding: 0 13px; border: 1px solid #dfe5d8; border-radius: 999px; background: #fff; font-size: 11px; font-weight: 700; cursor: pointer; }
.image-search-pagination button:disabled { opacity: 0.4; cursor: not-allowed; }
.image-search-pagination span { font-size: 11px; color: var(--dl-muted); }

.cover-preview-stage { display: grid; min-height: 240px; max-height: 70vh; place-items: center; background: conic-gradient(#f0f2ee 25%, #fff 0 50%, #f0f2ee 0 75%, #fff 0) 0/20px 20px; border-radius: 16px; overflow: hidden; }
.cover-preview-stage img { display: block; max-width: 100%; max-height: 68vh; object-fit: contain; }
.attachment-preview-stage { position: relative; display: grid; min-height: 420px; max-height: 72vh; place-items: center; overflow: hidden; border-radius: 16px; background: #fff; border: 1px solid #e6e9e1; }
.attachment-preview-stage img { display: block; max-width: 100%; max-height: 70vh; object-fit: contain; }
.attachment-preview-stage iframe { width: 100%; height: 70vh; border: 0; background: #fff; }
.attachment-preview-empty { color: var(--dl-muted); font-size: 13px; }
.attachment-nav { position: absolute; z-index: 1; top: 50%; transform: translateY(-50%); width: 40px; height: 40px; border: 0; border-radius: 50%; background: rgba(15, 16, 14, 0.78); color: #fff; font-size: 28px; display: grid; place-items: center; cursor: pointer; }
.attachment-nav:disabled { opacity: 0.25; cursor: not-allowed; }
.attachment-nav.previous { left: 14px; }
.attachment-nav.next { right: 14px; }

.remove-bg-preview { display: flex; flex-direction: column; gap: 12px; }
.remove-bg-preview p { margin: 0; color: var(--dl-text-secondary); font-size: 12px; line-height: 1.6; }
.remove-bg-preview img { display: block; max-width: 100%; max-height: 420px; margin: 0 auto; border: 1px solid #e4e8df; border-radius: 14px; background: conic-gradient(#f1f2ef 25%, #fff 0 50%, #f1f2ef 0 75%, #fff 0) 0/20px 20px; object-fit: contain; }
.remove-bg-dialog-footer { display: flex; justify-content: flex-end; gap: 10px; }

@media (max-width: 760px) {
  .drawer-step-nav { display: none; }
  .grid-2, .grid-3, .grid-link-time, .cover-showcase-row, .related-link-row, .purchase-grid, .purchase-bottom-grid, .image-search-bar {
    grid-template-columns: 1fr;
  }
  .cover-preview { width: 100%; height: 180px; }
  .image-search-grid { grid-template-columns: repeat(2, 1fr); }
}
</style>
