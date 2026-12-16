# DigiLedger Docker 部署说明

本目录提供 **后端（`backend/`）+ 默认 PC 前端（`frontend/`）** 的统一 Docker Compose 一键部署方案。Compose 仅构建并启动后端与前端反代容器，MySQL 与对象存储（MinIO 等）由外部服务提供。

## 目录结构

```text
deploy/
├── deploy.sh                   # Linux / macOS 一键拉取更新与部署脚本
├── deploy.ps1                  # Windows PowerShell 一键拉取更新与部署脚本
├── config.env.template         # 部署环境变量模板（已提交）
├── docker-compose.template.yml # Docker Compose 编排模板（已提交）
├── frontend.Dockerfile         # 前端多阶段构建与 Nginx 镜像定义
├── nginx.conf.template         # 前端容器内 Nginx 反向代理配置模板（/api、/oss）
├── openapi.yaml                # 内部 Web API OpenAPI 3.0 规范
├── README.md                   # 本部署说明
├── config.env                  # 本地实际配置（首次运行生成，Git 已忽略，含凭据）
└── docker-compose.yml          # 本地实际编排文件（每次部署按模板刷新，Git 已忽略）
```

## 安全与网络前置要求

部署前必须在本地 `deploy/config.env` 中设置 `DL_AUTH_PASSWORD`（非空，不限制长度），没有默认密码；未设置时所有业务数据均拒绝访问。已有部署的 `config.env` 会保留，请确认该变量已填写。

公网通过 HTTPS 访问时保持 `DL_AUTH_COOKIE_SECURE=true`；仅本机 HTTP 调试才设为 `false`。登录后 7 天未操作会过期；退出登录或重启后端后需重新登录。修改环境变量中的密码并重建后端即可重置密码，同时使全部旧会话失效。

PC 前端与 API 推荐通过内置 Nginx 同源反代。跨站 H5 / Capacitor Android 需要 `DL_AUTH_COOKIE_SAME_SITE=none`、`DL_AUTH_COOKIE_SECURE=true` 和 HTTPS，并通过 `DL_CORS_ALLOWED_ORIGIN_PATTERNS` 列出准确的客户端来源（例如 `https://localhost`）。客户端必须允许第三方 Cookie；如浏览器阻止跨站 Cookie，请改为同站部署 H5。

内置 Nginx 会保留访问域名、端口和协议，Compose 后端默认启用转发头解析（`DL_FORWARD_HEADERS_STRATEGY=framework`）。使用外层 HTTPS 反代时，请将原始 `Host`（含非默认端口）传给前端容器，并覆盖设置 `X-Forwarded-Proto=https`。后端端口应仅向可信客户端或代理开放；更新代理配置后需重建前后端容器。

对外 API / MCP 使用独立 Token 鉴权。物品图片与附件的 `/oss/**` 入口同样需要登录，对象存储应保持私有，避免外部直链绕过本系统。

## 快速部署

在服务器克隆仓库后于仓库根目录执行：

Linux / macOS：

```bash
chmod +x deploy/deploy.sh
./deploy/deploy.sh --force
```

Windows PowerShell：

```powershell
.\deploy\deploy.ps1 -Force
```

首次执行会从 `config.env.template` 与 `docker-compose.template.yml` 生成本地 `deploy/config.env`、`deploy/docker-compose.yml`。请先填写外部 MySQL、对象存储连接信息（`DL_DB_*`、`DL_STORAGE_*`）及 `DL_AUTH_PASSWORD`，再使用 `--force` / `-Force` 完成部署。

`deploy/config.env` 是本地配置，脚本不会覆盖；`deploy/docker-compose.yml` 每次部署都会按仓库模板自动刷新，因此请将所有可配置项保存在 `deploy/config.env` 中。

## 日常更新

在仓库根目录执行：

```bash
./deploy/deploy.sh
# 或 Windows PowerShell：
.\deploy\deploy.ps1
```

脚本会先执行 `git pull --ff-only`，然后询问是否重建并重启服务；需要无条件非交互重建时附加 `--force` / `-Force`。

部署完成后，前端访问地址为 `http://<服务器地址>:<APP_PORT>`（默认 `5200`），后端接口为 `http://<服务器地址>:<BACKEND_PORT>`（默认 `5201`）。

## 从旧版 `deploy/v2/` 升级说明

如果当前服务器此前使用旧目录 `deploy/v2/deploy.sh` 部署：

1. 拉取整理后的代码后，改为执行仓库根目录下的 `./deploy/deploy.sh`（或 `.\deploy\deploy.ps1`）。
2. 若本地尚未存在 `deploy/config.env` 且旧的 `deploy/v2/config.env` 仍在，脚本会**自动复制** `deploy/v2/config.env` 到 `deploy/config.env`（保留原有 `COMPOSE_PROJECT_NAME=digiledger-v2`、端口与全部密钥，实现平滑容器替换，且不会删除原文件）。
3. 确认新部署服务访问正常后，再按需手动清理残留的 `deploy/v2/` 目录（旧配置文件已加入 `.gitignore`，不会被意外提交）。
