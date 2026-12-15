CREATE TABLE IF NOT EXISTS asset_price_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  asset_id BIGINT NOT NULL COMMENT '关联物品ID',
  price DECIMAL(12,2) NOT NULL COMMENT '观测价格',
  observed_date DATE NOT NULL COMMENT '发现/记录日期',
  platform_id BIGINT NULL COMMENT '发现平台ID',
  platform_name VARCHAR(100) NULL COMMENT '发现平台名称',
  product_link VARCHAR(2000) NULL COMMENT '相关链接地址',
  attachments JSON NULL COMMENT '相关截图（objectKey JSON数组）',
  notes TEXT NULL COMMENT '备注',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX idx_asset_price_asset_date (asset_id, observed_date, id),
  CONSTRAINT fk_asset_price_asset FOREIGN KEY (asset_id) REFERENCES device_asset(id) ON DELETE CASCADE,
  CONSTRAINT fk_asset_price_platform FOREIGN KEY (platform_id) REFERENCES dict_platform(id) ON DELETE SET NULL
) COMMENT='主商品历史价格变动记录';
