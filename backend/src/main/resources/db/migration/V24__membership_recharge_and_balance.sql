-- V24: 数字会员拆分「单次(ONE_TIME)」与「充值(RECHARGE)」，为充值会员增加人民币剩余余额字段

-- 1. digital_membership 追加 remaining_balance 列（仅 RECHARGE 使用，单位 CNY，最低 0）
SET @balance_col_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'digital_membership'
      AND COLUMN_NAME = 'remaining_balance'
);
SET @balance_col_sql := IF(@balance_col_exists = 0,
    'ALTER TABLE digital_membership ADD COLUMN remaining_balance DECIMAL(12,2) DEFAULT NULL COMMENT ''仅 RECHARGE：当前剩余余额(CNY，最低 0)'' AFTER long_term_until',
    'SELECT 1'
);
PREPARE balance_col_stmt FROM @balance_col_sql;
EXECUTE balance_col_stmt;
DEALLOCATE PREPARE balance_col_stmt;

-- 2. 存量 ONE_TIME 中包含 TOPUP 充值流水或已标记用完日期的档案自动迁为 RECHARGE
UPDATE digital_membership m
SET m.billing_type = 'RECHARGE'
WHERE m.billing_type = 'ONE_TIME'
  AND m.is_deleted = 0
  AND EXISTS (
      SELECT 1
      FROM membership_record r
      WHERE r.membership_id = m.id
        AND r.is_deleted = 0
        AND (r.record_type = 'TOPUP' OR r.exhausted_date IS NOT NULL)
  );

-- 3. 为未初始化余额的 RECHARGE 档案按当前未用完的额度流水折算人民币之和回填余额（最低 0）
UPDATE digital_membership m
LEFT JOIN (
    SELECT
        r.membership_id,
        COALESCE(SUM(CASE
            WHEN r.exhausted_date IS NULL AND r.record_type IN ('INITIAL', 'TOPUP')
            THEN COALESCE(r.amount_cny, 0)
            ELSE 0
        END), 0.00) AS active_amount
    FROM membership_record r
    WHERE r.is_deleted = 0
    GROUP BY r.membership_id
) s ON s.membership_id = m.id
SET m.remaining_balance = GREATEST(0.00, COALESCE(s.active_amount, 0.00))
WHERE m.billing_type = 'RECHARGE'
  AND m.remaining_balance IS NULL;
