# DigiLedger Frontend

DigiLedger 默认 PC Web 前端（原 `fronten2.0`），基于 Vue 3 + TypeScript + Vite + Element Plus + Pinia 构建。

## 本地开发

推荐使用 Node.js 20+（生产 Docker 镜像使用 Node.js 22）。

```bash
npm install
npm run dev
npm run build
npm run preview
```

## 代理与环境变量

- 开发服务器默认监听 `http://localhost:5174`，将 `/api` 与 `/oss` 代理至 `VITE_PROXY_TARGET`（默认 `http://localhost:18080`，对应后端 `dev` profile；若后端运行在默认 `8080` 端口，可设置 `VITE_PROXY_TARGET=http://localhost:8080`）。
- 如需自定义 API 前缀，可设置 `VITE_API_BASE`。
- 页面展示的应用版本号优先读取仓库根目录 [`../VERSION`](../VERSION)，发版时通过仓库根目录 `scripts/bump-version.*` 同步更新。
