# DigiLedger Figma 重构设计契约

## 1. 设计源

- PC Figma 文件：`https://www.figma.com/design/0l4BbT07ZRmYxgNjL89pkz`（PC 根节点 `16:2`，共享组件 `4:3`）
- 移动端 2.x Figma 文件：`https://www.figma.com/design/1DI2gMTe0vFGbwzRnScggc/%E7%A7%BB%E5%8A%A8%E7%AB%AF`（根节点 `0:1`，目标画板 `390 × 844`）
- 移动端 1.x 旧原型与终版 APK（`v1.0.17`）已归档至分支 `archive/mobile-v1.x`、标签 `mobile-v1.0.17` 及目录 `uniapp/archive/v1.x/`
- 设计实现必须以 Figma 节点属性和截图为准，旧前端只作为业务流程参考。

## 2. 目录边界

- PC 前端：`frontend/`（原 `fronten2.0/`，现为默认前端）
- 移动端 H5 / Android：`uniapp/`
- 后端：`backend/`
- 部署资料：`deploy/`（后端 + `frontend/`）
- 旧版 1.0 前端与历史目录结构已归档至分支 `archive/v2.1.0-pre-reorg`

## 3. 设计变量

| Token | 值 |
| --- | --- |
| `--dl-text` | `#171915` |
| `--dl-text-secondary` | `#4e534b` |
| `--dl-muted` | `#7a8075` |
| `--dl-black` | `#0f100e` |
| `--dl-lime` | `#b7ff3c` |
| `--dl-white` / `--dl-card` | `#ffffff` |
| `--dl-accent-soft` | `#e8ffc0` |
| `--dl-bg-alt` | `#eef0eb` |
| `--dl-bg` | `#f5f6f3` |
| `--dl-success` | `#29c477` |
| `--dl-warning` | `#f5a623` |
| 小/中/大/胶囊圆角 | `12px / 20px / 28px / 999px` |

- 字体：`Noto Sans SC`，系统字体作为回退。
- 图标：使用 Figma 返回的真实 SVG/PNG 资源或仓库内同源图标路径，不用 Emoji、ASCII 或文本符号代替。
- 所有可点击按钮必须具备 hover/active/disabled/loading 状态；表单必须具备校验与错误提示。

## 4. PC 页面

目标画板 1440 × 900，固定 224px 侧栏，内容区域允许在 1280px 以上自适应。

| 页面 | Figma 节点 | 路由 |
| --- | --- | --- |
| 总览 | `16:5` | `/` |
| 物品中心 | `16:79` | `/assets` |
| 物品详情 | `17:2` | `/assets/:id` |
| 心愿单 | `17:55` | `/wishlist` |
| 升级路线 | `18:2` | `/upgrade-routes` |
| 系统设置 | `18:58` | `/settings` |

既有新增/编辑、购买记录、出售、上传、心愿转物品等流程可使用同风格抽屉或弹窗承载，但不得破坏主画板结构。

## 5. H5 / Android 2.x 页面

目标画板 390 × 844，支持安全区，主操作按钮高 54px、点击区域不小于 44×44px，底部 5 槽深色导航固定为：物品、心愿单、中央新增（荧光绿圆角方块）、路线、统计；偏好与连接位于各主 Tab 页右上角个人圆形按钮。

| 页面 | Figma 节点 | 页面路径 |
| --- | --- | --- |
| 物品中心（清单 / 画廊） | `3:21` / `3:28` | `pages/assets/home` |
| 快速新增 | `3:25` | `pages/quick-add/index` |
| 搜索与筛选 | `3:29` / `3:30` | `pages/assets/search` |
| 新增与主购（2 步） | `3:44` / `3:45` | `pages/assets/editor` |
| 物品详情 / 规格 / 收支 | `3:35` / `3:36` / `3:53` | `pages/assets/detail` |
| 心愿单 | `3:22` | `pages/wishlist/index` |
| 心愿详情 / 编辑 | `3:63` / `3:66` | `pages/wishlist/detail` / `editor` |
| 升级路线 / 并行路线图 | `3:23` / `3:78` / `3:79` | `pages/routes/index` / `detail` |
| 账本总览 / 支出分析 | `3:24` / `3:97` | `pages/statistics/index` |
| 偏好与连接 / 服务地址 | `3:26` / `3:101` | `pages/settings/index` |
| 登录 | `3:100` | `pages/login/index` |

必须同时支持 H5 和 `app-android` 编译，避免只在浏览器 DOM 中可用的 API。

## 6. 视觉验收

1. 使用与 Figma 相同的画板尺寸截取实现截图。
2. 检查布局、间距、字号、字重、颜色、圆角、阴影、图标、状态与滚动区域。
3. 视觉差异修正后再次截图，不能只以构建通过作为完成依据。
4. PC 与 H5 的空态、加载态、错误态必须使用同一设计语言。
