<template>
  <section class="external-api-shell">
    <!-- 曜石黑遥测概览条 -->
    <header class="dark-banner">
      <div class="banner-copy">
        <span class="eyebrow mono">CONNECTION LAB</span>
        <h2>外接服务中心</h2>
        <p>密钥、地址与超时配置统一保存在数据库中；保存后密钥不回显，启用后可即时进行连通性测试。</p>
      </div>
      <div class="banner-metric">
        <span class="metric-label">已就绪服务</span>
        <strong class="mono"><b>{{ configuredCount }}</b> / {{ services.length }}</strong>
      </div>
    </header>

    <!-- 分组连接器选择栏 -->
    <div class="service-groups">
      <section v-for="group in serviceGroups" :key="group.key" class="card service-group">
        <header class="group-head">
          <strong>{{ group.label }}</strong>
          <span>{{ group.note }}</span>
        </header>
        <div class="service-rail" role="tablist" :aria-label="group.label">
          <button
            v-for="service in group.services"
            :key="service.code"
            type="button"
            role="tab"
            :aria-selected="selectedCode === service.code"
            class="service-tile"
            :class="{ active: selectedCode === service.code, ready: isReady(service) }"
            @click="selectService(service.code)"
          >
            <span class="tile-mark mono">{{ service.mark }}</span>
            <div class="tile-copy">
              <strong>{{ service.name }}</strong>
              <small>{{ isReady(service) ? '已启用 · 可测试' : service.requiresApiKey ? '待配置' : '已启用' }}</small>
            </div>
            <i class="tile-dot" aria-hidden="true" />
          </button>
        </div>
      </section>
    </div>

    <!-- 左右独立分离：曜石黑顶栏配置卡 + 曜石黑顶栏实时测试卡 -->
    <div class="external-api-grid">
      <section class="modular-panel">
        <div class="panel-dark-head">
          <div class="panel-head-left">
            <span class="service-mark mono">{{ selected.mark }}</span>
            <div>
              <span class="head-sub">{{ selected.kind === 'mt' ? '私有图库连接器' : '第三方服务连接器' }}</span>
              <h3>{{ selected.name }}</h3>
            </div>
          </div>
          <span class="head-state mono" :class="{ ready: isReady(selected) }">
            {{ isReady(selected) ? 'READY' : 'DRAFT' }}
          </span>
        </div>

        <div class="panel-body">
          <p class="service-description">{{ selected.description }}</p>
          <el-form label-position="top" class="dl-form" @submit.prevent>
            <el-form-item label="服务地址">
              <el-input v-model="form.baseUrl" :placeholder="selected.endpointHint" />
            </el-form-item>

            <el-form-item v-if="selected.requiresApiKey" :label="selected.keyLabel">
              <el-input
                v-model="form.apiKey"
                type="password"
                show-password
                :placeholder="keyPlaceholder"
                autocomplete="new-password"
                @focus="prepareApiKey"
                @input="apiKeyEdited = true"
              />
            </el-form-item>
            <div v-else class="no-key-hint">该连接器无需单独保存 API Key。</div>

            <div class="form-row">
              <el-form-item label="鉴权方式">
                <el-select v-model="form.authType">
                  <el-option label="API Key" value="API_KEY" />
                  <el-option label="无需鉴权" value="NONE" />
                </el-select>
              </el-form-item>
              <el-form-item label="超时时间 (ms)">
                <el-input-number v-model="form.timeoutMs" :min="1000" :max="120000" :step="1000" />
              </el-form-item>
            </div>

            <el-form-item label="扩展配置 JSON">
              <el-input v-model="form.configJson" type="textarea" :rows="3" :placeholder="selected.configHint" />
            </el-form-item>

            <div class="toggle-line">
              <div>
                <strong>启用此服务</strong>
                <span>{{ selected.requiresApiKey ? '未启用或未保存密钥的服务不会参与业务查询。' : '关闭后该站内搜图服务不会参与封面候选。' }}</span>
              </div>
              <el-switch v-model="form.enabled" />
            </div>

            <div class="save-row">
              <span class="key-hint">
                {{ selected.requiresApiKey ? (form.apiKeyConfigured ? '密钥已安全保存（掩码显示）' : '尚未保存密钥') : '无需保存密钥' }}
              </span>
              <PrimaryButton label="保存配置" :loading="saving" @click="save" />
            </div>
          </el-form>
        </div>
      </section>

      <section class="modular-panel">
        <div class="panel-dark-head">
          <div>
            <span class="head-sub lime mono">LIVE TEST</span>
            <h3>{{ selected.testTitle }}</h3>
          </div>
          <span class="endpoint-chip mono">{{ selected.endpoint }}</span>
        </div>

        <div class="panel-body">
          <template v-if="selected.kind === 'mt'">
            <div class="mode-seg">
              <button type="button" :class="{ active: mode === 'KEYWORD' }" @click="mode = 'KEYWORD'">关键字</button>
              <button type="button" :class="{ active: mode === 'CLIP' }" @click="mode = 'CLIP'">CLIP 语义</button>
            </div>
            <div class="query-row">
              <el-input v-model="query" placeholder="例如：相机、户外、猫" @keyup.enter="runTest()" />
              <PrimaryButton label="测试搜索" :loading="testing" @click="runTest()" />
            </div>
            <p class="test-note">
              {{ mode === 'CLIP' ? 'CLIP 需要 MT Photos 已完成智能识别与向量索引。' : '关键字搜索依赖图库文件名、元数据或文本信息。' }}
            </p>
          </template>

          <template v-else-if="selected.kind === 'search'">
            <div class="query-row">
              <el-input v-model="query" placeholder="例如：索尼 A7C、机械键盘" @keyup.enter="runTest()" />
              <PrimaryButton label="测试搜索" :loading="testing" @click="runTest()" />
            </div>
            <p class="test-note">请求将使用已保存的地址、密钥与扩展配置；结果仅用于连通性校验。</p>
          </template>

          <template v-else>
            <p class="test-note">remove.bg 无免费健康检查接口，此操作仅校验已保存的服务地址和 API Key，不消耗抠图额度。</p>
            <PrimaryButton label="校验配置" :loading="testing" @click="runTest()" />
          </template>

          <div v-if="testError" class="test-error">{{ testError }}</div>

          <div v-else-if="mtResults" class="result-box">
            <div class="result-summary">
              <strong class="mono">{{ mtResults.totalCount }}</strong>
              <span>条返回结果 · {{ mtResults.mode === 'CLIP' ? 'CLIP 语义' : '关键字' }}</span>
            </div>
            <div v-if="mtResults.items.length" class="result-grid">
              <article
                v-for="item in mtResults.items"
                :key="item.id"
                class="result-item"
                @click="preview({ url: item.thumbnailUrl, title: item.fileName || `图库文件 #${item.id}`, caption: detailsOf(item) })"
              >
                <div class="result-thumb"><img :src="item.thumbnailUrl" :alt="item.fileName || `图库文件 ${item.id}`" /></div>
                <div class="result-copy">
                  <strong>{{ item.fileName || `图库文件 #${item.id}` }}</strong>
                  <p>{{ detailsOf(item) }}</p>
                </div>
              </article>
            </div>
            <div v-else class="empty-result">搜索成功，但图库未返回匹配照片。</div>
            <div v-if="mtResults.totalPages > 1" class="pagination-row">
              <button type="button" :disabled="mtResults.page === 1 || testing" @click="loadMtPage(mtResults.page - 1)">上一页</button>
              <span class="mono">{{ mtResults.page }} / {{ mtResults.totalPages }}</span>
              <button type="button" :disabled="mtResults.page === mtResults.totalPages || testing" @click="loadMtPage(mtResults.page + 1)">下一页</button>
            </div>
          </div>

          <div v-else-if="genericResult" class="result-box">
            <div class="result-summary">
              <strong class="mono">{{ genericResult.resultCount }}</strong>
              <span>{{ genericResult.message }}</span>
            </div>
            <div v-if="genericResult.items.length" class="result-grid">
              <article
                v-for="(item, index) in genericResult.items"
                :key="item.originalUrl || index"
                class="result-item"
                @click="item.originalUrl && preview({ url: item.originalUrl, title: item.title || `结果 #${index + 1}`, caption: item.sourceUrl || selected.name })"
              >
                <div v-if="item.thumbnailUrl" class="result-thumb"><img :src="item.thumbnailUrl" :alt="item.title || '搜索结果'" /></div>
                <div class="result-copy">
                  <strong>{{ item.title || `搜索结果 #${index + 1}` }}</strong>
                  <p>{{ item.sourceUrl || selected.name }}</p>
                </div>
              </article>
            </div>
            <div v-else class="empty-result">{{ genericResult.message }}</div>
          </div>

          <div v-else class="test-empty-dark">
            <span class="empty-glyph">⌁</span>
            <strong>等待测试请求</strong>
            <p>{{ selected.kind === 'check' ? '保存凭据后点击校验配置。' : '保存地址和密钥后运行一次查询验证连接。' }}</p>
          </div>
        </div>
      </section>
    </div>

    <!-- 曜石黑顶栏图片预览弹窗 -->
    <el-dialog
      v-model="previewVisible"
      :show-close="false"
      width="min(880px, calc(100vw - 36px))"
      class="settings-dark-dialog"
      align-center
      destroy-on-close
    >
      <template #header>
        <div class="settings-dialog-head">
          <div>
            <span class="eyebrow mono">IMAGE PREVIEW</span>
            <h3>{{ previewItem?.title }}</h3>
          </div>
          <button type="button" class="dark-close-circle" aria-label="关闭" @click="previewVisible = false">×</button>
        </div>
      </template>
      <div v-if="previewItem" class="preview-stage">
        <img :src="previewItem.url" :alt="previewItem.title" />
        <p>{{ previewItem.caption }}</p>
      </div>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import type { ExternalApiConfig, ExternalApiTestResponse, MtPhotosSearchItem, MtPhotosSearchResponse } from '@/types'
