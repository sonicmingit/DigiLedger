# DigiLedger

DigiLedger 是一款面向个人、家庭与小团队的数码物品（后端沿用 `asset` 命名）全生命周期管理系统。仓库包含 **Spring Boot + MyBatis** 后端、**Vue 3 + TypeScript + Vite + Element Plus** PC 前端（原 2.0 重构版现已设为默认前端）、**Vue 3 + uni-app / Capacitor** 移动端客户端，以及基于 Docker Compose 的一键部署方案。

> 当前发布版本见根目录 [`VERSION`](VERSION)。

## 核心特性

- **总览与支出分析**：呈现在库/总数、总投入、日均成本与月度趋势，支持按时间、分类、购买类型、平台筛选支出明细与分类占比。
- **物品中心**：记录品牌、型号、序列号、规格参数、状态、标签与 Markdown 备注，支持卡片/列表双视图、价格历史追踪、上代产品关联与附件管理。
- **购买与出售**：支持主购 / 配件 / 服务记录、平台选择与质保自动计算；出售向导记录售出价格、费用、净收入并联动物品状态。
- **封面管理**：支持本地上传、MT Photos 图库选图、外接搜图服务及 remove.bg 一键抠图，所有媒体经私有对象存储与鉴权代理 `/oss/**` 访问。
- **心愿单**：支持目标价/关注价及价格历史追踪，一键标记“已购买”并转为物品。
- **升级路线**支持横向并行设备和纵向独立升级，按每条已保存的升级关系计算购买间隔、价差与实际补款。
- **字典与系统设置**：集中维护物品类别（树形）、品牌与平台（支持内置 SVG 图标与自定义图标上传）、标签（树形）、外接 API 配置与开放接口。
- **Agent Open API 与远程 MCP**：提供 `/api/open/v1` 与 `/api/open/mcp`（Streamable HTTP），内置可下载的 `sonic-svc-数码账本` Skill 包。
- **多端覆盖**：PC Web（`frontend/`）与移动端 H5 / Android APK（`uniapp/`）共用同一后端接口与单人密码会话鉴权。

## 目录结构

```text
├── backend/                 # Spring Boot 后端工程（JDK 17 + MyBatis + Flyway V1~V16 + Agent Skill）
│   ├── src/main/java        # 控制器、服务、Mapper、实体、OpenAPI / MCP 与外部集成
│   ├── src/main/resources   # MyBatis XML、应用配置、Flyway 迁移脚本、内置 Agent Skill
│   ├── src/test/            # Java 单元测试与 Skill Python 测试
│   └── Dockerfile           # 后端容器镜像构建文件
├── frontend/                # PC Web 前端（Vue 3 + TypeScript + Vite + Element Plus，原 fronten2.0）
│   ├── src                  # 页面视图、组件、API 封装、Pinia 状态与样式
│   ├── public               # 公共静态资源
│   └── README.md            # 前端本地开发说明
├── app/                     # 移动端 Android APK 安装包（收录 1.x 终版与 2.x 最新版及说明）
│   ├── digiLedger.v2.0.0.apk    # 2.x 最新版 APK（推荐安装，可覆盖升级自 v1.0.17）
│   ├── digiLedger.v1.0.17.apk   # 1.x 终版归档 APK
│   └── README.md                # 安装包校验、签名延续性与版本说明
├── uniapp/                  # 移动端客户端（Vue 3 + uni-app / Capacitor，支持 H5 与 Android APK）
│   ├── src                  # 移动端页面、组件、主备节点切换与样式
│   ├── android              # Capacitor Android 原生壳工程
│   ├── archive/v1.x         # 移动端 1.x 终版 APK 与旧原型基准图归档
│   └── README.md            # 移动端开发与 APK 打包说明
├── deploy/                  # 统一 Docker Compose 一键部署与 OpenAPI 规范
│   ├── deploy.sh / .ps1     # Linux/macOS 与 Windows 一键拉取构建部署脚本
│   ├── config.env.template  # 部署环境变量模板（首次运行生成本地 config.env）
│   ├── docker-compose.template.yml # Compose 编排模板（前后端容器，外部 MySQL/对象存储）
│   ├── frontend.Dockerfile  # 前端多阶段构建 + Nginx 镜像
│   ├── nginx.conf.template  # 前端 Nginx 反向代理配置模板（/api 与 /oss）
│   ├── openapi.yaml         # 内部 Web API OpenAPI 3.0 规范
│   └── README.md            # 详细部署与旧版 v2 迁移指南
├── docs/                    # 仍在维护的接口契约、需求规格与配置手册
├── logo/                    # DigiLedger 统一品牌图标源文件
├── scripts/                 # 版本递增（bump-version.*）与 Git Hooks 安装（setup-hooks.*）
├── .githooks/               # 合并/推送 main 时的语义化版本号递增校验钩子
├── VERSION                  # 项目统一 SemVer 版本号
└── README.md                # 项目总览说明
```

