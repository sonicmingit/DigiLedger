# 数字会员（Digital Membership）API 契约

> 版本：V1.2（已关闭 [REVIEW-gpt-6.2-sol.md](./REVIEW-gpt-6.2-sol.md) 全部初审及 V1.1 复审残留项）  
> 前缀：`/api`  
> 鉴权与双层响应协议（完全对齐仓库 `AuthWebConfiguration` 与 `GlobalExceptionHandler`）：
> - 会话鉴权/CSRF 失败：返回真实 **HTTP `401` / `403`** + `{ "code": 401|403, "msg": "..." }`。
> - 业务/校验错误（含 `MEMBERSHIP_IMPORT_DISABLED`）：统一返回 **HTTP `200`** + `ApiResponse<T>`：`{ "code": 400|403|404|409|429|500, "msg": "..." }`（无 `data` 时按 `@JsonInclude(NON_NULL)` 省略）。
> - 安全响应头：所有受保护路由均带 `Cache-Control: no-store`、`X-Content-Type-Options: nosniff`。
> - 时间与精度：日期 `YYYY-MM-DD`（`Asia/Shanghai`），时间 ISO-8601（带 `+08:00` 偏移）；金额最多 2 位小数，汇率最多 6 位小数（JSON number，后端 `BigDecimal` 运算）。

---

## 1. 接口总览

| 分组 | 方法与路径 | 说明 |
| --- | --- | --- |
| 分类字典 | `GET /api/membership-categories` | 查询分类列表（可选 `includeStats=true`） |
| 分类字典 | `POST /api/membership-categories` | 新增分类 |
| 分类字典 | `PUT /api/membership-categories/{id}` | 更新分类 |
| 分类字典 | `DELETE /api/membership-categories/{id}` | 物理删除分类（无引用且非 `other`） |
| 会员主档 | `GET /api/memberships` | 分页/筛选列表（不含 `accountHint` 与激活码） |
| 会员主档 | `GET /api/memberships/expiring` | 提醒列表与完整计数（供角标/总览/移动端共用） |
| 会员主档 | `GET /api/memberships/{id}` | 详情（含全部流水与消耗统计；激活码仅固定掩码） |
| 激活码 | `POST /api/memberships/{id}/license-key/reveal` | 显式揭示激活码明文（CSRF + 限流 + 审计） |
| 会员主档 | `POST /api/memberships` | 新增会员（支持 `clientRequestId` 幂等 + 首笔 `initialRecord`） |
| 会员主档 | `PUT /api/memberships/{id}` | 部分/完整更新主档（三态清空语义；不可改 `billingType`） |
| 会员主档 | `PATCH /api/memberships/{id}/intent` | 更新续费意向（仅 `RECURRING`） |
| 会员主档 | `PATCH /api/memberships/{id}/status` | 手动设置/清除覆盖状态（`STOPPED`/`LOST`/`ACTIVE` 恢复） |
| 会员主档 | `DELETE /api/memberships/{id}` | 逻辑删除主档及名下流水、软删关联附件 |
| 消费流水 | `POST /api/memberships/{id}/records` | 新增流水（支持 `clientRequestId` 幂等、周期重叠校验） |
| 消费流水 | `PUT /api/memberships/{id}/records/{recordId}` | 更新流水（三态清空语义，校验从属关系） |
| 消费流水 | `PATCH /api/memberships/{id}/records/{recordId}/exhaust` | 标记/撤销 `ONE_TIME` 用完日期 |
| 消费流水 | `DELETE /api/memberships/{id}/records/{recordId}` | 逻辑删除流水并按真值表回算主档 |
| 统计汇总 | `GET /api/memberships/summary` | 独立汇总统计（分类、类型、月/年趋势、预估订阅、3 类缺数） |
| 全局设置 | `GET /api/settings/membership` | 获取数字会员默认提醒天数（独立 `MembershipSettingsController`） |
| 全局设置 | `PUT /api/settings/membership` | 更新数字会员默认提醒天数（`1..365`） |
| 受控导入 | `POST /api/memberships/import` | 一次性幂等导入端点（默认关闭，仅 `DL_MEMBERSHIP_IMPORT_ENABLED=true` 激活） |
| 导出 | `GET /api/memberships/export` | 脱敏导出 JSON / CSV（含防公式注入） |