import { fetchExternalApiConfigs, saveExternalApiConfig, testExternalApiConfig, testMtPhotosSearch } from '@/api/settings'
import PrimaryButton from '@/components/PrimaryButton.vue'

type ServiceKind = 'mt' | 'search' | 'check'
type Service = {
  code: string; mark: string; name: string; description: string; endpoint: string; endpointHint: string
  keyLabel: string; configHint: string; kind: ServiceKind; testTitle: string; group: 'network' | 'utility'; requiresApiKey: boolean
}

const services: Service[] = [
  { code: 'JD_UNION_PRODUCT_SEARCH', mark: 'JD', name: '京东联盟商品搜索', description: '京东联盟正式商品接口，需要 AppKey、AppSecret 与联盟推广位。', endpoint: 'POST /JD_UNION_PRODUCT_SEARCH/test', endpointHint: 'https://api.jd.com/routerjson', keyLabel: '京东 AppSecret', configHint: '{"appKey":"","unionId":"","siteId":""}', kind: 'search', testTitle: '京东联盟测试', group: 'network', requiresApiKey: true },
  { code: 'TAOBAO_UNION_PRODUCT_SEARCH', mark: 'TB', name: '淘宝联盟商品搜索', description: '淘宝联盟正式物料搜索，可返回商品主图。', endpoint: 'POST /TAOBAO_UNION_PRODUCT_SEARCH/test', endpointHint: 'https://eco.taobao.com/router/rest', keyLabel: '淘宝 AppSecret', configHint: '{"appKey":"","adzoneId":""}', kind: 'search', testTitle: '淘宝联盟测试', group: 'network', requiresApiKey: true },
  { code: 'ICECAT_PRODUCT_CATALOG', mark: 'IC', name: 'Icecat 产品目录', description: '面向数码产品的官方规格和产品图目录，建议使用品牌 + 型号。', endpoint: 'POST /ICECAT_PRODUCT_CATALOG/test', endpointHint: 'https://live.icecat.biz/api', keyLabel: 'Icecat 凭据', configHint: '{"language":"zh"}', kind: 'search', testTitle: 'Icecat 目录测试', group: 'network', requiresApiKey: true },
  { code: 'BRAVE_IMAGE_SEARCH', mark: 'BR', name: 'Brave 图片搜索', description: '稳定的独立图片搜索 API，用作通用封面兜底。', endpoint: 'POST /BRAVE_IMAGE_SEARCH/test', endpointHint: 'https://api.search.brave.com/res/v1/images/search', keyLabel: 'Brave Subscription Token', configHint: '{"country":"CN","searchLang":"zh-hans","safeSearch":"strict"}', kind: 'search', testTitle: 'Brave 图片搜索测试', group: 'network', requiresApiKey: true },
  { code: 'SERPAPI_GOOGLE_IMAGES', mark: 'SG', name: 'SerpApi Google 商品图片', description: '可用 site: 参数限制来源域名，返回稳定的结构化缩略图。', endpoint: 'POST /SERPAPI_GOOGLE_IMAGES/test', endpointHint: 'https://serpapi.com/search.json', keyLabel: 'SerpApi API Key', configHint: '{"domains":["jd.com","taobao.com","tmall.com"],"gl":"cn","hl":"zh-CN"}', kind: 'search', testTitle: 'Google 商品图片测试', group: 'network', requiresApiKey: true },
  { code: 'MT_PHOTOS', mark: 'MT', name: 'MT Photos 图库', description: '按关键词或 CLIP 语义查询私有图库，并由后端代理缩略图。', endpoint: 'POST /gateway/search', endpointHint: 'https://photos.example.com', keyLabel: 'API Key', configHint: '可选，例如 {"galleryIds":[1,2]}', kind: 'mt', testTitle: '图库搜索测试', group: 'utility', requiresApiKey: true },
  { code: 'REMOVE_BG', mark: 'RB', name: 'remove.bg 智能抠图', description: '在保存封面时自动去除背景；测试不会发起图片处理，不消耗额度。', endpoint: 'POST /REMOVE_BG/test', endpointHint: 'https://api.remove.bg/v1.0/removebg', keyLabel: 'remove.bg API Key', configHint: '此服务不需要扩展配置', kind: 'check', testTitle: '配置校验', group: 'utility', requiresApiKey: true }
]

