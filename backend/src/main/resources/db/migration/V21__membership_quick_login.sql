-- V21: 数字会员快捷登录渠道字典表（微信 / 支付宝 / Google / GitHub / Telegram / 其他，可维护、支持内置或自定义 OSS 图标）。

CREATE TABLE IF NOT EXISTS dict_membership_quick_login (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  code VARCHAR(64) NOT NULL COMMENT '稳定编码（大写字母/数字/下划线/短横线，对应 quick_login_providers JSON 元素）',
  name VARCHAR(100) NOT NULL COMMENT '显示名称',
  icon VARCHAR(500) DEFAULT NULL COMMENT '图标标识（preset:quick-login/<slug>、OSS objectKey 或 http/https）',
  color VARCHAR(16) DEFAULT NULL COMMENT '品牌色 HEX',
  sort INT NOT NULL DEFAULT 0 COMMENT '排序权重（越小越靠前）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_m_quick_login_code (code),
  UNIQUE KEY uk_m_quick_login_name (name),
  INDEX idx_m_quick_login_sort (sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员快捷登录渠道字典表';

INSERT INTO dict_membership_quick_login (code, name, icon, color, sort) VALUES
  ('WECHAT',   '微信',     'preset:quick-login/wechat',   '#07C160', 10),
  ('ALIPAY',   '支付宝',   'preset:quick-login/alipay',   '#1677FF', 20),
  ('GOOGLE',   'Google',   'preset:quick-login/google',   '#4285F4', 30),
  ('GITHUB',   'GitHub',   'preset:quick-login/github',   '#171915', 40),
  ('TELEGRAM', 'Telegram', 'preset:quick-login/telegram', '#26A5E4', 50),
  ('OTHER',    '其他',     'preset:quick-login/other',    '#6B7280', 60)
ON DUPLICATE KEY UPDATE code = code;
