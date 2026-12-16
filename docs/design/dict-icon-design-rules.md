# DigiLedger 品牌与平台图标设计及维护规范

本规范用于约束 DigiLedger 的**品牌管理（`dict_brand`）**与**平台管理（`dict_platform`）**图标资源的设计风格、目录结构、数据约定与增量维护流程。后续人工或 Agent 补充、更新内置图标时，必须严格遵守本规范，确保全站视觉高度一致。

---

## 1. 核心视觉原则

1. **完全保留品牌 / 平台原生辨识度**：
   - 保留品牌与平台原本的标志图形/字标形态，以及官方标准辨识色（Brand Color HEX）。
   - 不将所有品牌强行改成单色，也不使用抽象几何图形代替原本可识别的官方标志。
2. **统一徽章容器实现“风格一致”**：
   - 无论内置矢量图标、自定义上传 OSS 图片，还是未配置图标时的首字降级徽章，前端**一律通过** `fronten2.0/src/components/DictIconBadge.vue` 渲染。
   - 统一底座规范：
     - 比例：`1:1` 正方形容器；
     - 表面：纯白 `#FFFFFF` 底色 + `1px solid rgba(23, 25, 21, 0.08)` 细描边（与 DigiLedger 暖灰白 `#f5f6f3` / `#eef0eb` 页面底色自然分层）；
     - 圆角：随尺寸比例统一（`xs: 5px`、`sm: 6px`、`md: 8px`、`lg: 13px`）；
     - 安全内边距：容器内四周保留约 `12% ~ 16%` 呼吸边距，`object-fit: contain` 等比居中，不拉伸、不裁切。
3. **无图标优雅降级**：
   - 当 `icon` 为空或自定义图片加载失败时，自动降级为同款圆角底座中的**首字母 / 首字徽章**（品牌优先使用 `initial` 首字母，平台使用名称首字），保持列表和下拉选项对齐。

---

## 2. 内置 SVG 制作标准

所有内置品牌与平台图标均为离线可用的本地静态 SVG 文件（禁止依赖外网 CDN，确保局域网/NAS Docker 部署下 100% 可用）。

### 2.1 画布与几何规范
- **统一画布**：`viewBox="0 0 64 64"`，`xmlns="http://www.w3.org/2000/svg"`（建议同时标注 `width="64" height="64"`）。
- **安全区（Safe Area）**：
  - 图标主体视觉边界尽量控制在 `x ∈ [6, 58]`、`y ∈ [6, 58]`（即中心 `52×52` 区域内）。
  - 对于带官方满底色块的标志（如小米橙圆角方标、京东红标、淘宝橙标、闲鱼黄标、尼康黄标、徕卡红圆标等），色块统一使用居中圆角矩形 `x="4" y="4" width="56" height="56" rx="14"` 或居中正圆 `cx="32" cy="32" r="28"`，视觉体量严格一致。
  - 对于纯透明底的宽幅字标（如 Sony、Canon、DJI、Samsung、Fujifilm 等），水平宽度控制在 `52px ~ 56px`、垂直居中于 `y = 32`，保证在 `18px ~ 44px` 各档位都清晰锐利。
- **线条与色彩**：
  - 优先使用官方主色 HEX（见 `fronten2.0/src/constants/dictIcons.ts` 中的 `brandColor` 字段）。
  - 浅色/白色主体标志必须自带官方深色或彩色圆角底板（例如小米 `#FF6900`、华为 `#CF0A2C`、京东 `#E1251B`、天猫 `#FF0036`），禁止出现白底上看不清的浅灰/白字。
  - 尽量使用基础几何路径（`<path>`、`<rect>`、`<circle>`、`<polygon>`）；涉及字标且使用 `<text>` 时，必须指定跨平台无衬线/衬线回退字体栈并配合精确 `font-weight`、`letter-spacing`、`text-anchor="middle"` 与 `dominant-baseline="central"`。

### 2.2 安全与纯净要求（强制）
- **禁止**包含 `<script>`、`onload`/`onerror` 等任何事件属性。
- **禁止**外链资源（`http://`、`https://`、`href` 外部引用）或内嵌 `data:image/...` Base64 位图。
- **禁止**定义可能跨文件冲突的全局 `<style>` 类名；如需 `<defs>` 渐变/裁切 ID，必须以 `dl-<kind>-<slug>-` 作为唯一前缀。
- 单个 SVG 文件体积建议控制在 **4 KB 以内**，保持干净可读。