const selectedCode = ref(services[0].code)
const configs = ref<ExternalApiConfig[]>([])
const saving = ref(false)
const testing = ref(false)
const query = ref('')
const mode = ref<'KEYWORD' | 'CLIP'>('CLIP')
const apiKeyEdited = ref(false)
const mtResults = ref<MtPhotosSearchResponse | null>(null)
const genericResult = ref<ExternalApiTestResponse | null>(null)
const testError = ref('')
const previewVisible = ref(false)
const previewItem = ref<{ url: string; title: string; caption: string } | null>(null)

const form = reactive<ExternalApiConfig & { apiKey: string; cseId: string }>({
  apiCode: 'MT_PHOTOS', displayName: 'MT Photos 图库', baseUrl: '', authType: 'API_KEY', apiKey: '', cseId: '',
  apiKeyConfigured: false, maskedApiKey: null, configJson: '', timeoutMs: 15000, enabled: false
})

const selected = computed(() => services.find(item => item.code === selectedCode.value) || services[0])
const serviceGroups = computed(() => [
  { key: 'network', label: '网络图片搜索', note: '京东联盟 / 淘宝联盟 / Icecat / Brave / Google', services: services.filter(item => item.group === 'network') },
  { key: 'utility', label: '图库与图像处理', note: 'MT Photos 私有图库 / remove.bg 去背景', services: services.filter(item => item.group === 'utility') }
])
const configuredCount = computed(() => services.filter(isReady).length)
const keyPlaceholder = computed(() => (form.apiKeyConfigured ? '留空则保留当前密钥' : `粘贴 ${selected.value.name} 的 API Key`))