## 归档分支说明

- **`archive/mobile-v1.x`**（标签 **`mobile-v1.0.17`**）：移动端 1.x 终版归档分支，对应旧版 Figma 原型（`0l4BbT07ZRmYxgNjL89pkz`），内含 `uniapp/archive/v1.x/digiLedger.v1.0.17.apk` 与 7 张旧版原型基准图。安装包副本也已同步放在根目录 [`app/`](app/README.md)。
- **`archive/v2.1.0-pre-reorg`**：目录整理前的完整快照（`v2.1.0`，本地与远端 `origin` 均已保存），内含 `ARCHIVE.md` 归档说明，完整保留了旧版 1.0 前端（原 `frontend/`）、2.0 原目录（`fronten2.0/`）、双版本部署目录（`deploy/v1`、`deploy/v2`）、旧版手工 SQL（`deploy/sql/`）以及历史原型、验收截图与早期设计文档。

如需回溯旧版文件，可直接查看归档分支：

```bash
git checkout archive/mobile-v1.x
# 或回溯目录整理前快照
git checkout archive/v2.1.0-pre-reorg
# 或不切换分支直接读取指定历史文件
git show archive/v2.1.0-pre-reorg:ARCHIVE.md
```

## 后端快速开始

### 单人密码登录

系统使用单一访问密码，无需注册账号或分配角色。启动前需设置环境变量 `DL_AUTH_PASSWORD`（非空，不限制长度）；未设置时业务接口、设置、上传与 `/oss/**` 图片附件均拒绝访问。PC 前端与移动端均提供登录/退出入口，7 天无操作、退出登录或重启后端后需重新登录；登录失败每分钟最多尝试 10 次。

本地 PowerShell 示例（请替换为自己的密码）：

```powershell
$env:DL_AUTH_PASSWORD = '请替换成自己的密码'
cd backend
mvn spring-boot:run
```

Docker 部署在 `deploy/config.env` 中设置 `DL_AUTH_PASSWORD` 后再执行部署脚本。公网须通过 HTTPS 访问并保持 `DL_AUTH_COOKIE_SECURE=true`；本地 HTTP 调试设为 `false`。修改密码环境变量并重启后端即可重置密码并使全部旧会话失效。密码不会保存在前端或数据库中。

跨站 H5 / Capacitor 客户端的 Cookie 与 CORS 配置见 [deploy/README.md](deploy/README.md) 与 [uniapp/README.md](uniapp/README.md)。开放 API / MCP 使用独立 Token 鉴权；对象存储应保持私有，图片和附件通过已鉴权的 `/oss/**` 代理访问。

### 本地开发

1. 安装 JDK 17 与 Maven 3.9+。
2. 启动 MySQL 8；后端启动时自动执行 Flyway 迁移，基线为 `backend/src/main/resources/db/migration/V1__init.sql`（当前已演进至 `V16`）。
3. 按需通过环境变量或本地 profile 覆盖 `backend/src/main/resources/application.yml` 中的数据源与对象存储配置。
4. 在 `backend/` 目录运行：

   ```bash
   mvn spring-boot:run
   ```

5. 默认监听端口为 `http://localhost:8080`（`dev` profile 默认为 `18080`），接口统一返回 `{ code, data, msg }`。

后续任何数据库结构或初始数据调整，都必须在 `backend/src/main/resources/db/migration/` 下新增版本化脚本（如 `V16__add_example.sql`），已执行的迁移不得修改或删除。

### 外接服务配置

