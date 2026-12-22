-- V19: 数字会员结构化登录方式（账号、邮箱、手机、快捷登录多选）及用户可维护的常用登录信息预设表。

ALTER TABLE digital_membership
  ADD COLUMN login_account VARCHAR(128) DEFAULT NULL COMMENT '登录账号/用户名（禁止存密码；列表与导出不返回）' AFTER account_hint,
  ADD COLUMN login_email VARCHAR(200) DEFAULT NULL COMMENT '绑定邮箱（列表与导出不返回）' AFTER login_account,
  ADD COLUMN login_phone VARCHAR(64) DEFAULT NULL COMMENT '绑定手机号（列表与导出不返回）' AFTER login_email,
  ADD COLUMN quick_login_providers VARCHAR(255) DEFAULT NULL COMMENT '快捷登录渠道 JSON 数组：WECHAT|ALIPAY|GOOGLE|GITHUB|OTHER' AFTER login_phone,
  ADD COLUMN quick_login_other VARCHAR(100) DEFAULT NULL COMMENT '勾选 OTHER 时的补充说明' AFTER quick_login_providers;

CREATE TABLE IF NOT EXISTS digital_membership_login_preset (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  preset_type VARCHAR(20) NOT NULL COMMENT '类型：ACCOUNT | EMAIL | PHONE',
  label VARCHAR(100) DEFAULT NULL COMMENT '备注标签，如 主邮箱 / 工作手机',
  value VARCHAR(200) NOT NULL COMMENT '实际账号/邮箱/手机号（禁存密码）',
  sort INT NOT NULL DEFAULT 0 COMMENT '排序权重（越小越靠前）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_m_login_preset (preset_type, value),
  INDEX idx_m_login_preset_sort (preset_type, sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员常用登录信息预设表';