function configOf(code: string) { return configs.value.find(item => item.apiCode === code) }
function isReady(service: Service) { const config = configOf(service.code); return Boolean(config?.enabled && (!service.requiresApiKey || config.apiKeyConfigured)) }
function parseConfig(raw?: string | null) { try { return raw ? JSON.parse(raw) as Record<string, unknown> : {} } catch { return {} } }
function loadConfig(config?: ExternalApiConfig) {
  const defaults = selected.value
  const extra = parseConfig(config?.configJson)
  apiKeyEdited.value = false
  Object.assign(form, {
    apiCode: defaults.code,
    displayName: config?.displayName || defaults.name,
    baseUrl: config?.baseUrl || defaults.endpointHint,
    authType: config?.authType || 'API_KEY',
    apiKey: config?.apiKeyConfigured ? (config.maskedApiKey || '********') : '',
    cseId: typeof extra.cseId === 'string' ? extra.cseId : '',
    apiKeyConfigured: config?.apiKeyConfigured || false,
    maskedApiKey: config?.maskedApiKey || null,
    configJson: config?.configJson || '',
    timeoutMs: config?.timeoutMs || (defaults.code === 'REMOVE_BG' ? 120000 : 15000),
    enabled: config?.enabled || false
  })
}
function prepareApiKey() { if (!apiKeyEdited.value && form.apiKeyConfigured) form.apiKey = '' }
function selectService(code: string) { selectedCode.value = code; mtResults.value = null; genericResult.value = null; testError.value = ''; loadConfig(configOf(code)) }
async function load() { try { configs.value = await fetchExternalApiConfigs(); loadConfig(configOf(selectedCode.value)) } catch (error) { ElMessage.error((error as Error).message) } }
async function save() {
  if (!form.baseUrl.trim()) { ElMessage.warning('请填写服务地址'); return }
  saving.value = true
  try {
    const saved = await saveExternalApiConfig(selected.value.code, {
      displayName: form.displayName,
      baseUrl: form.baseUrl,
      authType: form.authType,
      apiKey: apiKeyEdited.value && form.apiKey ? form.apiKey : undefined,
      configJson: form.configJson || undefined,
      timeoutMs: form.timeoutMs,
      enabled: form.enabled
    })
    const index = configs.value.findIndex(item => item.apiCode === saved.apiCode)
    if (index >= 0) configs.value[index] = saved
    else configs.value.push(saved)
    loadConfig(saved)
    ElMessage.success(`${selected.value.name} 配置已保存`)
  } catch (error) {
    ElMessage.error((error as Error).message)
  } finally {
    saving.value = false
  }
}
async function runTest(page = 1) {
  if (selected.value.kind !== 'check' && !query.value.trim()) { ElMessage.warning('请输入搜索词'); return }
  testing.value = true; testError.value = ''; mtResults.value = null; genericResult.value = null
  try {
    if (selected.value.kind === 'mt') mtResults.value = await testMtPhotosSearch({ query: query.value.trim(), mode: mode.value, page })
    else genericResult.value = await testExternalApiConfig(selected.value.code, { query: query.value.trim() || undefined })
  } catch (error) {
    testError.value = (error as Error).message
  } finally {
    testing.value = false
  }
}
function loadMtPage(page: number) { runTest(page) }
function detailsOf(item: MtPhotosSearchItem) { return [item.id && `ID ${item.id}`, item.fileType, item.capturedAt].filter(Boolean).join(' · ') || 'MT Photos 文件记录' }
function preview(item: { url: string; title: string; caption: string }) { previewItem.value = item; previewVisible.value = true }
onMounted(load)
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.external-api-shell { display: grid; gap: 16px; }

