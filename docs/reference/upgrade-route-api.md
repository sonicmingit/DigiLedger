# 升级路线接口说明

> 基础地址：`/api/upgrade-routes`。所有接口使用统一返回体 `{ code, data, msg }`，成功时 `code=200`。

## 写入接口

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/` | 查询路线列表 |
| `POST` | `/` | 原子创建路线与第一个节点 |
| `PUT` | `/{id}` | 编辑路线名称、说明、年度和状态 |
| `DELETE` | `/{id}` | 逻辑删除路线 |
| `POST` | `/{routeId}/nodes` | 新增节点；可基于锚点写入上级、同级、下级 |
| `PUT` | `/{routeId}/nodes/{nodeId}` | 编辑节点标签与说明 |
| `DELETE` | `/{routeId}/nodes/{nodeId}` | 从路线移除节点和关联关系。`reconnect=true` 时连接唯一的直接前代和后继。 |
| `PUT` | `/{routeId}/nodes/{nodeId}/predecessor` | 原子改接节点与同列后续节点 |
| `POST` | `/{routeId}/links` | 兼容旧客户端的手动连线接口 |
| `PUT` | `/{routeId}/links/{linkId}/relation-type` | 编辑同级关系类型 |
| `DELETE` | `/{routeId}/links/{linkId}` | 删除连线 |
| `GET` | `/{routeId}/graph` | 读取路线图与计算结果 |

## 创建路线

`POST /api/upgrade-routes` 使用 `firstNode` 同时创建路线和第一个节点。`firstNode.nodeType` 为 `ASSET` 时必须传 `assetId`；为 `PLANNED` 时必须传 `targetName`，可附带 `periodLabel`、`plannedBudget`。

```json
{
  "name": "手机升级路线",
  "routeType": "MIXED",
  "status": "ACTIVE",
  "planYear": 2026,
  "annualBudget": 8000,
  "firstNode": { "nodeType": "ASSET", "assetId": 101 }
}
```

`planYear`、`annualBudget` 与独立计划节点保留为历史接口兼容字段，新页面不再写入。首节点可改为 `{ "nodeType": "WISHLIST", "wishlistId": 22 }` 关联待购物品；心愿购买后会自动替换成真实物品。

## 锚点式新增节点

`POST /api/upgrade-routes/{routeId}/nodes` 除节点字段外，新增 `anchorNodeId` 和 `position`：

- `BEFORE` 建立“新节点 → 锚点”的升级关系。
- `AFTER` 建立“锚点 → 新节点”的升级关系。
- `ALTERNATIVE` 在锚点同代新增一列。传 `relationType: "PARALLEL"` 表示并行使用，省略时按旧客户端的 `ALTERNATIVE` 备用／对比关系处理。`alternativePurpose` 可说明用途。

插入已有的升级关系时传 `insertLinkId` 指明预览的原关系。服务端一次性更新节点、连线和布局。`mainline` 继续作为兼容字段读取和写入。

服务端会拒绝重复物品、自环、跨路线连线、与同级对齐冲突的升级关系，以及已归档路线的写入。

## 改接与同级关系

`PUT /{routeId}/nodes/{nodeId}/predecessor` 接受目标 `predecessorNodeId`。已有升级边可用 `predecessorLinkId` 指明要替换的关系。若目标已有后继，传 `insert: true` 和已预览的 `successorLinkId`，将当前节点及其同列后续节点插入这条边。客户端在存在多条可替换关系时需明确选择关系 ID。

`PUT /{routeId}/links/{linkId}/relation-type` 接受 `{ "relationType": "PARALLEL" }` 或 `{ "relationType": "ALTERNATIVE" }`。编辑保留同级关系 ID 和两端节点。

## 图谱计算字段

`GET /{routeId}/graph` 的 `nodes` 会带回物品图片、名称、购买时间、购买金额、使用天数和主商品出售情况。`level` 为画布代际，`laneId` 为稳定的设备列标识，`laneOrder` 为从 0 开始的列顺序。`links` 返回已保存的关系，升级边 `SEQUENCE` 提供以下计算字段。

| 字段 | 说明 |
| --- | --- |
| `purchaseGapDays` | 两个实际物品购买日期相差的自然日；缺数据时为空 |
| `purchasePriceDelta` | 下级购买价减上级购买价 |
| `replacementNetOutflow` | 下级购买价减上级主商品出售净收入；只有满足出售条件时计算 |
| `calculationStatus` | 计算缺失原因或可用状态 |

`actualSummary` 只汇总实际物品：`totalSpend`、`totalIncome`、`netInvestment`、`dailyCost` 等；`planSummary` 独立汇总计划预算、预计回收和预计净投入。`warnings` 返回图结构或数据完整性提示。

## 出售的边界

路线页面通过既有物品出售接口写入出售记录。路线计算只将主商品出售记录纳入出售收入和升级补款；配件出售不会覆盖主商品的路线收益。

## 当前主物品与代际

编辑路线时传 `mainAssetId` 可在画布上突出显示路线内的一件物品。保存的连线决定各列设备的升级顺序。购买日期用于展示和计算，所有实际升级边都可单独核算。

## V16 迁移

Flyway V16 增加可空的设备列字段。旧路线按已保存的关系生成布局，首次修改拓扑时保存列位置。发布此版本时同步升级桌面客户端与后端，并使用新版后端处理路线写入，避免旧版保存流程重串多列关系。