MT Photos、京东联盟、淘宝联盟、Icecat、Brave、SerpApi Google 搜图与 remove.bg 的地址、密钥和超时均保存在数据库 `external_api_config` 表中，不再从 `application.yml` 读取。首次启动会自动执行 `V2__seed_external_api_configs.sql` 创建默认禁用记录；在 **系统设置 → 外接 API** 中填入凭据并启用即可使用，详细申请流程见 [docs/外接搜图服务申请与配置手册.md](docs/外接搜图服务申请与配置手册.md)。

### 单元测试

```bash
cd backend
mvn test
```

## 前端快速开始（PC Web）

1. 安装 Node.js 20+（推荐 Node.js 22 LTS，与生产镜像一致）与 npm。
2. 在 `frontend/` 目录运行：

   ```bash
   npm install
   npm run dev
   ```

3. Vite 开发服务器默认监听 `http://localhost:5174`，通过代理将 `/api` 与 `/oss` 转发至 `VITE_PROXY_TARGET`（默认 `http://localhost:18080`；若后端使用默认 8080 端口，启动前设置 `VITE_PROXY_TARGET=http://localhost:8080`）。
4. 类型检查与生产构建：

   ```bash
   npm run build
   npm run preview
   ```

更多前端说明见 [frontend/README.md](frontend/README.md)。

## 移动端（uni-app）与安装包

