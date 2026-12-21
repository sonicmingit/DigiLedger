-- V18: 数字会员模块（独立分类、会员主档、消费/续费/充值流水、导入来源映射、全局提醒配置）
-- 注意：MySQL DDL 隐式提交！执行前必须完成全库备份并在目标 MySQL 8.0 (>=8.0.28) 隔离库验证。
-- 推荐环境：InnoDB / utf8mb4 / utf8mb4_unicode_ci / time_zone='+08:00'

-- 1. 系统设置追加默认到期提醒天数
SET @remind_days_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_setting'
      AND COLUMN_NAME = 'membership_remind_days'
);
SET @remind_days_sql := IF(@remind_days_exists = 0,
    'ALTER TABLE sys_setting ADD COLUMN membership_remind_days INT NOT NULL DEFAULT 30 COMMENT ''数字会员默认到期提醒天数(1-365)''',
    'SELECT 1'
);
PREPARE remind_days_stmt FROM @remind_days_sql;
EXECUTE remind_days_stmt;
DEALLOCATE PREPARE remind_days_stmt;

-- 2. 数字会员独立分类字典（物理删除，有引用 RESTRICT 拒绝）
CREATE TABLE IF NOT EXISTS dict_membership_category (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  code VARCHAR(64) NOT NULL COMMENT '稳定分类编码（小写字母/数字/下划线/短横线）',
  name VARCHAR(100) NOT NULL COMMENT '分类名称',
  color VARCHAR(16) DEFAULT NULL COMMENT '色标 HEX，如 #B7FF3C',
  sort INT NOT NULL DEFAULT 0 COMMENT '排序值（升序）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_membership_category_code (code),
  UNIQUE KEY uk_membership_category_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员分类字典';

-- 预置 9 个一级分类（按 code 幂等补缺，不覆盖用户已改名/色标）
INSERT INTO dict_membership_category (code, name, color, sort) VALUES
  ('ai',         'AI 类',        '#B7FF3C', 10),
  ('efficiency', '效率工具',     '#F59E0B', 20),
  ('note',       '笔记文档',     '#3B82F6', 30),
  ('video',      '视频类',       '#EF4444', 40),
  ('music',      '音乐类',       '#22C55E', 50),
  ('shopping',   '购物生活',     '#F97316', 60),
  ('network',    '网络与服务',   '#8B5CF6', 70),
  ('cloud',      '云服务与存储', '#06B6D4', 80),
  ('other',      '其他',         '#6B7280', 90)
ON DUPLICATE KEY UPDATE code = code;

-- 3. 数字会员档案主表
CREATE TABLE IF NOT EXISTS digital_membership (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  name VARCHAR(200) NOT NULL COMMENT '会员/软件名称',
  category_id BIGINT DEFAULT NULL COMMENT '分类ID（关联 dict_membership_category）',
  billing_type VARCHAR(20) NOT NULL COMMENT '计费类型（创建后锁定）：PERMANENT | RECURRING | ONE_TIME',
  billing_cycle VARCHAR(20) NOT NULL DEFAULT 'NONE' COMMENT '周期类型：NONE | MONTHLY | QUARTERLY | YEARLY | CUSTOM',
  cycle_days INT DEFAULT NULL COMMENT '自定义周期天数（billing_cycle=CUSTOM 时必填，>=1）',
  manual_status VARCHAR(20) DEFAULT NULL COMMENT '手动终态覆盖：NULL(交由派生) | STOPPED | LOST',
  renewal_intent VARCHAR(20) NOT NULL DEFAULT 'NONE' COMMENT '续费意向：NONE | AUTO_RENEW | PLANNED | DO_NOT_RENEW | STOPPED',
  use_platform VARCHAR(128) DEFAULT NULL COMMENT '使用平台（多平台保留逗号拼接原值）',
  account_hint VARCHAR(200) DEFAULT NULL COMMENT '账号/登录方式提示（禁止存密码；列表接口不返回）',
  seat_limit VARCHAR(100) DEFAULT NULL COMMENT '设备/席位限制',
  license_key_enc TEXT COMMENT '激活码密文（AES-256-GCM，格式 enc:v1:<keyId>:<base64>）',
  license_key_last4 VARCHAR(8) DEFAULT NULL COMMENT '激活码末4位（原串长度<=8时为NULL）',
  website_url VARCHAR(500) DEFAULT NULL COMMENT '官网/购买网址（仅 http/https）',
  external_note_url VARCHAR(500) DEFAULT NULL COMMENT '外部笔记链接（仅 http/https）',
  icon VARCHAR(500) DEFAULT NULL COMMENT '软件图标（preset:membership/<slug> 或对象存储 objectKey，复用 DictIconHelper）',
  description VARCHAR(500) DEFAULT NULL COMMENT '一句话简介',
  notes TEXT COMMENT 'Markdown 备注（渲染禁用原始 HTML）',
  first_purchase_date DATE DEFAULT NULL COMMENT '派生缓存：首次购买日期（按有效流水回算，无则回落 legacy）',
  legacy_first_purchase_date DATE DEFAULT NULL COMMENT '历史基准：无流水时的首次购买日期',
  current_expire_date DATE DEFAULT NULL COMMENT '派生缓存：仅 RECURRING 最后有效日(含当日)',
  legacy_expire_date DATE DEFAULT NULL COMMENT '历史基准：仅 RECURRING 无有效周期流水时的到期日',
  long_term_until DATE DEFAULT NULL COMMENT '仅 PERMANENT：历史超长期有效期/长效备注（不参与周期提醒）',
  remind_enabled TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否开启提醒：1开 0关',
  remind_days INT DEFAULT NULL COMMENT '单会员覆盖提醒天数(1-365，NULL 跟随全局)',
  client_request_id VARCHAR(64) DEFAULT NULL COMMENT '客户端幂等请求ID（防双击/重试重复创建）',
  client_request_hash CHAR(64) DEFAULT NULL COMMENT '幂等请求载荷 SHA-256（同ID不同载荷返409）',
  is_deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_membership_client_req (client_request_id),
  INDEX idx_membership_category (category_id, is_deleted),
  INDEX idx_membership_expire_scan (billing_type, is_deleted, current_expire_date, id),
  INDEX idx_membership_list_sort (is_deleted, updated_at, id),
  CONSTRAINT fk_membership_category FOREIGN KEY (category_id)
    REFERENCES dict_membership_category(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员档案表';

-- 4. 消费/续费/升级/充值/赠送流水表
CREATE TABLE IF NOT EXISTS membership_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  membership_id BIGINT NOT NULL COMMENT '所属会员ID',
  record_type VARCHAR(20) NOT NULL COMMENT '类型：INITIAL | RENEWAL | UPGRADE | TOPUP | GIFT',
  plan_name VARCHAR(200) DEFAULT NULL COMMENT '套餐/版本/额度描述',
  platform_id BIGINT DEFAULT NULL COMMENT '购买平台ID（复用 dict_platform）',
  platform_name VARCHAR(100) DEFAULT NULL COMMENT '购买平台名称快照',
  purchase_date DATE DEFAULT NULL COMMENT '付款/购入日期（历史迁移缺日可空）',
  period_start DATE DEFAULT NULL COMMENT '本笔权益开始日（含当日）',
  period_end DATE DEFAULT NULL COMMENT '本笔权益最后有效日（含当日）',
  period_days INT DEFAULT NULL COMMENT '本笔覆盖天数（两端均有效时自动导出，自定义周期折算）',
  billing_cycle_snapshot VARCHAR(20) DEFAULT NULL COMMENT '周期快照（供历史/预估月均折算不随主档修改漂移）',
  extends_period TINYINT(1) NOT NULL DEFAULT 0 COMMENT 'UPGRADE 是否参与推进到期日（0否 1是）',
  exhausted_date DATE DEFAULT NULL COMMENT '用完日期（含当日，仅 ONE_TIME 额度回溯使用）',
  original_amount DECIMAL(12,2) DEFAULT NULL COMMENT '原币种实付金额（历史缺价为 NULL）',
  currency VARCHAR(10) NOT NULL DEFAULT 'CNY' COMMENT 'ISO 4217 币种码（大写）',
  exchange_rate DECIMAL(12,6) DEFAULT NULL COMMENT '折算人民币汇率（外币未知时严格为 NULL，禁止默认 1）',
  amount_cny DECIMAL(12,2) DEFAULT NULL COMMENT '折算人民币金额（统一统计口径；外币未折算为 NULL）',
  order_no VARCHAR(100) DEFAULT NULL COMMENT '订单号（可选）',
  purchase_url VARCHAR(1000) DEFAULT NULL COMMENT '购买链接（仅 http/https）',
  notes TEXT COMMENT '备注',
  source_record_key VARCHAR(128) DEFAULT NULL COMMENT '导入确定性流水键（保留墓碑防重导）',
  client_request_id VARCHAR(64) DEFAULT NULL COMMENT '客户端幂等请求ID',
  client_request_hash CHAR(64) DEFAULT NULL COMMENT '幂等请求载荷 SHA-256',
  is_deleted TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_mrecord_source_key (source_record_key),
  UNIQUE KEY uk_mrecord_client_req (client_request_id),
  INDEX idx_mrecord_period (membership_id, is_deleted, period_end),
  INDEX idx_mrecord_purchase (membership_id, is_deleted, purchase_date, id),
  INDEX idx_mrecord_platform (platform_id, is_deleted),
  INDEX idx_mrecord_stats_date (is_deleted, purchase_date),
  CONSTRAINT fk_mrecord_membership FOREIGN KEY (membership_id)
    REFERENCES digital_membership(id) ON DELETE RESTRICT,
  CONSTRAINT fk_mrecord_platform FOREIGN KEY (platform_id)
    REFERENCES dict_platform(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员消费/续费/充值流水表';

-- 5. 外部导入来源映射表（保留全部 52 条来源，支持合并去重与逻辑删除墓碑）
CREATE TABLE IF NOT EXISTS membership_import_source (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  source_system VARCHAR(32) NOT NULL COMMENT '来源系统，如 FEISHU_BASE',
  source_scope VARCHAR(64) NOT NULL COMMENT '来源库/表标识，如 Qzyub4hhQaYsSZs9UbPc4n2NnFc:tbl2vTjwUntolmRO',
  source_record_id VARCHAR(64) NOT NULL COMMENT '来源记录ID',
  source_payload_hash CHAR(64) DEFAULT NULL COMMENT '来源标准化脱敏摘要哈希',
  membership_id BIGINT NOT NULL COMMENT '映射到的目标主档ID（即使主档逻辑删除也保留映射作墓碑）',
  record_id BIGINT DEFAULT NULL COMMENT '映射到的初始流水ID（若有）',
  resolution VARCHAR(32) NOT NULL COMMENT '映射类型：PRIMARY | MERGED',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次导入时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_import_source (source_system, source_scope, source_record_id),
  INDEX idx_import_membership (membership_id),
  CONSTRAINT fk_import_membership FOREIGN KEY (membership_id)
    REFERENCES digital_membership(id) ON DELETE RESTRICT,
  CONSTRAINT fk_import_record FOREIGN KEY (record_id)
    REFERENCES membership_record(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员外部导入来源映射表';