> 会员图标与品牌字典复用同一机制：主档请求字段 `icon`（支持 `preset:membership/<slug>` 预设、自定义上传返回的对象路径或 `http(s)` 外链），响应字段 `iconUrl`（预设原样返回、本地对象键转为同源 `/oss/**` 代理地址）。订单凭证附件上传与管理复用现有 `POST /api/attachments/upload`（`biz_type=MEMBERSHIP_RECORD`）、`GET /api/attachments?biz_type=MEMBERSHIP_RECORD&biz_id=...`、`DELETE /api/attachments/{id}`。

---

## 2. 错误码扩展（`ErrorCode.java`）

| 枚举名 | 业务 `code` | 默认消息 |
| --- | --- | --- |
| `MEMBERSHIP_NOT_FOUND` | 404 | 数字会员不存在 |
| `MEMBERSHIP_RECORD_NOT_FOUND` | 404 | 会员消费记录不存在 |
| `MEMBERSHIP_CATEGORY_NOT_FOUND` | 404 | 会员分类不存在 |
| `MEMBERSHIP_CATEGORY_CONFLICT` | 409 | 分类编码/名称已存在、受保护或已被会员引用 |
| `MEMBERSHIP_IDEMPOTENCY_CONFLICT` | 409 | 相同请求标识对应不同请求内容 |
| `MEMBERSHIP_PERIOD_OVERLAP` | 409 | 续费周期与既有有效记录重叠 |
| `MEMBERSHIP_LICENSE_KEY_UNAVAILABLE` | 400 | 未配置激活码加密密钥或密钥不可用 |
| `MEMBERSHIP_INVALID_EXHAUST_DATE` | 400 | 用完日期不合法 |
| `MEMBERSHIP_IMPORT_DISABLED` | 403 | 导入功能未启用 |

> 备注：限流与参数错误继续复用既有 `RATE_LIMIT_EXCEEDED (429)`、`VALIDATION_ERROR (400)`；平台删除引用检查复用 `DictServiceImpl.deletePlatform` 的拦截语义。

---

## 3. 统一可复算合成样例数据集（`today = 2026-12-21`，`defaultRemindDays = 30`）

本契约所有响应示例均来自同一组 **6 条**合成记录（覆盖永久、周期、一次性、赠送 0 元、外币待折算、无流水过期静音），**逐项闭合可验算**：

| 主档 ID | 名称 | 分类 | 类型 | 状态 / 意向 | 流水明细 |
| --- | --- | --- | --- | --- | --- |
| `101` | GPT Plus | `ai`（AI 类） | `RECURRING` / `MONTHLY` | `ACTIVE` / `AUTO_RENEW`（`expire=2026-12-26`，剩 5 天） | `#201` `INITIAL` `2026-11-27`、`period=[2026-11-27, 2026-12-26]`、`20.00 USD`、`rate=7.25`、`145.00 CNY`、`cycleSnapshot=MONTHLY` |
| `102` | DeepSeek API | `ai`（AI 类） | `ONE_TIME` | `ACTIVE` / `NONE` | `#202` `TOPUP` `2026-09-01`、`exhausted=2026-10-23`（52天）、`50.00 CNY`；`#203` `TOPUP` `2026-10-24`、`exhausted=null`（进行中58天）、`50.00 CNY` |
| `103` | Quicker | `efficiency`（效率工具） | `PERMANENT` | `ACTIVE` / `NONE` | `#204` `INITIAL` `2025-08-13`、`980.00 CNY`（距今 16 整月）；`#207` `GIFT` `2026-01-01`、`0.00 CNY`（赠送 0 元） |
| `104` | 得到大脑(GET笔记) | `note`（笔记文档） | `RECURRING` / `YEARLY` | `ACTIVE` / `PLANNED`（`legacy_expire=2027-11-15`，剩 329 天） | `#205` `INITIAL` `purchaseDate=NULL`、`periodEnd=2027-11-15`、`159.00 CNY`、`cycleSnapshot=YEARLY`（无日期已知 CNY） |
| `105` | Tasker | `efficiency`（效率工具） | `PERMANENT` | `ACTIVE` / `NONE` | `#206` `INITIAL` `2018-09-03`、`2.99 USD`、`rate=NULL`、`amountCny=NULL`（外币待折算） |
| `106` | 京东Plus | `shopping`（购物生活） | `RECURRING` / `YEARLY` | `EXPIRED` / `PLANNED`（`legacy_expire=2026-08-10`，`remindEnabled=0` 静音） | 无流水 |

