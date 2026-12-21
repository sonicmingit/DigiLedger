<template>
  <div class="page assets-page">
    <PageHeader title="物品中心" subtitle="集中检索、筛选和维护全部物品。">
      <PrimaryButton label="新增物品" :icon="plusIcon" @click="workspace.openNewAsset" />
    </PageHeader>

    <!-- 统一曜石黑筛选控制条（搜索框 + 5 项暗核下拉/级联 + 搜索/重置按钮） -->
    <section class="assets-dark-bar" aria-label="物品筛选栏">
      <div class="bar-filters">
        <label class="dark-search-box">
          <svg class="search-svg" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <circle cx="11" cy="11" r="7" stroke="currentColor" stroke-width="2" />
            <path d="m20 20-3.5-3.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
          </svg>
          <input
            v-model.trim="keyword"
            placeholder="搜索名称、品牌、标签或备注…"
            @keyup.enter="applyFilters"
          />
          <button
            v-if="keyword"
            type="button"
            class="search-clear"
            aria-label="清空搜索词"
            @click="keyword = ''; applyFilters()"
          >
            ×
          </button>
        </label>

        <el-select
          v-model="status"
          class="dark-filter-control"
          popper-class="assets-dark-popper"
          clearable
          placeholder="全部状态"
          @change="applyFilters"
        >
          <el-option v-for="item in statuses" :key="item" :label="item" :value="item" />
        </el-select>

        <el-cascader
          v-model="categoryId"
          class="dark-filter-control dark-cascader"
          popper-class="assets-dark-popper assets-dark-cascader-popper"
          clearable
          :options="categories"
          :props="categoryProps"
          placeholder="全部分类"
          @change="applyFilters"
        />

        <el-select
          v-model="brandId"
          class="dark-filter-control"
          popper-class="assets-dark-popper"
          clearable
          filterable
          placeholder="全部品牌"
          @change="applyFilters"
        >
          <template v-if="selectedBrand" #prefix>
            <DictIconBadge :icon="selectedBrand.icon" :name="selectedBrand.name" :initial="selectedBrand.initial" kind="brand" size="xs" />
          </template>
          <el-option v-for="item in brands" :key="item.id" :label="item.name" :value="item.id">
            <span class="dl-icon-option">
              <DictIconBadge :icon="item.icon" :name="item.name" :initial="item.initial" kind="brand" size="xs" />
              <span>{{ item.name }}</span>
            </span>
          </el-option>
        </el-select>

        <el-select
          v-model="platformId"
          class="dark-filter-control"
          popper-class="assets-dark-popper"
          clearable
          filterable
          placeholder="全部平台"
          @change="applyFilters"
        >
          <template v-if="selectedPlatform" #prefix>
            <DictIconBadge :icon="selectedPlatform.icon" :name="selectedPlatform.name" kind="platform" size="xs" />
          </template>
          <el-option v-for="item in platforms" :key="item.id" :label="item.name" :value="item.id">
            <span class="dl-icon-option">
              <DictIconBadge :icon="item.icon" :name="item.name" kind="platform" size="xs" />
              <span>{{ item.name }}</span>
            </span>
          </el-option>
        </el-select>

        <el-select
          v-model="tagIds"
          class="dark-filter-control dark-tag-select"
          popper-class="assets-dark-popper"
          clearable
          multiple
          collapse-tags
          :max-collapse-tags="1"
          placeholder="全部标签"
          @change="applyFilters"
        >
          <el-option v-for="item in flatTags" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </div>

      <div class="bar-actions">
        <button type="button" class="bar-btn-lime" @click="applyFilters">搜索</button>
        <button type="button" class="bar-btn-ghost" @click="resetFilters">重置</button>
      </div>
    </section>

    <!-- 加载 / 错误 / 空态 -->
    <div v-if="loading" class="assets-dark-state" aria-live="polite">
      <div class="state-spinner" />
      <span>正在加载物品列表…</span>
    </div>
    <div v-else-if="error" class="assets-dark-state">
      <strong>暂时无法加载物品</strong>
      <p>{{ error }}</p>
      <button type="button" class="bar-btn-ghost" @click="load">重新加载</button>
    </div>
    <div v-else-if="assets.length === 0" class="assets-dark-state">
      <div class="empty-badge" aria-hidden="true">⬡</div>
      <strong>{{ activeFilterCount > 0 ? '没有符合筛选条件的物品' : '还没有物品' }}</strong>
      <p>{{ activeFilterCount > 0 ? '试试放宽关键词或清空筛选条件。' : '新增第一件物品，开始记录它的购买与使用周期。' }}</p>
      <div class="empty-actions">
        <button v-if="activeFilterCount > 0" type="button" class="bar-btn-ghost" @click="resetFilters">清空筛选</button>
        <PrimaryButton label="新增物品" :icon="plusIcon" @click="workspace.openNewAsset" />
      </div>
    </div>

    <template v-else>
      <!-- 批量操作栏：进入批量模式后出现，未选物品时按钮置灰 -->
      <div v-if="batchMode" class="batch-bar" aria-label="批量操作栏">
        <div class="batch-bar-left">
          <span class="batch-count mono">已选 <b>{{ selectedIds.length }}</b> 件</span>
          <button type="button" class="batch-link" @click="toggleSelectAll">{{ allPageSelected ? '取消全选' : '全选本页' }}</button>
          <button type="button" class="batch-link" :disabled="!selectedIds.length" @click="clearSelection">取消选择</button>
        </div>
        <div class="batch-bar-right">
          <button type="button" class="batch-btn" :disabled="!selectedIds.length" @click="openBatchDialog('status')">编辑状态</button>
          <button type="button" class="batch-btn" :disabled="!selectedIds.length" @click="openBatchDialog('category')">修改分类</button>
          <button type="button" class="batch-btn" :disabled="!selectedIds.length" @click="openBatchDialog('tags')">添加 / 删除标签</button>
        </div>
      </div>

      <!-- 统计与视图切换栏 -->
      <div class="list-meta-bar">
        <div class="meta-left">
          <span class="total-badge">共 <b class="mono">{{ total }}</b> 件物品</span>
          <span v-if="activeFilterCount > 0" class="filter-count-pill">
            已筛选 {{ activeFilterCount }} 项
            <button type="button" @click="resetFilters">清空</button>
          </span>
          <button
            type="button"
            class="batch-toggle"
            :class="{ on: batchMode }"
            :aria-pressed="batchMode"
            @click="toggleBatchMode"
          >
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <rect x="2.5" y="2.5" width="15" height="15" rx="4.5" stroke="currentColor" stroke-width="1.7" />
              <path d="M6.4 10.2l2.5 2.5 4.7-5.2" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" />
            </svg>
            <span>{{ batchMode ? '退出批量' : '批量操作' }}</span>
          </button>
        </div>

        <div class="view-seg-dark" role="tablist" aria-label="视图切换">
          <button
            type="button"
            role="tab"
            :aria-selected="viewMode === 'card'"
            :class="{ active: viewMode === 'card' }"
            @click="viewMode = 'card'"
          >
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <rect x="2.5" y="2.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="11.5" y="2.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="2.5" y="11.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
              <rect x="11.5" y="11.5" width="6" height="6" rx="1.6" stroke="currentColor" stroke-width="1.7" />
            </svg>
            <span>卡片视图</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="viewMode === 'list'"
            :class="{ active: viewMode === 'list' }"
            @click="viewMode = 'list'"
          >
            <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
              <path d="M3 5.5h14M3 10h14M3 14.5h14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
            </svg>
            <span>列表视图</span>
          </button>
        </div>
      </div>

      <!-- 卡片视图（保持轻盈白卡结构，适度放大与细节精修） -->
      <section v-if="viewMode === 'card'" class="asset-grid" aria-label="物品卡片列表">
        <article
          v-for="(asset, index) in assets"
          :key="asset.id"
          class="card asset-card"
          tabindex="0"
          @click="openDetail(asset.id)"
          @keyup.enter.self="openDetail(asset.id)"
        >
          <div class="asset-visual" :class="{ soft: index % 2 }">
            <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" :alt="asset.name" />
            <strong v-else>{{ initials(asset.name) }}</strong>
            <button
              v-if="batchMode"
              type="button"
              class="asset-check"
              :class="{ on: isSelected(asset.id) }"
              :aria-label="isSelected(asset.id) ? '取消选择该物品' : '选择该物品'"
              @click.stop="toggleSelect(asset.id)"
            >
              <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
                <path d="M4.5 10.2l3.6 3.6 7.4-8" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
            </button>
            <span class="status-pill floating" :class="statusClass(asset.status)">{{ asset.status }}</span>
            <span
              v-if="asset.latestObservedPrice != null"
              class="price-badge mono"
              :class="priceBadgeClass(asset.priceChangeRate)"
            >
              最新 {{ money(asset.latestObservedPrice) }}<template v-if="asset.priceChangeRate != null"> · {{ formatPriceRate(asset.priceChangeRate) }}</template>
            </span>
          </div>

          <div class="asset-body">
            <h2 :title="asset.name">{{ asset.name }}</h2>
            <p class="asset-category">
              {{ categoryLabel(asset) }}<template v-if="asset.brandName"> · {{ asset.brandName }}</template>
            </p>
            <p class="card-investment">
              <span>总投入</span>
              <strong>{{ money(asset.totalInvest || asset.primaryPrice) }}</strong>
            </p>
            <dl class="asset-facts">
              <div>
                <dt>购买日期</dt>
                <dd>{{ purchaseDate(asset) }}</dd>
              </div>
              <div>
                <dt>已用</dt>
                <dd>{{ safeNumber(asset.useDays) }} 天</dd>
              </div>
              <div>
                <dt>日均成本</dt>
                <dd>{{ money(asset.avgCostPerDay) }}</dd>
              </div>
            </dl>
            <div class="asset-tags">
              <span v-for="tag in asset.tags?.slice(0, 3)" :key="tag.id" :style="tagStyle(tag)" class="asset-tag">{{ tag.name }}</span>
            </div>
            <div class="card-actions">
              <button type="button" class="action-chip" @click.stop="edit(asset.id)">编辑</button>
              <button type="button" class="action-chip danger" @click.stop="openDeleteDialog(asset)">删除</button>
            </div>
          </div>
        </article>
      </section>

      <!-- 列表视图（全面重构 + 曜石黑表头 + 大尺寸封面与大字号高可读排版） -->
      <section v-else class="asset-list-shell" aria-label="物品明细列表">
        <div class="table-scroll">
          <table class="assets-table">
            <thead>
              <tr>
                <th v-if="batchMode" class="col-check">
                  <button
                    type="button"
                    class="asset-check"
                    :class="{ on: allPageSelected }"
                    aria-label="全选本页"
                    @click.stop="toggleSelectAll"
                  >
                    <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
                      <path d="M4.5 10.2l3.6 3.6 7.4-8" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
                    </svg>
                  </button>
                </th>
                <th class="sortable" :class="{ sorted: sortBy === 'name' }" @click="toggleSort('name')">
                  物品 <b class="sort-icon">{{ sortIndicator('name') }}</b>
                </th>
                <th class="sortable" :class="{ sorted: sortBy === 'status' }" @click="toggleSort('status')">
                  状态 <b class="sort-icon">{{ sortIndicator('status') }}</b>
                </th>
                <th>分类</th>
                <th>标签</th>
                <th class="sortable" :class="{ sorted: sortBy === 'purchaseDate' }" @click="toggleSort('purchaseDate')">
                  购买日期 <b class="sort-icon">{{ sortIndicator('purchaseDate') }}</b>
                </th>
                <th class="sortable" :class="{ sorted: sortBy === 'useDays' }" @click="toggleSort('useDays')">
                  使用天数 <b class="sort-icon">{{ sortIndicator('useDays') }}</b>
                </th>
                <th class="sortable" :class="{ sorted: sortBy === 'avgCostPerDay' }" @click="toggleSort('avgCostPerDay')">
                  日均成本 <b class="sort-icon">{{ sortIndicator('avgCostPerDay') }}</b>
                </th>
                <th class="sortable" :class="{ sorted: sortBy === 'totalInvest' }" @click="toggleSort('totalInvest')">
                  总投入 <b class="sort-icon">{{ sortIndicator('totalInvest') }}</b>
                </th>
                <th>最新观测价</th>
                <th class="col-actions">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="asset in assets"
                :key="asset.id"
                tabindex="0"
                @click="openDetail(asset.id)"
                @keyup.enter="openDetail(asset.id)"
              >
                <td v-if="batchMode" class="col-check" @click.stop>
                  <button
                    type="button"
                    class="asset-check"
                    :class="{ on: isSelected(asset.id) }"
                    :aria-label="isSelected(asset.id) ? '取消选择该物品' : '选择该物品'"
                    @click.stop="toggleSelect(asset.id)"
                  >
                    <svg viewBox="0 0 20 20" fill="none" aria-hidden="true">
                      <path d="M4.5 10.2l3.6 3.6 7.4-8" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" />
                    </svg>
                  </button>
                </td>
                <td>
                  <div class="list-item-name">
                    <div class="list-thumb">
                      <img v-if="asset.coverImageUrl" :src="asset.coverImageUrl" :alt="asset.name" />
                      <span v-else>{{ initials(asset.name) }}</span>
                    </div>
                    <div class="list-name-copy">
                      <strong :title="asset.name">{{ asset.name }}</strong>
                      <small>{{ asset.brandName || '未填写品牌' }}</small>
                    </div>
                  </div>
                </td>
                <td>
                  <span class="status-pill" :class="statusClass(asset.status)">{{ asset.status }}</span>
                </td>
                <td class="cell-category">{{ categoryLabel(asset) }}</td>
                <td>
                  <div class="list-tags">
                    <span v-for="tag in asset.tags?.slice(0, 3)" :key="tag.id" :style="tagStyle(tag)" class="asset-tag lg">{{ tag.name }}</span>
                    <span v-if="!asset.tags?.length" class="muted-cell">—</span>
                  </div>
                </td>
                <td class="mono cell-num">{{ purchaseDate(asset) }}</td>
                <td class="mono cell-num">{{ safeNumber(asset.useDays) }} 天</td>
                <td class="mono cell-num">{{ money(asset.avgCostPerDay) }}</td>
                <td class="mono cell-total">{{ money(asset.totalInvest || asset.primaryPrice) }}</td>
                <td>
                  <div v-if="asset.latestObservedPrice != null" class="observed-cell">
                    <strong class="mono">{{ money(asset.latestObservedPrice) }}</strong>
                    <span
                      v-if="asset.priceChangeRate != null"
                      class="list-price-pill mono"
                      :class="priceBadgeClass(asset.priceChangeRate)"
                    >
                      {{ formatPriceRate(asset.priceChangeRate) }}
                    </span>
                  </div>
                  <span v-else class="muted-cell">—</span>
                </td>
                <td class="col-actions">
                  <div class="row-actions">
                    <button type="button" class="action-chip lg lime" @click.stop="openRecordPrice(asset)">记录价格</button>
                    <button type="button" class="action-chip lg" @click.stop="edit(asset.id)">编辑</button>
                    <button type="button" class="action-chip lg danger" @click.stop="openDeleteDialog(asset)">删除</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <div class="pagination-wrap">
        <el-pagination
          class="asset-pagination"
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="changePageSize"
        />
      </div>
    </template>

    <AssetPriceRecordDialog
      v-if="priceTargetAsset"
      v-model="priceDialogOpen"
      :asset-id="priceTargetAsset.id"
      :asset-name="priceTargetAsset.name"
      :baseline-price="priceTargetAsset.primaryPrice"
      :baseline-date="priceTargetAsset.primaryPurchaseDate || priceTargetAsset.purchaseDate"
      :platforms="platforms"
      @saved="load"
    />

    <!-- 统一曜石黑顶栏删除确认弹窗 -->
    <el-dialog
      v-model="deleteDialogOpen"
      :show-close="false"
      width="min(440px, calc(100vw - 24px))"
      class="assets-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="assets-dialog-head">
          <h3>删除物品</h3>
          <div class="assets-dialog-right">
            <span class="danger-badge">不可撤销</span>
            <button type="button" class="dark-close-circle" aria-label="关闭" @click="deleteDialogOpen = false">×</button>
          </div>
        </div>
      </template>
      <div class="delete-confirm-card">
        <strong>确认删除「{{ deleteTarget?.name || '' }}」？</strong>
        <p>删除后该物品及其关联购买、出售与价格追踪记录将被一并移除，此操作无法撤销。</p>
      </div>
      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="deleteDialogOpen = false">取消</button>
        <button type="button" class="dl-btn-danger" :disabled="deleting" @click="confirmDelete">
          {{ deleting ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </el-dialog>

    <!-- 批量操作弹窗（曜石黑顶栏，统一视觉体系） -->
    <el-dialog
      v-model="batchDialogOpen"
      :show-close="false"
      width="min(520px, calc(100vw - 24px))"
      class="assets-dark-dialog"
      destroy-on-close
    >
      <template #header>
        <div class="assets-dialog-head">
          <h3>{{ batchDialogTitle }}</h3>
          <div class="assets-dialog-right">
            <span class="batch-dialog-count mono">已选 {{ selectedIds.length }} 件</span>
            <button type="button" class="dark-close-circle" aria-label="关闭" @click="closeBatchDialog">×</button>
          </div>
        </div>
      </template>

      <div class="batch-dialog-body">
        <!-- 编辑状态 -->
        <div v-if="batchDialog === 'status'" class="batch-field">
          <label class="batch-label">目标状态</label>
          <div class="batch-status-options">
            <button
              v-for="s in statuses"
              :key="s"
              type="button"
              class="status-pill batch-status-pill"
              :class="[statusClass(s), { on: batchStatus === s }]"
              @click="batchStatus = s"
            >
              {{ s }}
            </button>
          </div>
        </div>

        <!-- 修改分类 -->
        <div v-else-if="batchDialog === 'category'" class="batch-field">
          <label class="batch-label">目标分类</label>
          <el-cascader
            v-model="batchCategoryId"
            class="batch-cascader"
            popper-class="assets-dark-popper assets-dark-cascader-popper"
            :options="categories"
            :props="categoryProps"
            placeholder="选择目标分类"
          />
        </div>

        <!-- 添加 / 删除标签 -->
        <template v-else-if="batchDialog === 'tags'">
          <div class="batch-field">
            <label class="batch-label">操作方式</label>
            <div class="batch-tag-mode" role="tablist" aria-label="标签操作方式">
              <button
                type="button"
                role="tab"
                :aria-selected="batchTagMode === 'add'"
                :class="{ active: batchTagMode === 'add' }"
                @click="batchTagMode = 'add'"
              >
                添加标签
              </button>
              <button
                type="button"
                role="tab"
                :aria-selected="batchTagMode === 'remove'"
                :class="{ active: batchTagMode === 'remove' }"
                @click="batchTagMode = 'remove'"
              >
                删除标签
              </button>
            </div>
          </div>
          <div class="batch-field">
            <label class="batch-label">{{ batchTagMode === 'add' ? '要添加的标签' : '要删除的标签' }}</label>
            <el-select
              v-if="batchTagMode === 'add'"
              v-model="batchAddTagIds"
              class="batch-tag-select"
              multiple
              filterable
              collapse-tags
              :max-collapse-tags="2"
              placeholder="选择要添加的标签"
            >
              <el-option v-for="item in flatTags" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
            <el-select
              v-else
              v-model="batchRemoveTagIds"
              class="batch-tag-select"
              multiple
              filterable
              collapse-tags
              :max-collapse-tags="2"
              placeholder="选择要删除的标签"
            >
              <el-option v-for="item in flatTags" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </div>
        </template>
      </div>

      <template #footer>
        <button type="button" class="dl-btn-cancel" @click="closeBatchDialog">取消</button>
        <button type="button" class="batch-confirm-btn" :disabled="batchSaving || !batchConfirmEnabled" @click="runBatch">
          {{ batchSaving ? '处理中…' : '确认更新' }}
        </button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { batchUpdateAssets, deleteAsset, fetchAsset, fetchAssets, fetchAssetsPage, type AssetBatchPayload, type AssetQuery } from '@/api/assets'
import { fetchBrands, fetchCategories, fetchPlatforms, fetchTags } from '@/api/settings'
import type { AssetStatus, AssetSummary, BrandItem, CategoryNode, PlatformItem, TagItem, TagNode } from '@/types'
import { useWorkspaceStore } from '@/stores/workspace'
import PageHeader from '@/components/PageHeader.vue'
import PrimaryButton from '@/components/PrimaryButton.vue'
import AssetPriceRecordDialog from '@/components/AssetPriceRecordDialog.vue'
import DictIconBadge from '@/components/DictIconBadge.vue'
import plusIcon from '@/assets/icons/plus.svg'

const route = useRoute()
const router = useRouter()
const workspace = useWorkspaceStore()
const assets = ref<AssetSummary[]>([])
const categories = ref<CategoryNode[]>([])
const brands = ref<BrandItem[]>([])
const platforms = ref<PlatformItem[]>([])
const tags = ref<TagNode[]>([])
const loading = ref(true)
const error = ref('')
const keyword = ref('')
const status = ref('')
const categoryId = ref<number>()
const brandId = ref<number>()
const platformId = ref<number>()
const selectedBrand = computed(() => brands.value.find((item) => item.id === brandId.value))
const selectedPlatform = computed(() => platforms.value.find((item) => item.id === platformId.value))
const tagIds = ref<number[]>([])
const viewMode = ref<'card' | 'list'>('card')
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(20)
const sortBy = ref('purchaseDate')
const sortOrder = ref<'asc' | 'desc'>('desc')
const priceDialogOpen = ref(false)
const priceTargetAsset = ref<AssetSummary | null>(null)
const deleteDialogOpen = ref(false)
const deleteTarget = ref<AssetSummary | null>(null)
const deleting = ref(false)
// 批量选择与批量操作
// 勾选框默认不渲染，避免遮挡封面；点「批量操作」按钮进入批量模式后才出现。
const batchMode = ref(false)
const selectedIds = ref<number[]>([])
const batchDialog = ref<'status' | 'category' | 'tags' | null>(null)
const batchDialogOpen = ref(false)
const batchStatus = ref<AssetStatus | ''>('')
const batchCategoryId = ref<number>()
const batchTagMode = ref<'add' | 'remove'>('add')
const batchAddTagIds = ref<number[]>([])
const batchRemoveTagIds = ref<number[]>([])
const batchSaving = ref(false)
let loadId = 0

const statuses: AssetStatus[] = ['使用中', '已闲置', '待出售', '已出售', '已丢弃']
const categoryProps = { value: 'id', label: 'name', children: 'children', checkStrictly: true, emitPath: false }
const flatTags = computed(() => flattenTags(tags.value))

function parseId(value: unknown) {
  const id = typeof value === 'string' ? Number(value) : NaN
  return Number.isSafeInteger(id) && id > 0 ? id : undefined
}

const routeFilters = computed<AssetQuery>(() => {
  const query = route.query
  return {
    keyword: typeof query.q === 'string' ? query.q.trim() : '',
    status: statuses.find(item => item === query.status),
    categoryId: parseId(query.category_id),
    brandId: parseId(query.brand_id),
    platformId: parseId(query.platform_id),
    tagIds: typeof query.tag_ids === 'string'
      ? query.tag_ids.split(',').map(parseId).filter(id => id !== undefined)
      : []
  }
})

const activeFilterCount = computed(() => {
  let n = 0
  if (keyword.value) n++
  if (status.value) n++
  if (categoryId.value) n++
  if (brandId.value) n++
  if (platformId.value) n++
  if (tagIds.value.length) n++
  return n
})

const safeNumber = (value: unknown) => {
  const number = Number(value)
  return Number.isFinite(number) ? number : 0
}
const money = (value?: number | null) => `¥${safeNumber(value).toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`
const initials = (name: string) => name.slice(0, 2)
const purchaseDate = (asset: AssetSummary) => asset.primaryPurchaseDate || asset.purchaseDate || '未记录'
const categoryLabel = (asset: AssetSummary) =>
  asset.categoryId ? categoryNamePath(categories.value, asset.categoryId) || asset.categoryPath || '未分类' : asset.categoryPath || '未分类'
const statusClass = (value: AssetStatus) =>
  ({ '使用中': 'active', '已闲置': 'idle', '待出售': 'pending', '已出售': 'sold', '已丢弃': 'discarded' }[value])
const priceBadgeClass = (rate?: number | null) => {
  if (rate == null) return 'flat'
  return Number(rate) < 0 ? 'drop' : Number(rate) > 0 ? 'rise' : 'flat'
}
const formatPriceRate = (rate: number) => {
  const num = Number(rate)
  return `${num < 0 ? '↓' : num > 0 ? '↑' : '—'}${Math.abs(num).toFixed(1)}%`
}
function openRecordPrice(asset: AssetSummary) {
  priceTargetAsset.value = asset
  priceDialogOpen.value = true
}

const palette = ['#b7ff3c', '#8be9d1', '#ffd166', '#b8c7ff', '#ffb7d5', '#c8f7a1']
const tagStyle = (tag: TagItem) => ({
  backgroundColor: `${tag.color || palette[tag.id % palette.length]}38`,
  borderColor: tag.color || palette[tag.id % palette.length],
  color: '#1b1f18'
})

function flattenTags(nodes: TagNode[]): TagNode[] {
  return nodes.flatMap(node => [node, ...flattenTags(node.children || [])])
}
function categoryNamePath(nodes: CategoryNode[], id: number, parents: string[] = []): string | undefined {
  for (const node of nodes) {
    const path = [...parents, node.name]
    if (node.id === id) return path.join(' / ')
    const found = categoryNamePath(node.children || [], id, path)
    if (found) return found
  }
}

async function load() {
  const current = ++loadId
  const filters = routeFilters.value
  loading.value = true
  error.value = ''
  clearSelection()
  try {
    const result = await fetchAssetsPage({
      ...filters,
      page: currentPage.value,
      pageSize: pageSize.value,
      sortBy: sortBy.value,
      sortOrder: sortOrder.value
    })
    if (current !== loadId) return
    assets.value = result.records
    total.value = result.total
    if (!assets.value.length && total.value && currentPage.value > 1) {
      currentPage.value--
      await load()
    }
  } catch {
    if (current !== loadId) return
    try {
      const all = await fetchAssets(filters)
      if (current !== loadId) return
      const list = Array.isArray(all) ? all : []
      const sorted = sortFallback(list)
      total.value = sorted.length
      const start = (currentPage.value - 1) * pageSize.value
      assets.value = sorted.slice(start, start + pageSize.value)
    } catch (e) {
      if (current === loadId) error.value = (e as Error).message
    }
  } finally {
    if (current === loadId) loading.value = false
  }
}

function sortFallback(items: AssetSummary[]) {
  const getValue = (asset: AssetSummary) =>
    ({
      name: asset.name,
      status: asset.status,
      useDays: safeNumber(asset.useDays),
      avgCostPerDay: safeNumber(asset.avgCostPerDay),
      totalInvest: safeNumber(asset.totalInvest),
      purchaseDate: purchaseDate(asset)
    }[sortBy.value] || '')
  return [...items].sort((left, right) => {
    const a = getValue(left)
    const b = getValue(right)
    const result = typeof a === 'number' && typeof b === 'number' ? a - b : String(a).localeCompare(String(b), 'zh-CN')
    return sortOrder.value === 'asc' ? result : -result
  })
}

function applyFilters() {
  const to = {
    name: 'assets',
    query: {
      q: keyword.value || undefined,
      status: status.value || undefined,
      category_id: categoryId.value || undefined,
      brand_id: brandId.value || undefined,
      platform_id: platformId.value || undefined,
      tag_ids: tagIds.value.join(',') || undefined
    }
  }
  if (router.resolve(to).fullPath !== route.fullPath) return router.replace(to)
  currentPage.value = 1
  return load()
}
function openDetail(id: number) {
  return router.push({ name: 'asset-detail', params: { id }, query: route.query })
}
function resetFilters() {
  keyword.value = ''
  status.value = ''
  categoryId.value = undefined
  brandId.value = undefined
  platformId.value = undefined
  tagIds.value = []
  applyFilters()
}
function changePageSize() {
  currentPage.value = 1
  load()
}
function toggleSort(key: string) {
  if (sortBy.value === key) sortOrder.value = sortOrder.value === 'asc' ? 'desc' : 'asc'
  else {
    sortBy.value = key
    sortOrder.value = key === 'purchaseDate' ? 'desc' : 'asc'
  }
  currentPage.value = 1
  load()
}
function sortIndicator(key: string) {
  return sortBy.value === key ? (sortOrder.value === 'asc' ? '↑' : '↓') : '↕'
}
async function edit(id: number) {
  try {
    workspace.openAssetEditor(await fetchAsset(id))
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}
function openDeleteDialog(asset: AssetSummary) {
  deleteTarget.value = asset
  deleteDialogOpen.value = true
}
async function confirmDelete() {
  if (!deleteTarget.value) return
  deleting.value = true
  try {
    await deleteAsset(deleteTarget.value.id)
    deleteDialogOpen.value = false
    deleteTarget.value = null
    ElMessage.success('物品已删除')
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    deleting.value = false
  }
}

// —— 批量选择与批量操作 ——
function isSelected(id: number) {
  return selectedIds.value.includes(id)
}
function toggleSelect(id: number) {
  selectedIds.value = isSelected(id)
    ? selectedIds.value.filter(v => v !== id)
    : [...selectedIds.value, id]
}
const allPageSelected = computed(() => assets.value.length > 0 && assets.value.every(a => isSelected(a.id)))
function toggleSelectAll() {
  selectedIds.value = allPageSelected.value ? [] : assets.value.map(a => a.id)
}
function clearSelection() {
  selectedIds.value = []
}
function toggleBatchMode() {
  batchMode.value = !batchMode.value
  if (!batchMode.value) {
    clearSelection()
    closeBatchDialog()
  }
}
function openBatchDialog(type: 'status' | 'category' | 'tags') {
  if (!selectedIds.value.length) return
  batchStatus.value = ''
  batchCategoryId.value = undefined
  batchTagMode.value = 'add'
  batchAddTagIds.value = []
  batchRemoveTagIds.value = []
  batchDialog.value = type
  batchDialogOpen.value = true
}
function closeBatchDialog() {
  batchDialogOpen.value = false
}
const batchDialogTitle = computed(() => {
  if (batchDialog.value === 'status') return '批量编辑状态'
  if (batchDialog.value === 'category') return '批量修改分类'
  if (batchDialog.value === 'tags') return '批量添加 / 删除标签'
  return '批量操作'
})
const batchConfirmEnabled = computed(() => {
  if (batchDialog.value === 'status') return Boolean(batchStatus.value)
  if (batchDialog.value === 'category') return batchCategoryId.value != null
  if (batchDialog.value === 'tags') return batchTagMode.value === 'add' ? batchAddTagIds.value.length > 0 : batchRemoveTagIds.value.length > 0
  return false
})
async function runBatch() {
  if (!batchConfirmEnabled.value || !selectedIds.value.length) return
  const payload: AssetBatchPayload = { assetIds: [...selectedIds.value] }
  if (batchDialog.value === 'status') payload.status = batchStatus.value
  else if (batchDialog.value === 'category') payload.categoryId = batchCategoryId.value
  else if (batchDialog.value === 'tags') {
    if (batchTagMode.value === 'add') payload.addTagIds = [...batchAddTagIds.value]
    else payload.removeTagIds = [...batchRemoveTagIds.value]
  }
  batchSaving.value = true
  try {
    await batchUpdateAssets(payload)
    ElMessage.success('批量更新完成')
    closeBatchDialog()
    clearSelection()
    await load()
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    batchSaving.value = false
  }
}

watch(() => route.name === 'assets' ? routeFilters.value : undefined, filters => {
  if (!filters) return
  keyword.value = filters.keyword ?? ''
  status.value = filters.status ?? ''
  categoryId.value = filters.categoryId
  brandId.value = filters.brandId
  platformId.value = filters.platformId
  tagIds.value = filters.tagIds ?? []
  currentPage.value = 1
  load()
}, { immediate: true })
watch(() => workspace.refreshKey, load)

onMounted(async () => {
  const [categoryResult, brandResult, platformResult, tagResult] = await Promise.all([
    fetchCategories().catch(() => [] as CategoryNode[]),
    fetchBrands().catch(() => [] as BrandItem[]),
    fetchPlatforms().catch(() => [] as PlatformItem[]),
    fetchTags().catch(() => [] as TagNode[])
  ])
  categories.value = Array.isArray(categoryResult) ? categoryResult : []
  brands.value = Array.isArray(brandResult) ? brandResult : []
  platforms.value = Array.isArray(platformResult) ? platformResult : []
  tags.value = Array.isArray(tagResult) ? tagResult : []
})
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.page.assets-page { max-width: min(1760px, 100%); }
.assets-page :deep(.page-header) {
  height: auto;
  min-height: 68px;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

/* 1. 曜石黑一体化筛选控制条 */
.assets-dark-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
  padding: 10px 14px;
  margin-bottom: 16px;
  border-radius: 20px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  box-shadow: 0 10px 26px rgba(15, 16, 14, .09);
}
.bar-filters {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.dark-search-box {
  flex: 1 1 240px;
  max-width: 340px;
  height: 38px;
  padding: 0 12px 0 14px;
  border-radius: 999px;
  background: #1a1e17;
  border: 1px solid #2e3429;
  display: flex;
  align-items: center;
  gap: 8px;
  transition: border-color .15s, box-shadow .15s;
}
.dark-search-box:focus-within {
  border-color: var(--dl-lime);
  box-shadow: 0 0 0 2px rgba(183, 255, 60, .2);
}
.search-svg { width: 16px; height: 16px; color: #9ea598; flex: none; }
.dark-search-box input {
  width: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: #fff;
  font-size: 13px;
}
.dark-search-box input::placeholder { color: #8c9386; }
.search-clear {
  width: 20px;
  height: 20px;
  border: 0;
  border-radius: 50%;
  background: #2b3126;
  color: #d6dcd2;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
  display: grid;
  place-items: center;
  flex: none;
}
.search-clear:hover { background: var(--dl-lime); color: var(--dl-black); }

.assets-dark-bar :deep(.dark-filter-control) { width: 136px; flex: none; }
.assets-dark-bar :deep(.dark-filter-control.dark-tag-select) { width: 156px; }
.assets-dark-bar :deep(.dark-cascader) {
  --el-component-size: 38px;
  --el-input-height: 38px;
  height: 38px !important;
  line-height: 38px !important;
  display: inline-flex !important;
  align-items: center;
}
.assets-dark-bar :deep(.dark-cascader .el-input) {
  height: 38px !important;
  --el-input-height: 38px;
}
.assets-dark-bar :deep(.dark-filter-control .el-select__wrapper),
.assets-dark-bar :deep(.dark-cascader .el-input__wrapper) {
  min-height: 38px !important;
  height: 38px !important;
  border-radius: 999px !important;
  background: #1a1e17 !important;
  box-shadow: 0 0 0 1px #2e3429 inset !important;
  padding: 0 14px !important;
}
.assets-dark-bar :deep(.dark-cascader .el-input__inner) {
  height: 36px !important;
  line-height: 36px !important;
}
.assets-dark-bar :deep(.dark-filter-control .el-select__wrapper.is-focused),
.assets-dark-bar :deep(.dark-cascader .el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1.5px var(--dl-lime) inset !important;
}
.assets-dark-bar :deep(.dark-filter-control .el-select__placeholder),
.assets-dark-bar :deep(.dark-filter-control .el-select__selected-item),
.assets-dark-bar :deep(.dark-cascader .el-input__inner),
.assets-dark-bar :deep(.dark-filter-control .el-select__caret),
.assets-dark-bar :deep(.dark-cascader .el-input__suffix) {
  color: #dfe5db !important;
  font-size: 12.5px;
  font-weight: 600;
}
.assets-dark-bar :deep(.dark-filter-control .el-select__placeholder.is-transparent),
.assets-dark-bar :deep(.dark-cascader .el-input__inner::placeholder) {
  color: #8f9789 !important;
}
.assets-dark-bar :deep(.dark-filter-control .el-tag) {
  background: #262c21 !important;
  border-color: #384031 !important;
  color: var(--dl-lime) !important;
  border-radius: 999px;
}

.bar-actions { display: flex; align-items: center; gap: 8px; flex: none; }
.bar-btn-lime {
  height: 38px;
  padding: 0 20px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
  transition: transform .12s, box-shadow .15s;
}
.bar-btn-lime:hover { transform: translateY(-1px); box-shadow: 0 6px 14px rgba(183, 255, 60, .28); }
.bar-btn-ghost {
  height: 38px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: #d6dcd2;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
  transition: border-color .15s, color .15s;
}
.bar-btn-ghost:hover { border-color: var(--dl-lime); color: var(--dl-lime); }

/* 暗黑加载/空态 */
.assets-dark-state {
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
.empty-badge {
  width: 62px;
  height: 62px;
  border-radius: 18px;
  border: 1.5px dashed rgba(183, 255, 60, .6);
  background: rgba(183, 255, 60, .09);
  color: var(--dl-lime);
  display: grid;
  place-items: center;
  font-size: 26px;
}
.assets-dark-state strong { font-size: 18px; font-weight: 800; }
.assets-dark-state p,
.assets-dark-state span { margin: 0; font-size: 13px; color: #9ea598; }
.empty-actions { display: flex; align-items: center; gap: 10px; margin-top: 6px; }

/* 统计与暗黑分段视图切换条 */
.list-meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.meta-left { display: flex; align-items: center; gap: 10px; }
.total-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 14px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #dfe3da;
  font-size: 13px;
  font-weight: 700;
  color: var(--dl-text-secondary);
}
.total-badge b { color: var(--dl-text); font-size: 14.5px; }
.filter-count-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 5px 12px;
  border-radius: 999px;
  background: #f4ffdf;
  border: 1px solid #cce98f;
  color: #365200;
  font-size: 12px;
  font-weight: 700;
}
.filter-count-pill button {
  border: 0;
  background: transparent;
  color: #171915;
  font-weight: 800;
  font-size: 12px;
  cursor: pointer;
  text-decoration: underline;
  padding: 0;
}

/* 批量操作开关：与「共 N 件」徽标同一行，默认不显示勾选框 */
.batch-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 14px;
  border-radius: 999px;
  border: 1px solid #dfe3da;
  background: #fff;
  color: var(--dl-text-secondary);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s, border-color .15s;
}
.batch-toggle svg { width: 15px; height: 15px; flex: none; }
.batch-toggle:hover { border-color: var(--dl-black); color: var(--dl-text); }
.batch-toggle.on {
  background: var(--dl-black);
  border-color: var(--dl-black);
  color: var(--dl-lime);
}

.view-seg-dark {
  display: inline-flex;
  padding: 4px;
  border-radius: 999px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  gap: 4px;
}
.view-seg-dark button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #aeb6a8;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .15s, color .15s;
}
.view-seg-dark button svg { width: 14px; height: 14px; flex: none; }
.view-seg-dark button:hover { color: #fff; }
.view-seg-dark button.active { background: var(--dl-lime); color: var(--dl-black); }

/* 2A. 卡片视图（保持干净白卡结构，适度放大与精致化） */
.asset-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 20px;
}
.asset-card {
  padding: 15px;
  border: 1px solid #e3e6de;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  transition: transform .16s ease, box-shadow .16s ease, border-color .16s ease;
}
.asset-card:hover,
.asset-card:focus-visible {
  outline: 0;
  transform: translateY(-3px);
  border-color: var(--dl-black);
  box-shadow: 0 14px 30px rgba(15, 16, 14, .09);
}
.asset-visual {
  position: relative;
  height: 156px;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 18px;
  background: var(--dl-bg-alt);
  border: 1px solid #ebeee7;
}
.asset-visual.soft { background: #f3f9e8; }
.asset-visual img {
  width: 100%;
  height: 100%;
  min-width: 0;
  min-height: 0;
  max-width: 100%;
  max-height: 100%;
  object-fit: cover;
  display: block;
  transition: transform .22s ease;
}
.asset-card:hover .asset-visual img { transform: scale(1.03); }
.asset-visual strong { font-size: 30px; color: var(--dl-text-secondary); }

.status-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 11.5px;
  font-weight: 800;
  white-space: nowrap;
}
.status-pill.floating { position: absolute; top: 10px; right: 10px; box-shadow: 0 4px 10px rgba(15, 16, 14, .12); }
.status-pill.active { background: var(--dl-lime); border-color: #9fe81e; color: var(--dl-black); }
.status-pill.idle { background: #eef0eb; border-color: #cfd5c9; color: #4e554b; }
.status-pill.pending { background: #fff0d5; border-color: #f3c46b; color: #8f5600; }
.status-pill.sold { background: #def8ef; border-color: #8be9d1; color: #146c52; }
.status-pill.discarded { background: #f0eaf0; border-color: #d6c8d8; color: #6c5370; }

.price-badge {
  position: absolute;
  left: 10px;
  bottom: 10px;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 700;
  backdrop-filter: blur(6px);
  max-width: calc(100% - 20px);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.price-badge.drop, .list-price-pill.drop { background: rgba(230, 248, 239, .96); color: #167a47; border: 1px solid #a8e2c5; }
.price-badge.rise, .list-price-pill.rise { background: rgba(253, 236, 234, .96); color: #bd3c28; border: 1px solid #f4bdb4; }
.price-badge.flat, .list-price-pill.flat { background: rgba(241, 243, 238, .96); color: #545c50; border: 1px solid #d7ddd1; }

.asset-body { padding-top: 13px; display: flex; flex-direction: column; flex: 1; }
.asset-body h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 800;
  line-height: 1.3;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.asset-category {
  margin: 5px 0 0;
  font-size: 12px;
  color: var(--dl-text-secondary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.card-investment {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 10px;
  margin: 10px 0 2px;
  padding: 8px 10px;
  border-radius: var(--dl-radius-sm);
  background: var(--dl-black);
  color: #c6cdc0;
  font-size: 11px;
  font-weight: 600;
}
.card-investment strong {
  min-width: 0;
  max-width: 100%;
  margin-inline-start: auto;
  color: var(--dl-lime);
  font-size: 18px;
  font-weight: 800;
  line-height: 1.25;
  text-align: end;
  overflow-wrap: anywhere;
}
.asset-facts {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin: 10px 0 0;
  line-height: 1.4;
}
.asset-facts dt {
  font-size: 11px;
  color: var(--dl-text-secondary);
}
.asset-facts dd {
  margin: 2px 0 0;
  font-size: 12px;
  font-weight: 700;
  overflow-wrap: anywhere;
}
.asset-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-height: 26px;
  margin-top: 9px;
}
.asset-tag {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  border: 1px solid transparent;
  font-size: 10.5px;
  font-weight: 700;
  white-space: nowrap;
}
.asset-tag.lg { height: 24px; padding: 0 10px; font-size: 11.5px; }

.card-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid #eff1ec;
}

.action-chip {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #e2e6dd;
  background: #f7f8f5;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  transition: background .14s, border-color .14s, color .14s;
}
.action-chip:hover { border-color: var(--dl-black); color: var(--dl-text); background: #fff; }
.action-chip.lime { background: #ecffc9; border-color: #c5ec7c; color: #365200; }
.action-chip.lime:hover { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.action-chip.danger { background: #fff2f0; border-color: #f6ceca; color: var(--dl-danger); }
.action-chip.danger:hover { background: var(--dl-danger); border-color: var(--dl-danger); color: #fff; }
.action-chip.lg { height: 32px; padding: 0 13px; font-size: 12.5px; }

/* 2B. 列表视图（曜石黑表头 + 大封面大字号重构） */
.asset-list-shell {
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #dfe3da;
  box-shadow: 0 10px 28px rgba(15, 16, 14, .06);
}
.table-scroll { overflow-x: auto; }
.assets-table {
  width: 100%;
  min-width: 1020px;
  border-collapse: collapse;
  font-size: 13.5px;
}
.assets-table thead tr {
  background: var(--dl-black);
}
.assets-table th {
  padding: 16px 14px;
  color: #b5bcb0;
  font-size: 12.5px;
  font-weight: 700;
  text-align: left;
  white-space: nowrap;
  border-bottom: 1px solid #262b22;
}
.assets-table th.sortable { cursor: pointer; user-select: none; transition: color .14s; }
.assets-table th.sortable:hover,
.assets-table th.sorted { color: #fff; }
.sort-icon { margin-left: 4px; color: #6b7366; font-size: 12px; }
.assets-table th.sorted .sort-icon { color: var(--dl-lime); }

.assets-table td {
  padding: 14px 14px;
  border-bottom: 1px solid #eef0eb;
  color: var(--dl-text-secondary);
  vertical-align: middle;
  white-space: nowrap;
}
.assets-table tbody tr {
  cursor: pointer;
  transition: background .12s;
}
.assets-table tbody tr:hover { background: #f8ffec; }
.assets-table tbody tr:last-child td { border-bottom: 0; }

.list-item-name {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 220px;
}
.list-thumb {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  overflow: hidden;
  background: var(--dl-bg);
  border: 1px solid #e3e6de;
  display: flex;
  align-items: center;
  justify-content: center;
  flex: none;
  font-size: 14px;
  font-weight: 800;
  color: var(--dl-text-secondary);
}
.list-thumb img {
  width: 100%;
  height: 100%;
  min-width: 0;
  min-height: 0;
  max-width: 100%;
  max-height: 100%;
  object-fit: cover;
  display: block;
}
.list-name-copy { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.list-name-copy strong {
  font-size: 15px;
  font-weight: 800;
  color: var(--dl-text);
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 260px;
}
.list-name-copy small { font-size: 12px; color: var(--dl-muted); }

.cell-category { font-size: 13.5px; color: var(--dl-text); font-weight: 500; }
.cell-num { font-size: 13.5px; color: var(--dl-text-secondary); }
.cell-total { font-size: 16px; font-weight: 800; color: var(--dl-text); }
.list-tags { display: flex; align-items: center; gap: 6px; }
.observed-cell { display: inline-flex; align-items: center; gap: 6px; }
.observed-cell strong { font-size: 14px; color: var(--dl-text); }
.list-price-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11.5px;
  font-weight: 700;
}
.muted-cell { color: var(--dl-muted); }
.col-actions { text-align: right; }
.row-actions { display: inline-flex; align-items: center; gap: 8px; }

/* 分页栏 */
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}
.asset-pagination :deep(.el-pager li.is-active) {
  background: var(--dl-black) !important;
  color: var(--dl-lime) !important;
  border-radius: 10px;
  font-weight: 800;
}
.asset-pagination :deep(.el-pager li),
.asset-pagination :deep(.btn-prev),
.asset-pagination :deep(.btn-next) {
  border-radius: 10px;
  font-weight: 600;
}

.delete-confirm-card {
  padding: 16px 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #e6e9e1;
}
.delete-confirm-card strong { display: block; font-size: 14px; color: var(--dl-text); }
.delete-confirm-card p { margin: 8px 0 0; font-size: 12.5px; color: var(--dl-text-secondary); line-height: 1.6; }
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

/* 3. 批量选择与批量操作 */
.asset-check {
  width: 26px;
  height: 26px;
  border-radius: 9px;
  border: 1.5px solid #cdd3c6;
  background: #fff;
  color: transparent;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background .14s, border-color .14s, color .14s, box-shadow .14s;
  flex: none;
}
.asset-check svg { width: 14px; height: 14px; }
.asset-check:hover { border-color: var(--dl-black); }
.asset-check.on {
  background: var(--dl-lime);
  border-color: var(--dl-black);
  color: var(--dl-black);
  box-shadow: 0 0 0 2px rgba(183, 255, 60, .35);
}
.asset-visual .asset-check {
  position: absolute;
  top: 8px;
  left: 8px;
  z-index: 2;
  box-shadow: 0 4px 10px rgba(15, 16, 14, .14);
}
.col-check { width: 46px; text-align: center; }
.assets-table thead .asset-check { background: #1a1e17; border-color: #3a4133; }
.assets-table thead .asset-check.on { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }

.batch-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 10px 14px;
  margin-bottom: 16px;
  border-radius: 16px;
  background: #f4ffdf;
  border: 1px solid #cce98f;
  box-shadow: 0 8px 22px rgba(15, 16, 14, .06);
}
.batch-bar-left { display: flex; align-items: center; gap: 12px; }
.batch-count { font-size: 13px; font-weight: 700; color: #365200; }
.batch-count b { font-size: 15px; }
.batch-link {
  border: 0;
  background: transparent;
  color: #365200;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  text-decoration: underline;
  padding: 0;
}
.batch-link:hover { color: #171915; }
.batch-link:disabled { opacity: .45; cursor: not-allowed; text-decoration: none; }
.batch-bar-right { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.batch-btn {
  height: 34px;
  padding: 0 16px;
  border-radius: 999px;
  border: 1px solid var(--dl-black);
  background: #fff;
  color: var(--dl-text);
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .14s, color .14s;
}
.batch-btn:hover:not(:disabled) { background: var(--dl-black); color: var(--dl-lime); }
.batch-btn:disabled { opacity: .45; cursor: not-allowed; }

/* 批量操作弹窗 */
.batch-dialog-body { padding: 4px 2px 0; }
.batch-field { margin-bottom: 18px; }
.batch-field:last-child { margin-bottom: 0; }
.batch-label { display: block; margin-bottom: 8px; font-size: 12.5px; font-weight: 700; color: var(--dl-text-secondary); }
.batch-status-options { display: flex; flex-wrap: wrap; gap: 8px; }
.batch-status-pill { cursor: pointer; height: 30px; padding: 0 14px; }
.batch-status-pill.on { box-shadow: 0 0 0 2px var(--dl-black); }
.batch-tag-mode { display: inline-flex; padding: 4px; border-radius: 999px; background: var(--dl-black); gap: 4px; }
.batch-tag-mode button {
  height: 30px;
  padding: 0 16px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #aeb6a8;
  font-size: 12.5px;
  font-weight: 700;
  cursor: pointer;
  transition: background .14s, color .14s;
}
.batch-tag-mode button.active { background: var(--dl-lime); color: var(--dl-black); }
.batch-cascader,
.batch-tag-select { width: 100%; }
.batch-dialog-count {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(183, 255, 60, .16);
  color: var(--dl-lime);
  border: 1px solid rgba(183, 255, 60, .4);
  font-size: 11px;
  font-weight: 700;
}
.batch-confirm-btn {
  height: 38px;
  min-width: 104px;
  padding: 0 20px;
  border-radius: 999px;
  border: 0;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 12.5px;
  font-weight: 800;
  cursor: pointer;
}
.batch-confirm-btn:disabled { opacity: .45; cursor: not-allowed; }

@media (max-width: 1560px) {
  .dark-search-box { flex: 1 1 190px; }
  .assets-dark-bar :deep(.dark-filter-control) { width: 116px; }
  .assets-dark-bar :deep(.dark-filter-control.dark-tag-select) { width: 128px; }
  .assets-table th,
  .assets-table td { padding: 13px 10px; }
  .list-item-name { min-width: 186px; gap: 11px; }
  .list-name-copy strong { max-width: 170px; font-size: 14.5px; }
  .action-chip.lg { padding: 0 10px; font-size: 12px; }
  .row-actions { gap: 6px; }
}
@media (max-width: 1320px) {
  .asset-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 980px) {
  .asset-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .dark-search-box { max-width: none; flex-basis: 100%; }
}
@media (max-width: 640px) {
  .asset-grid { grid-template-columns: 1fr; }
  .assets-dark-bar :deep(.dark-filter-control),
  .assets-dark-bar :deep(.dark-filter-control.dark-tag-select) { width: calc(50% - 4px); }
}
</style>

<!-- 暗核下拉菜单、级联选择器弹层与删除弹窗（非 scoped，精准限定在 assets-dark-* 类名内） -->
<style>
.assets-dark-popper.el-popper {
  background: #151813 !important;
  border: 1px solid #2e3429 !important;
  border-radius: 16px !important;
  box-shadow: 0 18px 42px rgba(0, 0, 0, .42) !important;
  overflow: hidden;
}
.assets-dark-popper .el-popper__arrow::before {
  background: #151813 !important;
  border-color: #2e3429 !important;
}
.assets-dark-popper .el-select-dropdown__item {
  color: #d8ded4 !important;
  font-size: 13px;
  font-weight: 600;
  height: 38px;
  line-height: 38px;
  border-radius: 10px;
  margin: 2px 6px;
  padding: 0 12px;
}
.assets-dark-popper .el-select-dropdown__item.is-hovering,
.assets-dark-popper .el-select-dropdown__item:hover {
  background: #23281f !important;
  color: #fff !important;
}
.assets-dark-popper .el-select-dropdown__item.is-selected {
  background: rgba(183, 255, 60, .14) !important;
  color: var(--dl-lime) !important;
  font-weight: 800;
}
.assets-dark-popper .el-select-dropdown__empty {
  color: #8c9386 !important;
}

/* 级联选择器（全部分类）暗核主题，彻底替换惨白默认弹窗 */
.assets-dark-cascader-popper .el-cascader-panel {
  border: 0 !important;
  background: #151813 !important;
}
.assets-dark-cascader-popper .el-cascader-menu {
  border-right: 1px solid #262c21 !important;
  color: #d8ded4 !important;
  min-width: 176px;
}
.assets-dark-cascader-popper .el-cascader-menu:last-child {
  border-right: 0 !important;
}
.assets-dark-cascader-popper .el-cascader-node {
  height: 38px;
  line-height: 38px;
  margin: 2px 6px;
  border-radius: 10px;
  color: #d8ded4 !important;
  font-size: 13px;
  font-weight: 600;
}
.assets-dark-cascader-popper .el-cascader-node:not(.is-disabled):hover,
.assets-dark-cascader-popper .el-cascader-node:not(.is-disabled):focus {
  background: #23281f !important;
  color: #fff !important;
}
.assets-dark-cascader-popper .el-cascader-node.in-active-path,
.assets-dark-cascader-popper .el-cascader-node.is-active,
.assets-dark-cascader-popper .el-cascader-node.is-selectable.in-checked-path {
  background: rgba(183, 255, 60, .14) !important;
  color: var(--dl-lime) !important;
  font-weight: 800;
}
.assets-dark-cascader-popper .el-radio__inner {
  background: #1d211a !important;
  border-color: #4a5343 !important;
}
.assets-dark-cascader-popper .el-radio__input.is-checked .el-radio__inner {
  background: var(--dl-lime) !important;
  border-color: var(--dl-lime) !important;
}
.assets-dark-cascader-popper .el-radio__input.is-checked .el-radio__inner::after {
  background: var(--dl-black) !important;
}
.assets-dark-cascader-popper .el-cascader-node__postfix {
  color: #8c9386 !important;
}

/* 删除弹窗曜石黑顶栏 */
.assets-dark-dialog.el-dialog {
  padding: 0 !important;
  border-radius: 22px !important;
  overflow: hidden;
  background: var(--dl-bg) !important;
  border: 1px solid #cfd4c8;
  box-shadow: 0 24px 60px rgba(15, 16, 14, .22);
}
.assets-dark-dialog .el-dialog__header { padding: 0 !important; margin: 0 !important; }
.assets-dark-dialog .el-dialog__body { padding: 18px 22px !important; background: var(--dl-bg) !important; }
.assets-dark-dialog .el-dialog__footer {
  padding: 14px 22px !important;
  background: #fff !important;
  border-top: 1px solid #e4e7e1;
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}
.assets-dialog-head {
  width: 100%;
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.assets-dialog-head h3 { margin: 0; font-size: 17px; font-weight: 800; color: #fff; }
.assets-dialog-right { display: flex; align-items: center; gap: 10px; }
.assets-dark-dialog .danger-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: rgba(217, 75, 75, .2);
  color: #ff9c9c;
  border: 1px solid rgba(217, 75, 75, .45);
  font-size: 11px;
  font-weight: 700;
}
.assets-dark-dialog .dark-close-circle {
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
}
.assets-dark-dialog .dark-close-circle:hover {
  border-color: var(--dl-lime);
  color: var(--dl-lime);
}
</style>
