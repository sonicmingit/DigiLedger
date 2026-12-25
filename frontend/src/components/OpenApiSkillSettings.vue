<template>
  <section class="open-api-settings" v-loading="loading">
    <div v-if="loadError" class="error-card" role="alert">
      <strong>无法加载开放接入配置</strong>
      <span>{{ loadError }}</span>
      <button type="button" class="dark-ghost-btn" @click="load">重试</button>
    </div>

    <template v-else>
      <!-- 曜石黑 Agent 接入总览条 -->
      <header class="dark-banner">
        <div>
          <span class="eyebrow mono">DIGILEDGER · AGENT ACCESS</span>
          <h2>让 Agent 帮你管理物品</h2>
          <p>查询物品、支出和心愿，也可以把照片和交易凭证整理成待确认的录入概述。</p>
        </div>
        <span class="banner-state" :class="{ enabled: savedEnabled }">
          <i />{{ savedEnabled ? '开放 API 已启用' : '开放 API 未启用' }}
        </span>
      </header>

      <div class="access-grid">
        <!-- 左：访问配置（曜石黑顶栏） -->
        <section class="modular-card">
          <div class="card-dark-head">
            <div>
              <h3>访问配置</h3>
              <p>Skill 与 MCP 共用 Bearer Token、启用状态与读写权限</p>
            </div>
            <span class="head-chip mono">{{ settings.allowWrite ? 'READ / WRITE' : 'READ ONLY' }}</span>
          </div>

          <div class="card-body">
            <el-form label-position="top" class="dl-form" @submit.prevent>
              <el-form-item label="Skill / 开放 API 地址">
                <el-input v-model="connectionUrl" type="url" />
                <span class="hint">填写 Agent 能访问的系统地址，保留 /api/open/v1 后缀（保存在当前浏览器）。</span>
              </el-form-item>

              <el-form-item label="访问权限">
                <el-radio-group v-model="settings.allowWrite" :disabled="saving">
                  <el-radio :value="false">只读 · 查询账本和图库</el-radio>
                  <el-radio :value="true">读写 · 维护账本和上传图片</el-radio>
                </el-radio-group>
              </el-form-item>

              <div class="toggle-row">
                <div>
                  <strong>启用开放 API / MCP</strong>
                  <p class="hint">关闭后，Skill 与 MCP 的请求都会被拒绝。</p>
                </div>
                <el-switch v-model="settings.enabled" :disabled="!settings.tokenConfigured || saving" />
              </div>

              <div class="token-status">
                <span class="mono">{{ settings.tokenConfigured ? `Token：${settings.tokenPrefix || ''}…` : '尚未生成 Token' }}</span>
                <button type="button" class="secondary-button compact-pill" :disabled="saving || loading || rotating" @click="rotate">
                  {{ rotating ? '生成中…' : settings.tokenConfigured ? '重新生成 Token' : '生成 Token' }}
                </button>
              </div>

              <div v-if="token" class="token-box">
                <strong>请保存此 Token，离开页面后无法再次查看</strong>
                <el-input :model-value="token" type="password" show-password readonly autocomplete="off" />
                <div class="token-actions">
                  <button type="button" class="mini-lime-btn" @click="copy(token)">复制 Token</button>
                  <button type="button" class="text-button" @click="token = ''">已保存，隐藏</button>
                </div>
              </div>

              <div class="save-row">
                <span class="hint">{{ settings.allowWrite ? '读写权限可修改当前账本的所有物品。' : '只读权限适合日常查询。' }}</span>
                <PrimaryButton label="保存配置" :loading="saving" :disabled="loading || rotating" @click="save" />
              </div>
            </el-form>
          </div>
        </section>

        <!-- 右：Skill 安装指引（曜石黑顶栏） -->
        <section class="modular-card">
          <div class="card-dark-head">
            <div>
              <h3>安装 sonic-svc-数码账本</h3>
              <p>支持读取 SKILL.md 的 Agent；脚本需要 Python 3.9+，本机裁图另需 Pillow</p>
            </div>
            <a class="download-pill" :href="resourceUrl('digiledger-skill.zip')" download="digiledger-skill.zip">
              下载 ZIP ↓
            </a>
          </div>

          <div class="card-body">
            <ol class="steps">
              <li>
                <strong>下载或更新 Skill</strong>
                <p>解压后将 <code>sonic-svc-digiledger</code> 放入 Agent 的技能目录；如有旧版 <code>digiledger</code> 请先移出。</p>
              </li>
              <li>
                <strong>重新加载技能</strong>
                <p>确认目录内直接包含 <code>SKILL.md</code>，随后重新加载技能或重启 Agent。</p>
              </li>
              <li>
                <strong>配置环境变量</strong>
                <div class="shell-seg">
                  <button type="button" :class="{ active: shell === 'powershell' }" @click="shell = 'powershell'">PowerShell</button>
                  <button type="button" :class="{ active: shell === 'bash' }" @click="shell = 'bash'">macOS / Linux</button>
                </div>
                <div class="dark-code-block">
                  <pre class="mono">{{ envExample }}</pre>
                  <button type="button" class="code-copy-btn" @click="copy(envExample)">复制示例</button>
                </div>
                <p>将占位符换成本机 Token，凭据无需写入技能文件。</p>
              </li>
              <li>
                <strong>开始使用</strong>
                <p class="example">“根据这些相机照片和订单截图整理资料，先列出缺项给我确认。”</p>
              </li>
            </ol>
          </div>
        </section>
      </div>

      <!-- 从照片到商品入库 -->
      <section class="card guide-card" aria-label="商品录入流程">
        <div class="section-head">
          <div>
            <h3>从照片到商品入库</h3>
            <p class="hint">提供商品照片、铭牌、订单或出售截图，Agent 会整理成待确认的录入概述。</p>
          </div>
          <a class="doc-pill" :href="resourceUrl('intake.md')" target="_blank" rel="noopener">完整录入说明 ↗</a>
        </div>
        <div class="intake-grid">
          <div class="intake-step">
            <span class="step-num mono">01</span>
            <strong>识图并匹配商品</strong>
            <p class="hint">按型号和订单查重，核对凭证并补齐规格和质保；缺封面时从实拍、图库或公开商品图挑选。</p>
          </div>
          <div class="intake-step">
            <span class="step-num mono">02</span>
            <strong>核对概述并确认</strong>
            <p class="hint">逐件列出可填项与缺项并说明图片用途；缺主购日期或金额时补问，质保默认按 12 个月登记。</p>
          </div>
          <div class="intake-step">
            <span class="step-num mono">03</span>
            <strong>上传照片并写入账本</strong>
            <p class="hint">先预览居中 1:1 封面，确认后保存封面与附件；有出售记录时先核验购买记录再写入。</p>
          </div>
        </div>
      </section>

      <!-- Remote MCP -->
      <section class="modular-card">
        <div class="card-dark-head">
          <div>
            <span class="eyebrow mono">REMOTE MCP</span>
            <h3>通过 MCP 连接账本</h3>
            <p>基于 Streamable HTTP 直接远程连接，无需安装 Skill 或启动本地进程</p>
          </div>
          <a class="dark-doc-link" :href="resourceUrl('mcp.md')" target="_blank" rel="noopener">MCP 接入说明 ↗</a>
        </div>
        <div class="card-body mcp-grid">
          <div class="mcp-left">
            <el-form label-position="top" class="dl-form" @submit.prevent>
              <el-form-item label="MCP 服务地址">
                <el-input id="digiledger-mcp-url" v-model="mcpUrl" type="url" placeholder="https://你的系统地址/api/open/mcp" />
              </el-form-item>
            </el-form>
            <p class="hint">默认路径 /api/open/mcp；修改后点击上方“保存配置”存于当前浏览器。</p>
            <dl class="facts-list">
              <div><dt>传输方式</dt><dd class="mono">Streamable HTTP</dd></div>
              <div><dt>身份验证</dt><dd class="mono">Authorization: Bearer &lt;同一个 Token&gt;</dd></div>
              <div><dt>可用操作</dt><dd>查询账本与 MT Photos 图库；读写权限可管理购买/出售记录并导入图片。</dd></div>
            </dl>
          </div>
          <div class="mcp-right">
            <strong class="config-label">客户端配置示例</strong>
            <div class="dark-code-block">
              <pre class="mono">{{ mcpExample }}</pre>
              <button type="button" class="code-copy-btn" @click="copyMcp">复制 MCP 配置</button>
            </div>
            <p class="hint">将 &lt;你的 Token&gt; 替换为生成的 Token；客户端选择 HTTP / Streamable HTTP。</p>
          </div>
        </div>
      </section>

      <!-- 对外 API 文档 -->
      <section class="card guide-card">
        <div class="section-head">
          <div>
            <h3>对外 API 文档</h3>
            <p class="hint mono">基地址 /api/open/v1 · JSON 响应 { code, data, msg }</p>
          </div>
          <div class="doc-links">
            <a class="doc-pill" :href="resourceUrl('api.md')" target="_blank" rel="noopener">完整接口说明 ↗</a>
            <a class="doc-pill" :href="resourceUrl('openapi.json')" target="_blank" rel="noopener">OpenAPI JSON ↗</a>
          </div>
        </div>

        <div class="table-scroll">
          <table class="cap-table">
            <thead>
              <tr>
                <th scope="col">业务范围</th>
                <th scope="col">只读权限</th>
                <th scope="col">读写权限新增</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="entry in apiCapabilities" :key="entry.area">
                <th scope="row">{{ entry.area }}</th>
                <td>{{ entry.read }}</td>
                <td>{{ entry.write }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="boundary-note">Token 仅保护开放接口；公网接入请使用 HTTPS，并将管理页面及内部 API 置于可信网络或网关认证之后。</p>
      </section>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import axios from 'axios'
import { apiClient } from '@/auth'
import { ElMessage } from 'element-plus'
import { dlConfirm } from '@/utils/confirm'
import PrimaryButton from './PrimaryButton.vue'

interface AccessSettings { enabled: boolean; allowWrite: boolean; tokenConfigured: boolean; tokenPrefix?: string }

const apiRoot = (import.meta.env.VITE_API_BASE || '/api').replace(/\/+$/, '')
const apiUrl = new URL(`${apiRoot}/`, window.location.href)
const resourceUrl = (file: string) => new URL(`agent-resources/${file}`, apiUrl).href
const connectionUrl = ref(new URL('open/v1', apiUrl).href)
const mcpUrl = ref(new URL('open/mcp', apiUrl).href)
const connectionStorageKey = `digiledger.agent-connections:${apiUrl.href}`

try {
  const saved = JSON.parse(localStorage.getItem(connectionStorageKey) || '{}')
  if (typeof saved.apiUrl === 'string') connectionUrl.value = saved.apiUrl
  if (typeof saved.mcpUrl === 'string') mcpUrl.value = saved.mcpUrl
} catch { /* ignore storage errors */ }

const mcpExample = computed(() =>
  JSON.stringify(
    { mcpServers: { digiledger: { type: 'http', url: mcpUrl.value.trim(), headers: { Authorization: 'Bearer <你的 Token>' } } } },
    null,
    2
  )
)

const settings = reactive<AccessSettings>({ enabled: false, allowWrite: false, tokenConfigured: false })
const token = ref('')
const loading = ref(true)
const saving = ref(false)
const rotating = ref(false)
const loadError = ref('')
const savedEnabled = ref(false)
const shell = ref<'powershell' | 'bash'>('powershell')

const envExample = computed(() =>
  shell.value === 'powershell'
    ? `$env:DIGILEDGER_API_URL = '${connectionUrl.value.replace(/'/g, "''")}'\n$env:DIGILEDGER_API_TOKEN = '<你的 Token>'`
    : `export DIGILEDGER_API_URL='${connectionUrl.value.replace(/'/g, "'\"'\"'")}'\nexport DIGILEDGER_API_TOKEN='<你的 Token>'`
)

const apiCapabilities = [
  { area: '物品和字典', read: '筛选物品、详情、上代候选、分类和标签', write: '新增、局部编辑和删除物品' },
  { area: '购买和出售', read: '查询购买、出售明细及成本', write: '录入、修改和删除对应记录' },
  { area: '心愿单', read: '查询心愿、关注价和价格历史', write: '新增或编辑心愿、记录关注价' },
  { area: '统计和升级路线', read: '查询资产总览、支出与路线图', write: '—' },
  { area: '图片和 MT Photos', read: '查找封面、预览方图、查看凭证和图库', write: '保存方图、上传图片或导入图库缩略图' }
]

async function request<T>(method: 'GET' | 'POST' | 'PUT', data?: unknown): Promise<T> {
  const response = await apiClient.request<{ code: number; data: T; msg: string }>({
    method,
    url: `/settings/open-api${method === 'POST' ? '/token' : ''}`,
    data
  })
  if (response.data.code !== 200) throw new Error(response.data.msg || '操作失败')
  return response.data.data
}

function errorMessage(error: unknown) {
  return axios.isAxiosError(error) ? error.response?.data?.msg || error.message : (error as Error).message
}

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    Object.assign(settings, await request<AccessSettings>('GET'))
    savedEnabled.value = settings.enabled
  } catch (error) {
    loadError.value = errorMessage(error)
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    connectionUrl.value = validConnectionUrl(connectionUrl.value)
    mcpUrl.value = validConnectionUrl(mcpUrl.value)
    await request('PUT', { enabled: settings.enabled, allowWrite: settings.allowWrite })
    let stored = true
    try { localStorage.setItem(connectionStorageKey, JSON.stringify({ apiUrl: connectionUrl.value, mcpUrl: mcpUrl.value })) }
    catch { stored = false }
    await load()
    if (stored) ElMessage.success('开放 API / MCP 配置已保存')
    else ElMessage.warning('权限配置已保存；浏览器无法保存连接地址，本次页面仍可使用')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function rotate() {
  if (settings.tokenConfigured) {
    try {
      await dlConfirm({
        title: '重新生成 API Token',
        message: '确认重新生成开放 API 访问令牌？',
        detail: '重新生成后，旧 Token 会立即失效，请同步更新 Skill 和 MCP 客户端的连接配置。',
        badge: '高风险操作',
        confirmText: '确认重新生成',
        tone: 'warn',
      })
    } catch { return }
  }
  rotating.value = true
  try {
    token.value = (await request<{ token: string }>('POST')).token
    settings.tokenConfigured = true
    settings.tokenPrefix = token.value.slice(0, 11)
    ElMessage.success('Token 已生成，请复制并妥善保存')
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    rotating.value = false
  }
}

async function copy(value: string) {
  try { await navigator.clipboard.writeText(value); ElMessage.success('已复制') }
  catch { ElMessage.warning('浏览器不支持复制，请选中文字手动复制') }
}

function validConnectionUrl(value: string) {
  let url: URL
  try { url = new URL(value.trim()) } catch { throw new Error('请填写完整的 HTTP 或 HTTPS 连接地址') }
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.search || url.hash) {
    throw new Error('连接地址仅支持 HTTP / HTTPS，请通过 Authorization 配置 Token，勿在地址中包含凭据、查询参数或片段')
  }
  return url.href.replace(/\/+$/, '')
}