验算不变量：
- 全时段 `totalSpendCny` = `145.00 + 50.00 + 50.00 + 980.00 + 0.00 + 159.00` = **`1384.00`**
- `byBillingType`：`PERMANENT 980.00 + RECURRING 304.00 + ONE_TIME 100.00` = **`1384.00`**
- `byCategory`：`效率工具 980.00 + AI 类 245.00 + 笔记文档 159.00 + 购物生活 0.00` = **`1384.00`**
- `undatedSpendCny` = **`159.00`**（`undatedRecordCount = 1`）；有日期已知 CNY = `980.00 (2025) + 245.00 (2026)` = `1225.00`；`1225.00 + 159.00 = 1384.00`
- `pendingFxRecordCount` = **`1`**（`#206`）；`noRecordMembershipCount` = **`1`**（`#106`）；`missingAmountRecordCount` = **`0`**
- `estimatedMonthlyRecurringCny` = `145.00 / 1 + 159.00 / 12` = `145.00 + 13.25` = **`158.25`**；年化 = **`1899.00`**

---

## 4. 核心接口详细契约

### 4.1 分类字典

- `GET /api/membership-categories?includeStats=false`：按 `sort ASC, id ASC` 返回。
- `POST /api/membership-categories` / `PUT /api/membership-categories/{id}`：
  - `code`：`^[a-z0-9_-]{1,64}$`（新建必填；建议保持稳定，重复返 409）。
  - `name`：必填 `1..100`（trim 后唯一，忽略大小写冲突返 409）。
  - `color`：可选 `^#[0-9A-Fa-f]{6}$`。
  - `sort`：可选整数，默认 `0`。
  - 响应：`POST` 返回新建 `id`（`Long`）；`PUT` / `DELETE` 返回 `ApiResponse.success()`。
- `DELETE /api/membership-categories/{id}`：`code='other'` 或存在**任何引用（含已逻辑删除主档）**时返回业务 `409`。

### 4.2 会员列表与提醒

#### `GET /api/memberships`
查询参数与校验规则：
- `q`：关键词（匹配 `name`, `description`, `notes`；**不搜激活码**）。
- `categoryId`：`Long`（传 `0` 可查未分类）。
- `billingType`：`PERMANENT | RECURRING | ONE_TIME`（非法值返 400）。
- `status`：`ACTIVE | EXPIRED | EXHAUSTED | STOPPED | LOST`（支持逗号多值 `statusIn=STOPPED,LOST`）。
- `renewalIntent`：`NONE | AUTO_RENEW | PLANNED | DO_NOT_RENEW | STOPPED`。
- `platformId`：`Long`（内部用 `EXISTS` 子查询命中有效流水，避免行倍增）。
- `expireBucket`：`OVERDUE | WITHIN_7 | WITHIN_30 | WITHIN_90 | LONG_TERM`（**与 `withinDays` 互斥**，同时传返 400；`OVERDUE` 默认不含静音，传 `includeMuted=true` 时连带静音逾期项；`LONG_TERM` 查 `PERMANENT` 且 `long_term_until IS NOT NULL`）。
- `withinDays`：`1..365`（默认不含逾期；传 `includeOverdue=true` 时并入 `<0`）。
- `sortBy`：白名单 `expireDate | totalSpend | firstPurchaseDate | updatedAt`（默认 `updatedAt`；当 `expireBucket`/`withinDays` 生效且未传时默认 `expireDate`）；默认方向：`expireDate` 默认 `asc`，其余默认 `desc`；固定次排序 `id DESC`（`expireDate` 为 `current_expire_date IS NULL ASC, current_expire_date ASC, id ASC`）。
- `page`（`>= 1`，默认 `1`）、`pageSize`（`1..100`，默认 `20`；超限返 400，越界页返回空 `items`）。

响应 `data`（**不含 `accountHint`、`hasLicenseKey`、`licenseKey`、`licenseKeyEnc`**）：
```json
{
  "asOfDate": "2026-12-21",
  "total": 6,
  "page": 1,
  "pageSize": 20,
  "items": [
    {
      "id": 101,
      "name": "GPT Plus",
      "categoryId": 1,
      "categoryName": "AI 类",
      "categoryColor": "#B7FF3C",
      "billingType": "RECURRING",
      "billingCycle": "MONTHLY",
      "status": "ACTIVE",
      "manualStatus": null,
      "renewalIntent": "AUTO_RENEW",
      "usePlatform": "全平台",
      "seatLimit": "1",
      "iconUrl": null,
      "firstPurchaseDate": "2026-11-27",
      "currentExpireDate": "2026-12-26",
      "longTermUntil": null,
      "daysRemaining": 5,
      "expireLevel": "URGENT",
      "isRemindEligible": true,
      "remindEnabled": true,
      "effectiveRemindDays": 30,
      "totalSpendCny": 145.00,
      "recordCount": 1,
      "pendingFxRecordCount": 0,
      "missingAmountRecordCount": 0,
      "useMonths": null,
      "updatedAt": "2026-12-21T10:20:00+08:00"
    }
  ]
}
```

