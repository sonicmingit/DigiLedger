# DigiLedger 归档分支说明（`archive/v2.1.0-pre-reorg`）

> **状态**：只读归档快照（停止维护），切出基线为 `main` 分支 `v2.1.0`（commit `28e0624`）。

## 归档目的

本分支用于在仓库目录结构整理之前，完整保留旧版目录布局与历史资产，便于后续回溯、对比或查找历史资料。

后续所有正常开发均在整理后的主线分支上进行：旧版 1.0 前端已下线，原 2.0 前端（`fronten2.0/`）已转为默认前端 `frontend/`，部署目录也已统一收敛至 `deploy/`。

## 本归档分支保留的原始目录结构

```text
├── backend/                 # Spring Boot 后端服务（含 Flyway 迁移 V1~V13 与 Agent Skill）
├── frontend/                # 旧版 1.0 前端（Vue 3 + Element Plus，整理后已移除）
├── fronten2.0/              # 新版 2.0 PC 前端原目录（整理后重命名为 frontend/）
├── uniapp/                  # 移动端客户端（Vue 3 + uni-app / Capacitor，整理后保留）
├── deploy/
│   ├── deploy.sh / .ps1     # v1 / v2 双栈调度脚本
│   ├── v1/                  # 后端 + 1.0 frontend 部署配置（整理后已移除）
│   ├── v2/                  # 后端 + 2.0 fronten2.0 部署配置（整理后扁平化至 deploy/）
│   ├── sql/                 # 早期手工建表与升级 SQL（已被 Flyway 替代，整理后已移除）
│   ├── postman/             # V0.3.4 Postman 集合（整理后已移除）
│   └── openapi.yaml         # OpenAPI 3.0 规范
├── docs/                    # 含早期需求、接口、上代产品视觉验收截图与演示脚本、旧日志等
├── imgs/                    # 1.0 时代 UI 改版截图与参考图（整理后已移除）
├── prototype/               # 早期原型截图（整理后已移除）
├── logo/                    # DigiLedger 统一品牌图标
├── scripts/                 # 版本递增与 Git Hooks 安装脚本
├── .githooks/               # main 分支版本递增校验钩子
├── design-qa.md             # 上代产品第一版视觉验收记录（整理后已移除）
├── DigiLedger产品设计.md    # V0.3.8 历史产品设计文档（整理后已移除）
├── README.md                # 整理前的项目说明
└── VERSION                  # 2.1.0
```

## 使用方式

如需查阅旧版 1.0 前端代码、旧手工 SQL 脚本或历史设计/验收文档，可随时检出本分支或使用 `git show` 读取：

```bash
git checkout archive/v2.1.0-pre-reorg
# 或不切换分支直接查看某个历史文件：
git show archive/v2.1.0-pre-reorg:DigiLedger产品设计.md
```
