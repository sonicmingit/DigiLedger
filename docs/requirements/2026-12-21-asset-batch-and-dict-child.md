# 物品批量操作与字典树内新增子节点

## 物品中心批量操作

- 卡片视图与列表视图均支持勾选物品，出现批量操作栏，展示已选数量，支持全选本页与取消选择。切换视图保留当前页选择，翻页、排序或重新加载后清空选择。
- 批量编辑状态：一次将选中物品设为同一状态（使用中 / 已闲置 / 待出售 / 已出售 / 已丢弃），校验非法状态。
- 批量修改分类：一次将选中物品移到同一分类，服务端校验分类存在，并沿用单条更新的前代关联约束——物品被关联为上代产品且后继在其他分类时拒绝修改。
- 批量添加 / 删除标签：同一弹窗内切换“添加”与“删除”模式。添加时跳过已存在标签避免重复；删除时移除指定标签。标签 ID 先统一校验。
- 新增接口 `PATCH /api/assets/batch`，请求体为 `assetIds` 加可选 `status` / `categoryId` / `addTagIds` / `removeTagIds`，至少提供一项，全部操作在同一事务内完成。

## 字典管理：选中节点下新增子节点

- 分类管理、标签管理选中某个节点后，右侧编辑器顶部出现“在此节点下新增子分类 / 子标签”，点击即切换到新建模式并自动带出上级节点，标题副标题提示“将在「X」下新增子项”。
- 其余品牌 / 平台管理保持原有新建与编辑逻辑不变。

## 数据与兼容

- 无数据库结构变更，复用现有 `device_asset`、`asset_tag_map`、`dict_category`、`dict_tag` 表与既有唯一约束。
- 后端新增 `AssetMapper.updateCategory`、`AssetMapper.batchUpdateStatus`、`AssetTagMapMapper.findTagIdsByAssetId`、`AssetTagMapMapper.deleteByAssetIdAndTagIds` 四个映射方法，未改动既有 SQL 行为。

## 验证记录

- 后端 `mvn compile` 通过；`AssetServiceImplTest` 12 项测试全部通过（含新增的批量更新与空选 / 非法状态两项用例）。
- 全量后端测试 103 项，102 项通过，1 项为既有失败：`WishlistAgentTest.retryKeepsOriginalPurchaseSnapshot` 因 V17 心愿转物品新增 `AssetMapper` 锁而未在测试中 Mock，属本次改动前已存在的问题。
- 前端 `vue-tsc --noEmit && vite build` 通过。
