-- V22: 数字会员购买流水支持「是否启用」与「启用日期」（囤货未启用不顺延到期日，单向开启），并将 current_expire_date 作为持久化有效期权威字段。

ALTER TABLE membership_record
  ADD COLUMN is_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否已启用：1已启用 0未启用（周期流水支持0->1单向开启）' AFTER extends_period,
  ADD COLUMN activated_date DATE DEFAULT NULL COMMENT '启用日期（默认等于购买日期；未启用为空）' AFTER is_enabled;

-- 存量历史流水默认补齐启用状态与启用日期（无购买日期的少数历史记录保留 NULL）
UPDATE membership_record
SET is_enabled = 1,
    activated_date = purchase_date
WHERE activated_date IS NULL
  AND purchase_date IS NOT NULL;

-- 确保既有周期会员若仅有 legacy_expire_date，则初始化写入 current_expire_date 作为持久化基准
UPDATE digital_membership
SET current_expire_date = legacy_expire_date
WHERE billing_type = 'RECURRING'
  AND current_expire_date IS NULL
  AND legacy_expire_date IS NOT NULL;