---

## 3. 目录结构与标识约定

### 3.1 文件路径与命名
- 品牌图标目录：`fronten2.0/src/assets/dict-icons/brands/<slug>.svg`
- 平台图标目录：`fronten2.0/src/assets/dict-icons/platforms/<slug>.svg`
- `<slug>` 命名规则：仅允许小写字母、数字和短横线（正则 `^[a-z0-9-]+$`），如 `apple`、`bambulab`、`xiaomi-mall`、`bhphoto`。

### 3.2 数据库存储格式（单字段兼容）
`dict_brand.icon` 与 `dict_platform.icon` 字段类型均为 `VARCHAR(500) NULL`：

| 来源类型 | 存储值示例 | 后端返回示例 | 说明 |
| :--- | :--- | :--- | :--- |
| 内置品牌图标 | `preset:brand/apple` | `preset:brand/apple` | 匹配 `^preset:brand/[a-z0-9-]+$` |
| 内置平台图标 | `preset:platform/jd` | `preset:platform/jd` | 匹配 `^preset:platform/[a-z0-9-]+$` |
| 自定义 OSS 上传 | `dict-icons/2026-12-16/xxx.png` | `/oss/digiledger/dict-icons/2026-12-16/xxx.png` | 经专用接口 `POST /api/files/upload-icon` 做魔数与位图解码校验并由服务端生成安全扩展名，受 `CleanupUnusedAttachmentsTask` 活跃引用与 24h 上传保护期双保护 |
| 未配置 | `NULL` | `null` | 前端自动降级为统一圆角首字徽章；更新接口省略 `icon`（`null`）时保留原值，显式传空字符串 `""` 时清空 |

### 3.3 自定义 OSS 上传约束
- 仅允许经服务端位图魔数/解码校验通过的 `PNG`、`WebP`、`JPG/JPEG`（单张 ≤ 2 MB，推荐 `128×128` ~ `512×512` 透明底或纯白底正方形图）。
- **禁止**放开任意用户上传未清洗的 `SVG` 到同源 `/oss` 路径，且同源代理 `/oss` 强制下发 `X-Content-Type-Options: nosniff` 并将可执行文档类型降级为附件下载，防止同源 XSS 风险。

---

## 4. 后续新增 / 更新图标的 Agent 标准流程（Checklist）

当用户要求新增某个品牌或平台图标、或批量补齐新图标时，请按以下 4 步执行：

1. **制作 SVG 文件**：
   - 核实该品牌/平台的真实官方 Logo 形态与官方主色 HEX；
   - 按本规范第 2 节创建 `fronten2.0/src/assets/dict-icons/brands/<slug>.svg` 或 `platforms/<slug>.svg`。
2. **注册元数据**：
   - 在 `fronten2.0/src/constants/dictIcons.ts` 的 `BRAND_ICON_PRESETS` 或 `PLATFORM_ICON_PRESETS` 中新增一条记录，包含：
     - `key`: `'preset:brand/<slug>'` 或 `'preset:platform/<slug>'`
     - `slug`: `'<slug>'`
     - `label`: 显示名称（如 `'拓竹 Bambu Lab'`）
     - `brandColor`: 官方主色 HEX（如 `'#00AE42'`）
     - `keywords`: 中英文名称、常用简称、域名片段数组（用于前端搜索和自动智能匹配）
   - 前端通过 `import.meta.glob` 自动加载 SVG，无需手写逐个 `import`。
3. **（可选）历史数据回填**：
   - 如需为数据库已有记录自动补全该图标，新增下一个版本号的 Flyway 迁移脚本 `backend/src/main/resources/db/migration/V<next>__backfill_dict_icons.sql`，仅更新 `WHERE (icon IS NULL OR TRIM(icon) = '')` 的记录，确保幂等且绝不覆盖用户手动修改或已上传的自定义 OSS 图标。
4. **验收检查**：
   - 运行 `cd fronten2.0 && npm run build` 确认 TypeScript 类型检查与打包通过；
   - 检查新图标在系统设置（`SettingsView`）与下拉选择器（`xs`/`md`/`lg` 尺寸）中清晰、居中、无裁切。