#### `GET /api/memberships/expiring`
查询参数：
- `withinDays`：可选 `1..365`；不传时各自按 `effectiveRemindDays` 过滤。
- `includeOverdue`：默认 `true`。
- `includeMuted`：默认 `false`（仅影响返回的 `items`；顶部统计计数始终按未静音完整集合计算，再按 `limit` 截断 `items`）。
- `limit`：`1..100`，默认 `20`。

响应 `data`（`within30Count`、`within90Count` 为**累积区间** `0..30`、`0..90`）：
```json
{
  "asOfDate": "2026-12-21",
  "defaultRemindDays": 30,
  "noticeCount": 1,
  "overdueCount": 0,
  "urgentCount": 1,
  "within30Count": 1,
  "within90Count": 1,
  "autoRenewUrgentCount": 1,
  "items": [
    {
      "id": 101,
      "name": "GPT Plus",
      "categoryName": "AI 类",
      "billingCycle": "MONTHLY",
      "renewalIntent": "AUTO_RENEW",
      "currentExpireDate": "2026-12-26",
      "daysRemaining": 5,
      "expireLevel": "URGENT",
      "lastAmountCny": 145.00,
      "lastCurrency": "USD",
      "lastOriginalAmount": 20.00
    }
  ]
}
```

### 4.3 详情与激活码揭示

#### `GET /api/memberships/{id}`
在列表项字段基础上增加 `accountHint`、`licenseKeyMasked`（固定掩码，**不解密**）、`websiteUrl`、`externalNoteUrl`、`description`、`notes`、`cycleDays`、`remindDays`、`oneTimeStats`（仅 `ONE_TIME` 返回，其余 `null`）、`records`（按 `purchase_date DESC, id DESC` 排序，含 `attachments`）。

```json
{
  "id": 102,
  "name": "DeepSeek API",
  "categoryId": 1,
  "categoryName": "AI 类",
  "billingType": "ONE_TIME",
  "billingCycle": "NONE",
  "status": "ACTIVE",
  "renewalIntent": "NONE",
  "accountHint": "手机号 1821**** 控制台",
  "hasLicenseKey": false,
  "licenseKeyMasked": null,
  "totalSpendCny": 100.00,
  "recordCount": 2,
  "useMonths": null,
  "oneTimeStats": {
    "quotaCount": 2,
    "exhaustedCount": 1,
    "activeQuotaCount": 1,
    "avgExhaustDays": 52,
    "weightedMonthlySpendCny": 28.85
  },
  "records": [
    {
      "id": 203,
      "membershipId": 102,
      "recordType": "TOPUP",
      "planName": "50元 API 额度",
      "platformName": "官网",
      "purchaseDate": "2026-10-24",
      "exhaustedDate": null,
      "isOngoing": true,
      "durationDays": 58,
      "avgDailySpendCny": 0.86,
      "avgMonthlySpendCny": 25.86,
      "originalAmount": 50.00,
      "currency": "CNY",
      "exchangeRate": 1.000000,
      "amountCny": 50.00,
      "attachments": []
    },
    {
      "id": 202,
      "membershipId": 102,
      "recordType": "TOPUP",
      "planName": "首次 50元 充值",
      "platformName": "官网",
      "purchaseDate": "2026-09-01",
      "exhaustedDate": "2026-10-23",
      "isOngoing": false,
      "durationDays": 52,
      "avgDailySpendCny": 0.96,
      "avgMonthlySpendCny": 28.85,
      "originalAmount": 50.00,
      "currency": "CNY",
      "exchangeRate": 1.000000,
      "amountCny": 50.00,
      "attachments": []
    }
  ]
}
```

#### `POST /api/memberships/{id}/license-key/reveal`
- 须携带有效会话 Cookie 与 CSRF Header（复用 `AuthWebConfiguration`）。
- 响应头：`Cache-Control: no-store`、`X-Content-Type-Options: nosniff`。
- 限流：每会话 10 次/分钟（超限返业务 `429`）。
- 审计：仅写 `{membershipId, action="REVEAL_LICENSE", result="OK|EMPTY|ERROR", time}`。
- 响应 `data`：`{ "licenseKey": "XXXX-XXXX-XXXX-XXXX" }`（无激活码返回 `null`）。

