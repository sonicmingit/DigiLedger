-- V20: 数字会员使用平台字典表（全平台 / Windows / macOS / Linux / Android / iOS / Web / 服务，可维护、支持内置或自定义 OSS 图标）。

CREATE TABLE IF NOT EXISTS dict_membership_use_platform (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  code VARCHAR(64) NOT NULL COMMENT '稳定编码（小写字母/数字/下划线/短横线）',
  name VARCHAR(100) NOT NULL COMMENT '显示名称',
  icon VARCHAR(500) DEFAULT NULL COMMENT '图标标识（preset:use-platform/<slug>、OSS objectKey 或 http/https）',
  sort INT NOT NULL DEFAULT 0 COMMENT '排序权重（越小越靠前）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_m_use_platform_code (code),
  UNIQUE KEY uk_m_use_platform_name (name),
  INDEX idx_m_use_platform_sort (sort, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数字会员使用平台字典表';

INSERT INTO dict_membership_use_platform (code, name, icon, sort) VALUES
  ('all',       '全平台',   'preset:use-platform/all',       10),
  ('windows',   'Windows',  'preset:use-platform/windows',   20),
  ('macos',     'macOS',    'preset:use-platform/macos',     30),
  ('linux',     'Linux',    'preset:use-platform/linux',     40),
  ('android',   'Android',  'preset:use-platform/android',   50),
  ('ios',       'iOS',      'preset:use-platform/ios',       60),
  ('harmonyos', '鸿蒙',     'preset:use-platform/harmonyos', 70),
  ('web',       'Web',      'preset:use-platform/web',       80),
  ('server',    '服务',     'preset:use-platform/server',    90)
ON DUPLICATE KEY UPDATE code = code;