`uniapp/` 为 H5 与 Android 移动端客户端，支持主备服务器切换、离线/故障读重试与 APK 打包，现已按 2.x 新原型（[Figma](https://www.figma.com/design/1DI2gMTe0vFGbwzRnScggc/%E7%A7%BB%E5%8A%A8%E7%AB%AF)）完成改版重构，并沿用 1.x 的图片代理与原生 Cookie 会话方案。

根目录 [`app/`](app/README.md) 收录了两个可直接安装的 Android APK：

- **2.x 最新版**：[`app/digiLedger.v2.0.0.apk`](app/digiLedger.v2.0.0.apk)（`versionCode: 2000000`，签名与 `v1.0.17` 一致，可直接覆盖升级）
- **1.x 终版归档**：[`app/digiLedger.v1.0.17.apk`](app/digiLedger.v1.0.17.apk)（`versionCode: 1000017`，对应分支 `archive/mobile-v1.x` / 标签 `mobile-v1.0.17`）

校验值、升级路径与跨站 Cookie 登录配置详见 [app/README.md](app/README.md)；开发与发版说明见 [uniapp/README.md](uniapp/README.md)。

## API、MCP 与 Agent Skill

- **对外 Agent API**：`/api/open/v1`，支持 Token 鉴权、只读/读写权限、物品分页/详情/增删改及购销记录维护。
- **远程 MCP**：`/api/open/mcp`，采用 Streamable HTTP（JSON 响应），提供与 Skill 对应的 62 个工具，覆盖数字会员、物品批量修改与多主图，复用相同 Token、启用开关与读写权限。详见 [MCP 接入说明](backend/src/main/resources/agent-skill/sonic-svc-digiledger/references/mcp.md)。
- **Skill 下载与配置**：PC **系统设置 → 开放 API / Skill / MCP** 可生成 Token、查看 MCP 地址并下载 `sonic-svc-数码账本` 技能包；商品识图与核对录入流程见 [商品识图与录入说明](backend/src/main/resources/agent-skill/sonic-svc-digiledger/references/intake.md)。
- **部署后文档入口**：`/api/agent-resources/` 提供 `api.md`、`intake.md`、`mcp.md`、`openapi.json` 与 `digiledger-skill.zip`，源码位于 `backend/src/main/resources/agent-skill/sonic-svc-digiledger/`。
- **内部 Web API 规范**：[deploy/openapi.yaml](deploy/openapi.yaml)。

## Docker 一键部署

部署文件统一集中在 `deploy/`，会从源码构建后端与 `frontend/` 镜像并启动前后端容器；MySQL 与对象存储（MinIO 等）由外部服务提供。

Linux / macOS：

```bash
chmod +x deploy/deploy.sh
./deploy/deploy.sh --force
```

Windows PowerShell：

```powershell
.\deploy\deploy.ps1 -Force
```

首次执行会生成不提交到 Git 的 `deploy/config.env` 与 `deploy/docker-compose.yml`（若检测到旧版遗留的 `deploy/v2/config.env`，会自动复制迁移并保留原文件）。填写外部数据库、对象存储和 `DL_AUTH_PASSWORD` 后，使用 `--force` / `-Force` 完成部署；日常直接运行 `./deploy/deploy.sh` 会自动拉取更新并提示重建。完整说明见 [deploy/README.md](deploy/README.md)。

## 版本管理与 Git Hooks

根目录 [`VERSION`](VERSION) 为单一版本真源，PC 前端自动读取该版本号展示。建议克隆仓库后启用内置钩子（在合并或推送 `main` 时强制校验版本号递增且与 `frontend/package.json` 一致）：

```bash
# Linux / macOS
./scripts/setup-hooks.sh
./scripts/bump-version.sh patch   # 或 minor / major / X.Y.Z
```

```powershell
# Windows PowerShell
.\scripts\setup-hooks.ps1
.\scripts\bump-version.ps1 patch  # 或 minor / major / X.Y.Z
```

## 环境变量一览

| 变量名 | 默认值 | 说明 |
| --- | --- | --- |
| `DL_DB_HOST` | - | 外部 MySQL 主机 |
| `DL_DB_PORT` | `3306` | 外部 MySQL 端口 |
| `DL_DB_NAME` | `digiledger` | 数据库名称 |
| `DL_DB_USER` | - | 外部数据库用户名 |
| `DL_DB_PASS` | - | 外部数据库密码 |
| `DL_SERVER_PORT` | `8080` | Spring Boot 服务端口 |
| `DL_FORWARD_HEADERS_STRATEGY` | 本地 `none` / Compose `framework` | 解析可信反代传递的域名、端口与协议 |
| `DL_FLYWAY_ENABLED` | `true` | 是否在启动时自动执行 Flyway 数据库迁移 |
| `DL_AUTH_PASSWORD` | 空（拒绝业务访问） | 单人登录密码，非空，不限制长度 |
| `DL_AUTH_COOKIE_SECURE` | 本地 `false` / Compose `true` | 公网 HTTPS 必须设为 `true` |
| `DL_AUTH_COOKIE_SAME_SITE` | `lax` | 跨站客户端设为 `none`（需同时开启 HTTPS 与 Secure） |
| `DL_CORS_ALLOWED_ORIGIN_PATTERNS` | 本机开发来源 | 逗号分隔的可信跨域前端来源 |
| `DL_STORAGE_PROVIDER` | `minio` | 对象存储提供方 |
| `DL_STORAGE_ENDPOINT` | - | 外部对象存储服务地址 |
| `DL_STORAGE_REGION` | 空 | 对象存储区域（可选） |
| `DL_STORAGE_BUCKET` | `digiledger` | 上传使用的桶名称 |
| `DL_STORAGE_ACCESS_KEY` | - | 存储 AccessKey |
| `DL_STORAGE_SECRET_KEY` | - | 存储 SecretKey |
| `DL_STORAGE_BASE_URL` | 空 | 可选，用于兼容识别历史完整对象存储 URL |

## 相关文档

- 部署与旧版迁移：[deploy/README.md](deploy/README.md)
- PC 前端说明：[frontend/README.md](frontend/README.md)
- 移动端说明：[uniapp/README.md](uniapp/README.md)
- 移动端 APK 安装包与校验说明：[app/README.md](app/README.md)
- 外接搜图配置手册：[docs/外接搜图服务申请与配置手册.md](docs/外接搜图服务申请与配置手册.md)
- 品牌与平台图标规范：[docs/design/dict-icon-design-rules.md](docs/design/dict-icon-design-rules.md)
- 重构设计契约与接口契约：[docs/figma-rebuild/DESIGN_CONTRACT.md](docs/figma-rebuild/DESIGN_CONTRACT.md)、[docs/figma-rebuild/API_CONTRACT.md](docs/figma-rebuild/API_CONTRACT.md)
- 升级路线接口说明：[docs/reference/upgrade-route-api.md](docs/reference/upgrade-route-api.md)
- 对外 Open API / MCP 文档：[api.md](backend/src/main/resources/agent-skill/sonic-svc-digiledger/references/api.md)、[mcp.md](backend/src/main/resources/agent-skill/sonic-svc-digiledger/references/mcp.md)