async function copyMcp() {
  try { mcpUrl.value = validConnectionUrl(mcpUrl.value); await copy(mcpExample.value) }
  catch (error) { ElMessage.error(errorMessage(error)) }
}

onMounted(load)
</script>

<style scoped>
.mono { font-family: var(--dl-font-mono); }
.open-api-settings { display: grid; gap: 18px; }

.error-card {
  padding: 32px;
  border-radius: 24px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  text-align: center;
}
.error-card span { font-size: 12.5px; color: #ff9c9c; }
.dark-ghost-btn {
  height: 36px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid #353b30;
  background: #1c2019;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  cursor: pointer;
}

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
.eyebrow { display: block; font-size: 10.5px; font-weight: 800; letter-spacing: .14em; color: var(--dl-lime); }
.dark-banner h2 { margin: 6px 0 6px; font-size: 22px; font-weight: 800; }
.dark-banner p { margin: 0; font-size: 12.5px; color: #a7aea1; line-height: 1.6; }

.banner-state {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border-radius: 999px;
  background: #1c2019;
  border: 1px solid #32382d;
  color: #b5bcb0;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}
.banner-state i { width: 7px; height: 7px; border-radius: 50%; background: #7a8075; }
.banner-state.enabled { background: var(--dl-lime); border-color: var(--dl-lime); color: var(--dl-black); }
.banner-state.enabled i { background: var(--dl-black); }

.access-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.15fr); gap: 18px; align-items: start; }
.modular-card {
  border-radius: 24px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #e3e6de;
  box-shadow: 0 8px 24px rgba(15, 16, 14, .05);
}
.card-dark-head {
  padding: 18px 22px;
  background: var(--dl-black);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}
.card-dark-head h3 { margin: 2px 0 0; font-size: 17px; font-weight: 800; }
.card-dark-head p { margin: 3px 0 0; font-size: 11.5px; color: #9ea598; }
.head-chip {
  padding: 3px 10px;
  border-radius: 999px;
  background: #1c2019;
  border: 1px solid #32382d;
  color: var(--dl-lime);
  font-size: 10.5px;
  font-weight: 800;
  white-space: nowrap;
}
.download-pill {
  flex: none;
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  background: var(--dl-lime);
  color: var(--dl-black);
  font-size: 12px;
  font-weight: 800;
  text-decoration: none;
  white-space: nowrap;
}
.dark-doc-link {
  flex: none;
  padding: 6px 12px;
  border-radius: 999px;
  border: 1px solid #32382d;
  background: #1c2019;
  color: var(--dl-lime);
  font-size: 12px;
  font-weight: 700;
  text-decoration: none;
  white-space: nowrap;
}
.card-body { padding: 20px 22px 22px; }
.hint { font-size: 11.5px; color: var(--dl-text-secondary); line-height: 1.6; margin: 4px 0 0; display: block; }

.toggle-row,
.token-status,
.save-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 16px;
}
.toggle-row { padding: 14px 0; border-top: 1px solid #eef0eb; border-bottom: 1px solid #eef0eb; }
.toggle-row strong { font-size: 13px; }
.token-status { font-size: 12px; color: var(--dl-text-secondary); flex-wrap: wrap; }
.compact-pill { height: 36px; font-size: 12px; }

.token-box {
  margin-top: 14px;
  padding: 14px 16px;
  border-radius: 14px;
  background: #f4ffdf;
  border: 1px solid #cce98f;
  display: grid;
  gap: 10px;
}
.token-box strong { font-size: 12px; color: #365200; }
.token-actions { display: flex; align-items: center; gap: 10px; }
.mini-lime-btn {
  height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}

.steps { padding-left: 20px; margin: 0; display: grid; gap: 18px; font-size: 13px; }
.steps li strong { display: block; font-size: 13.5px; font-weight: 800; }
.steps li p { margin: 5px 0 0; font-size: 12px; color: var(--dl-text-secondary); line-height: 1.6; overflow-wrap: anywhere; }
.steps code { padding: 1px 6px; border-radius: 6px; background: var(--dl-bg-alt); font-family: var(--dl-font-mono); font-size: 11.5px; }
.steps .example { color: var(--dl-text); padding: 8px 12px; border-radius: 10px; background: #f4ffdf; border: 1px solid #d4ee9c; font-weight: 600; }

.shell-seg {
  display: inline-flex;
  padding: 3px;
  margin: 8px 0;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  gap: 3px;
}
.shell-seg button {
  height: 28px;
  padding: 0 12px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: var(--dl-text-secondary);
  font-size: 11.5px;
  font-weight: 700;
  cursor: pointer;
}
.shell-seg button.active { background: var(--dl-black); color: var(--dl-lime); }

.dark-code-block {
  position: relative;
  padding: 14px 16px;
  border-radius: 14px;
  background: #131611;
  border: 1px solid #282e24;
  color: #e4e9df;
}
.dark-code-block pre { margin: 0 0 10px; font-size: 11.5px; line-height: 1.65; white-space: pre-wrap; overflow-wrap: anywhere; }
.code-copy-btn {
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

.guide-card { padding: 22px 24px; border: 1px solid #e3e6de; }
.section-head { display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.section-head h3 { margin: 0; font-size: 17px; font-weight: 800; }
.doc-links { display: flex; gap: 8px; flex-wrap: wrap; }
.doc-pill {
  display: inline-flex;
  align-items: center;
  height: 32px;
  padding: 0 12px;
  border-radius: 999px;
  background: var(--dl-bg-alt);
  color: var(--dl-text);
  font-size: 12px;
  font-weight: 700;
  text-decoration: none;
}
.doc-pill:hover { background: var(--dl-black); color: var(--dl-lime); }

.intake-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; margin-top: 16px; }
.intake-step {
  padding: 16px;
  border-radius: 16px;
  background: #fafbf8;
  border: 1px solid #e8ece3;
}
.step-num {
  display: inline-grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: var(--dl-black);
  color: var(--dl-lime);
  font-size: 11px;
  font-weight: 800;
  margin-bottom: 10px;
}
.intake-step strong { display: block; font-size: 13.5px; margin-bottom: 4px; }

.mcp-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.15fr); gap: 24px; }
.config-label { display: block; font-size: 12px; font-weight: 700; color: var(--dl-text-secondary); margin-bottom: 8px; }
.facts-list { margin: 16px 0 0; }
.facts-list div { display: grid; grid-template-columns: 76px minmax(0, 1fr); gap: 12px; padding: 10px 0; border-top: 1px solid #eef0eb; font-size: 12px; }
.facts-list dt { color: var(--dl-muted); font-weight: 600; }
.facts-list dd { margin: 0; color: var(--dl-text); line-height: 1.6; overflow-wrap: anywhere; }

.table-scroll { overflow-x: auto; margin-top: 16px; }
.cap-table { width: 100%; border-collapse: collapse; font-size: 12.5px; }
.cap-table th,
.cap-table td { padding: 12px; text-align: left; border-bottom: 1px solid #eff1ec; }
.cap-table thead th { color: var(--dl-muted); font-size: 11px; font-weight: 700; border-bottom-color: #dfe2db; }
.cap-table tbody th { font-weight: 700; color: var(--dl-text); white-space: nowrap; }
.cap-table tbody tr:last-child th,
.cap-table tbody tr:last-child td { border-bottom: 0; }
.boundary-note { margin: 14px 0 0; font-size: 11.5px; color: var(--dl-muted); line-height: 1.7; }

@media (max-width: 1100px) {
  .access-grid, .mcp-grid, .intake-grid { grid-template-columns: 1fr; }
  .dark-banner { flex-direction: column; align-items: flex-start; }
}
</style>