.dark-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 22px 26px;
  border-radius: 24px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
}
.eyebrow {
  display: block;
  font-size: 10.5px;
  font-weight: 800;
  letter-spacing: .14em;
  color: var(--dl-lime);
}
.banner-copy h2 { margin: 6px 0 6px; font-size: 22px; font-weight: 800; }
.banner-copy p { margin: 0; max-width: 660px; font-size: 12.5px; color: #a7aea1; line-height: 1.6; }
.banner-metric {
  flex: none;
  padding: 12px 18px;
  border-radius: 16px;
  background: #171b14;
  border: 1px solid #2c3228;
  text-align: right;
}
.metric-label { display: block; font-size: 10.5px; color: #9ea598; }
.banner-metric strong { display: block; margin-top: 4px; font-size: 22px; color: #a7aea1; }
.banner-metric strong b { color: var(--dl-lime); }

.service-groups { display: grid; gap: 14px; }
.service-group { padding: 16px 18px; border: 1px solid #e3e6de; }
.group-head { display: flex; align-items: baseline; gap: 10px; margin-bottom: 12px; }
.group-head strong { font-size: 13.5px; font-weight: 800; color: var(--dl-text); }
.group-head span { font-size: 11.5px; color: var(--dl-muted); }

.service-rail { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 10px; }
.service-tile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 14px;
  border: 1.5px solid #e5e8e0;
  background: #fafbf8;
  text-align: left;
  cursor: pointer;
  transition: border-color .14s, background .14s, box-shadow .14s;
}
.service-tile:hover { border-color: #aeb6a8; background: #fff; }
.service-tile.active {
  border-color: var(--dl-black);
  background: #f6ffdf;
  box-shadow: 0 0 0 2px var(--dl-lime);
}
.tile-mark {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: var(--dl-bg-alt);
  color: var(--dl-text);
  font-size: 10.5px;
  font-weight: 800;
  display: grid;
  place-items: center;
  flex: none;
}
.service-tile.active .tile-mark { background: var(--dl-black); color: var(--dl-lime); }
.tile-copy { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.tile-copy strong { font-size: 12px; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tile-copy small { font-size: 10.5px; color: var(--dl-muted); }
.service-tile.ready .tile-copy small { color: #167a47; font-weight: 600; }
.tile-dot { width: 7px; height: 7px; border-radius: 50%; background: #d0d5cb; flex: none; }
.service-tile.ready .tile-dot { background: #29c477; }

.external-api-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, .95fr);
  gap: 18px;
  align-items: start;
}
.modular-panel {
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #e3e6de;
  box-shadow: 0 8px 24px rgba(15, 16, 14, .05);
}
.panel-dark-head {
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.panel-head-left { display: flex; align-items: center; gap: 12px; }
.service-mark {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 13px;
  font-weight: 800;
  display: grid;
  place-items: center;
  flex: none;
}
.head-sub { display: block; font-size: 10.5px; color: #9ea598; font-weight: 700; }
.head-sub.lime { color: var(--dl-lime); letter-spacing: .1em; }
.panel-dark-head h3 { margin: 2px 0 0; font-size: 17px; font-weight: 800; }
.head-state {
  padding: 3px 10px;
  border-radius: 999px;
  background: #22261f;
  border: 1px solid #32382d;
  color: #aeb6a8;
  font-size: 10.5px;
  font-weight: 800;
}
.head-state.ready { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.endpoint-chip {
  padding: 4px 10px;
  border-radius: 999px;
  background: #1a1e17;
  border: 1px solid #2e3429;
  color: #c2c8bd;
  font-size: 10px;
  max-width: 240px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.panel-body { padding: 20px 22px 22px; }
.service-description { margin: 0 0 16px; font-size: 12px; color: var(--dl-text-secondary); line-height: 1.6; }
.no-key-hint { margin: 0 0 16px; padding: 10px 12px; border-radius: 12px; background: #f4ffdf; border: 1px solid #cce98f; color: #365200; font-size: 12px; }
.form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.form-row :deep(.el-input-number) { width: 100%; }

.toggle-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 0;
  margin: 6px 0 16px;
  border-top: 1px solid #eef0eb;
  border-bottom: 1px solid #eef0eb;
}
.toggle-line strong { display: block; font-size: 13px; }
.toggle-line span { display: block; margin-top: 3px; font-size: 11px; color: var(--dl-text-secondary); }
.save-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.key-hint { font-size: 11.5px; color: var(--dl-muted); }

.mode-seg {
  display: inline-flex;
  padding: 4px;
  margin-bottom: 12px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  gap: 4px;
}
.mode-seg button {
  height: 30px;
  padding: 0 14px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}
.mode-seg button.active { background: var(--dl-black); color: var(--dl-lime); }

.query-row { display: flex; gap: 10px; align-items: center; }
.query-row :deep(.el-input__wrapper) { min-height: 42px; border-radius: 999px; box-shadow: 0 0 0 1px #dce0d6 inset; }
.test-note { margin: 10px 0 16px; font-size: 11.5px; color: var(--dl-text-secondary); line-height: 1.55; }
.test-error { padding: 12px 14px; border-radius: 14px; background: #fdecec; border: 1px solid #f5c6c6; color: var(--dl-danger); font-size: 12px; }

.test-empty-dark {
  min-height: 240px;
  padding: 28px;
  border-radius: 18px;
  background: var(--dl-black);
  border: 1px solid #262b22;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
}
.empty-glyph { font-size: 28px; color: var(--dl-lime); }
.test-empty-dark strong { font-size: 14px; }
.test-empty-dark p { margin: 0; max-width: 240px; font-size: 11.5px; color: #9ea598; line-height: 1.55; }

.result-box { border: 1px solid #dfe3da; border-radius: 16px; overflow: hidden; background: #fafbf8; }
.result-summary { display: flex; align-items: baseline; gap: 8px; padding: 12px 14px; background: #fff; border-bottom: 1px solid #ecefe8; }
.result-summary strong { font-size: 22px; font-weight: 800; color: var(--dl-text); }
.result-summary span { font-size: 11.5px; color: var(--dl-text-secondary); }
.result-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; padding: 12px; }
.result-item {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 9px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #e6eae1;
  cursor: zoom-in;
}
.result-item:hover { border-color: var(--dl-black); }
.result-thumb { width: 58px; height: 52px; border-radius: 9px; overflow: hidden; background: var(--dl-bg); flex: none; }
.result-thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
.result-copy { min-width: 0; flex: 1; }
.result-copy strong,
.result-copy p { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.result-copy strong { font-size: 12px; }
.result-copy p { margin: 3px 0 0; font-size: 10.5px; color: var(--dl-muted); }
.empty-result { padding: 26px 14px; text-align: center; font-size: 12px; color: var(--dl-muted); }

.pagination-row { display: flex; align-items: center; justify-content: center; gap: 12px; padding: 12px; background: #fff; border-top: 1px solid #ecefe8; }
.pagination-row button { height: 30px; padding: 0 12px; border-radius: 999px; border: 1px solid #dce0d6; background: #fff; font-size: 11.5px; font-weight: 700; cursor: pointer; }
.pagination-row button:disabled { opacity: .4; cursor: not-allowed; }
.pagination-row span { font-size: 11.5px; color: var(--dl-text-secondary); }

.preview-stage { border-radius: 14px; background: var(--dl-black); overflow: hidden; display: grid; gap: 10px; }
.preview-stage img { display: block; max-width: 100%; max-height: min(68vh, 720px); margin: auto; object-fit: contain; }
.preview-stage p { margin: 0; padding: 0 16px 14px; color: #b5bcb0; font-size: 11.5px; }

@media (max-width: 1280px) {
  .service-rail { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 1040px) {
  .external-api-grid { grid-template-columns: 1fr; }
  .service-rail { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .dark-banner { flex-direction: column; align-items: flex-start; }
  .service-rail, .form-row, .result-grid { grid-template-columns: 1fr; }
  .query-row { flex-direction: column; align-items: stretch; }
}
</style>