### 4.4 写操作（三态清空与幂等约定）

**三态字段约定**（`PUT /api/memberships/{id}` 与 `PUT /api/memberships/{id}/records/{recordId}` 通用）：
- **省略字段**：保留数据库原值。
- **显式 `null`（或字符串 `""`）**：清空该可空字段（对必填字段返 400）。
- **传入非空值**：校验后覆盖更新。
**字段长度与反序列化规则**：
- 严格拒绝未知字段与空请求体（返回业务 `400`）；`PUT /api/memberships/{id}` **禁止**提交 `billingType` / `manualStatus` / `renewalIntent`（出现即返 `400`）。
- 长度上限：`name <= 200`、`usePlatform <= 128`、`accountHint <= 200`、`seatLimit <= 100`、`description <= 500`、`websiteUrl <= 500`、`externalNoteUrl <= 500`、`purchaseUrl <= 1000`、`orderNo <= 100`、`planName <= 200`、`notes <= 10000`。
- **响应形状**：`POST` 返回新建 `id`（`Long`）；`PUT` / `DELETE` 返回 `ApiResponse.success()`；`PATCH /intent`、`/status`、`/exhaust` 统一返回轻量状态快照 `{ "id", "status", "manualStatus", "renewalIntent", "currentExpireDate", "updatedAt" }`。

#### `POST /api/memberships`
前端应始终生成并传入 UUID `clientRequestId`（`1..64`，防双击/超时重复创建；唯一冲突捕获后同哈希返原 ID、异哈希返 `409`）；支持可选 `initialRecord`（`recordType` 须符合矩阵）。
- **校验**：`billingType` 必填；`websiteUrl`/`externalNoteUrl`/`purchaseUrl` 仅允许 `http://`/`https://`（拒绝 `javascript:`/`data:`/`//`/userinfo）；`licenseKey` 若非空则必须已配置 `DL_MEMBERSHIP_ACTIVE_KEY_ID` 与 `DL_MEMBERSHIP_KEYS_JSON`。

#### `PATCH /api/memberships/{id}/intent`
仅限 `RECURRING`：`{ "renewalIntent": "DO_NOT_RENEW" }`。

#### `PATCH /api/memberships/{id}/status`
- 手动停用/丢失：`{ "status": "STOPPED" }` 或 `{ "status": "LOST" }`（仅 `PERMANENT` 允许 `LOST`）。
- 恢复使用：`{ "status": "ACTIVE" }`（服务端将 `manual_status` 置 `NULL` 后重新派生真实状态，如已过期会派生为 `EXPIRED`）。

#### `POST /api/memberships/{id}/records`
前端必传 `clientRequestId`；支持可选 `expectedCurrentExpireDate`（行锁后不一致返 `409` 提示刷新预填）、`resumeFromStopped: boolean`（`true` 时清除手动停用覆盖并可传 `updateRenewalIntent`）、`isCorrection: boolean`（`true` 时允许修正既有重叠区间，但仍须满足 `periodStart <= periodEnd` 且必填 `notes` 原因留痕）。`PUT /records/{recordId}` 对周期重叠执行同等校验（排除自身）。

#### `PATCH /api/memberships/{id}/records/{recordId}/exhaust`
请求体：`{ "exhaustedDate": "2026-10-23" }`（传 `null` 表示撤销；**字段缺失返 400**）。
- 校验：`recordId` 必须属于路径 `id` 且为 `ONE_TIME` 的 `INITIAL`/`TOPUP` 流水；`purchaseDate` 必须非空；`purchaseDate <= exhaustedDate <= today`。

### 4.5 独立统计汇总

#### `GET /api/memberships/summary`
查询参数：`dateFrom`、`dateTo`（可选，含两端）、`categoryId`、`billingType`、`granularity`（`month` | `year`，默认 `month`）。

响应 `data`（以 §3 同一 **6 条**合成数据集按 **`granularity=year`** 验算，无空桶、严格闭合）：
```json
{
  "asOfDate": "2026-12-21",
  "totalSpendCny": 1384.00,
  "undatedSpendCny": 159.00,
  "undatedRecordCount": 1,
  "totalMembershipCount": 6,
  "activeCount": 5,
  "expiredCount": 1,
  "exhaustedCount": 0,
  "stoppedCount": 0,
  "lostCount": 0,
  "missingAmountRecordCount": 0,
  "pendingFxRecordCount": 1,
  "noRecordMembershipCount": 1,
  "estimatedMonthlyRecurringCny": 158.25,
  "estimatedYearlyRecurringCny": 1899.00,
  "activePricedRecurringCount": 2,
  "noticeCount": 1,
  "within30Count": 1,
  "within90Count": 1,
  "byBillingType": [
    { "billingType": "PERMANENT", "count": 2, "totalSpendCny": 980.00 },
    { "billingType": "RECURRING", "count": 3, "totalSpendCny": 304.00 },
    { "billingType": "ONE_TIME",  "count": 1, "totalSpendCny": 100.00 }
  ],
  "byCategory": [
    { "categoryId": 2, "categoryCode": "efficiency", "categoryName": "效率工具", "color": "#F59E0B", "membershipCount": 2, "totalSpendCny": 980.00 },
    { "categoryId": 1, "categoryCode": "ai",         "categoryName": "AI 类",    "color": "#B7FF3C", "membershipCount": 2, "totalSpendCny": 245.00 },
    { "categoryId": 3, "categoryCode": "note",       "categoryName": "笔记文档", "color": "#3B82F6", "membershipCount": 1, "totalSpendCny": 159.00 },
    { "categoryId": 6, "categoryCode": "shopping",   "categoryName": "购物生活", "color": "#F97316", "membershipCount": 1, "totalSpendCny": 0.00 }
  ],
  "trend": [
    { "bucket": "2025", "amountCny": 980.00, "recordCount": 1 },
    { "bucket": "2026", "amountCny": 245.00, "recordCount": 4 }
  ]
}
```
> 注：`trend` 在 `2026` 年的 4 笔有日期流水为 `#207 (0.00) + #202 (50.00) + #203 (50.00) + #201 (145.00) = 245.00`；`980.00 + 245.00 + undatedSpendCny(159.00) = 1384.00`。`granularity=month` 时对起止区间内的空月补 `0.00`。

### 4.6 全局设置、受控导入与导出

- **`GET /api/settings/membership`**：`{ "defaultRemindDays": 30 }`（空库返回默认 `30`）。
- **`PUT /api/settings/membership`**：`{ "defaultRemindDays": 90 }`（校验 `1..365`）。
- **`POST /api/memberships/import`**（默认关闭，需环境变量 `DL_MEMBERSHIP_IMPORT_ENABLED=true`；复用会话 + CSRF；关闭时返回 HTTP `200` + 业务 `403` `MEMBERSHIP_IMPORT_DISABLED`）：
  - 请求体包含 `sourceSystem`、`sourceScope`、`dryRun`（boolean）与 `items`。服务端先处理全部 `PRIMARY`，再处理 `MERGED`；`MERGED` 项必须提供完整目标源键（`targetSourceSystem`、`targetSourceScope`、`targetSourceRecordId`）。`sourcePayloadHash` 仅基于业务语义字段计算（不含敏感明文与导入时间）。
  - 逐目标主档事务原子提交；响应返回每条状态：`created | unchanged | conflict | skippedDeleted` 与总计；重跑绝不覆盖人工已编辑内容、不复活墓碑。
- **`GET /api/memberships/export?format=json|csv&scope=memberships|records`**（默认 `scope=memberships`；支持复用 `categoryId`, `billingType`, `status` 筛选）：
  - 复用 `DataExportDTO` 响应结构（文件名 `digiledger-memberships-YYYY-MM-DD.{ext}`）。
  - **精确列白名单**（严格排除 `licenseKeyEnc`、明文激活码、`accountHint`、内部来源 ID 与 `notes`）：
    - `memberships`：`id,name,categoryName,billingType,billingCycle,status,renewalIntent,usePlatform,seatLimit,firstPurchaseDate,currentExpireDate,longTermUntil,totalSpendCny,recordCount,updatedAt`
    - `records`：`id,membershipId,membershipName,recordType,planName,platformName,purchaseDate,periodStart,periodEnd,exhaustedDate,originalAmount,currency,exchangeRate,amountCny,orderNo`
  - CSV 添加 UTF-8 BOM；文本列对前导空白/全角或 `= + - @ \t \r` 起始值前置 `'` 后按 RFC 4180 双引号转义，数值列保持数值格式。外链打开统一 `target="_blank" rel="noopener noreferrer"`。
