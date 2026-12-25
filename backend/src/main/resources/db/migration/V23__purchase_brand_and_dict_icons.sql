-- V23: 1) purchase 表新增可选品牌字段（供配件/服务购买选择品牌）
--      2) 幂等补充常用存储/外设/出行/XR 等品牌字典记录
--      3) 幂等回填品牌、平台、使用平台缺失的内置默认图标（仅更新 icon 为空的记录）

-- 1. purchase 表新增 brand_id / brand_name 及索引外键
SET @purchase_brand_id_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'purchase' AND COLUMN_NAME = 'brand_id'
);
SET @purchase_brand_id_sql := IF(@purchase_brand_id_exists = 0,
    'ALTER TABLE purchase ADD COLUMN brand_id BIGINT NULL COMMENT ''品牌ID（配件/服务可选）'' AFTER name',
    'SELECT 1'
);
PREPARE purchase_brand_id_stmt FROM @purchase_brand_id_sql;
EXECUTE purchase_brand_id_stmt;
DEALLOCATE PREPARE purchase_brand_id_stmt;

SET @purchase_brand_name_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'purchase' AND COLUMN_NAME = 'brand_name'
);
SET @purchase_brand_name_sql := IF(@purchase_brand_name_exists = 0,
    'ALTER TABLE purchase ADD COLUMN brand_name VARCHAR(100) NULL COMMENT ''品牌名称（冗余）'' AFTER brand_id',
    'SELECT 1'
);
PREPARE purchase_brand_name_stmt FROM @purchase_brand_name_sql;
EXECUTE purchase_brand_name_stmt;
DEALLOCATE PREPARE purchase_brand_name_stmt;

SET @purchase_brand_idx_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'purchase' AND INDEX_NAME = 'idx_purchase_brand'
);
SET @purchase_brand_idx_sql := IF(@purchase_brand_idx_exists = 0,
    'ALTER TABLE purchase ADD INDEX idx_purchase_brand (brand_id)',
    'SELECT 1'
);
PREPARE purchase_brand_idx_stmt FROM @purchase_brand_idx_sql;
EXECUTE purchase_brand_idx_stmt;
DEALLOCATE PREPARE purchase_brand_idx_stmt;

SET @purchase_brand_fk_exists := (
    SELECT COUNT(*)
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'purchase' AND CONSTRAINT_NAME = 'fk_purchase_brand'
);
SET @purchase_brand_fk_sql := IF(@purchase_brand_fk_exists = 0,
    'ALTER TABLE purchase ADD CONSTRAINT fk_purchase_brand FOREIGN KEY (brand_id) REFERENCES dict_brand(id) ON DELETE SET NULL',
    'SELECT 1'
);
PREPARE purchase_brand_fk_stmt FROM @purchase_brand_fk_sql;
EXECUTE purchase_brand_fk_stmt;
DEALLOCATE PREPARE purchase_brand_fk_stmt;

-- 2. 幂等新增常见品牌（存储/内存/硬盘/闪存、PC外设、两轮出行、清洁、影像、汽车、充电与XR）
INSERT IGNORE INTO dict_brand (name, alias, initial, icon, sort) VALUES
  ('金士顿', 'Kingston', 'J', 'preset:brand/kingston', 0),
  ('雷克沙', 'Lexar', 'L', 'preset:brand/lexar', 0),
  ('西数', 'Western Digital', 'X', 'preset:brand/wd', 0),
  ('希捷', 'Seagate', 'X', 'preset:brand/seagate', 0),
  ('闪迪', 'SanDisk', 'S', 'preset:brand/sandisk', 0),
  ('英睿达', 'Crucial', 'Y', 'preset:brand/crucial', 0),
  ('铠侠', 'KIOXIA', 'K', 'preset:brand/kioxia', 0),
  ('致态', 'ZHITAI', 'Z', 'preset:brand/zhitai', 0),
  ('海盗船', 'Corsair', 'H', 'preset:brand/corsair', 0),
  ('芝奇', 'G.SKILL', 'Z', 'preset:brand/gskill', 0),
  ('东芝', 'TOSHIBA', 'D', 'preset:brand/toshiba', 0),
  ('威刚', 'ADATA', 'W', 'preset:brand/adata', 0),
  ('金百达', 'KingBank', 'J', 'preset:brand/kingbank', 0),
  ('联想', 'Lenovo', 'L', 'preset:brand/lenovo', 0),
  ('宏碁', 'Acer', 'H', 'preset:brand/acer', 0),
  ('戴尔', 'Dell', 'D', 'preset:brand/dell', 0),
  ('罗技', 'Logitech', 'L', 'preset:brand/logitech', 0),
  ('IKBC', 'ikbc', 'I', 'preset:brand/ikbc', 0),
  ('九号', 'Ninebot', 'J', 'preset:brand/ninebot', 0),
  ('小牛', 'NIU', 'X', 'preset:brand/niu', 0),
  ('石头', 'Roborock', 'S', 'preset:brand/roborock', 0),
  ('大疆', 'DJI', 'D', 'preset:brand/dji', 0),
  ('GoPro', 'GoPro', 'G', 'preset:brand/gopro', 0),
  ('日产', 'Nissan', 'R', 'preset:brand/nissan', 0),
  ('酷态科', 'CUKTECH', 'K', 'preset:brand/cuktech', 0),
  ('雷鸟', 'RayNeo', 'L', 'preset:brand/rayneo', 0),
  ('XREAL', 'Xreal', 'X', 'preset:brand/xreal', 0),
  ('PICO', 'PICO', 'P', 'preset:brand/pico', 0),
  ('3M', '3M', '3', 'preset:brand/3m', 0);

-- 3. 品牌图标回填第 1 轮：按完整品牌名称匹配
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(name)) IN ('3w') THEN 'preset:brand/3w'
    WHEN LOWER(TRIM(name)) IN ('3m') THEN 'preset:brand/3m'
    WHEN LOWER(TRIM(name)) IN ('lazzi') THEN 'preset:brand/lazzi'
    WHEN LOWER(TRIM(name)) IN ('tita') THEN 'preset:brand/tita'
    WHEN LOWER(TRIM(name)) IN ('bialetti', '比乐蒂') THEN 'preset:brand/bialetti'
    WHEN LOWER(TRIM(name)) IN ('tesla', 'telsa', '特斯拉') THEN 'preset:brand/tesla'
    WHEN LOWER(TRIM(name)) IN ('mazda', '马自达') THEN 'preset:brand/mazda'
    WHEN LOWER(TRIM(name)) IN ('haloblk', '黑洛') THEN 'preset:brand/haloblk'
    WHEN LOWER(TRIM(name)) IN ('kingston', '金士顿', 'fury') THEN 'preset:brand/kingston'
    WHEN LOWER(TRIM(name)) IN ('lexar', '雷克沙') THEN 'preset:brand/lexar'
    WHEN LOWER(TRIM(name)) IN ('seagate', '希捷') THEN 'preset:brand/seagate'
    WHEN LOWER(TRIM(name)) IN ('crucial', '英睿达', '美光', 'micron') THEN 'preset:brand/crucial'
    WHEN LOWER(TRIM(name)) IN ('kioxia', '铠侠') THEN 'preset:brand/kioxia'
    WHEN LOWER(TRIM(name)) IN ('zhitai', '致态', '长江存储') THEN 'preset:brand/zhitai'
    WHEN LOWER(TRIM(name)) IN ('corsair', '海盗船', '美商海盗船') THEN 'preset:brand/corsair'
    WHEN LOWER(TRIM(name)) IN ('g.skill', 'gskill', '芝奇') THEN 'preset:brand/gskill'
    WHEN LOWER(TRIM(name)) IN ('toshiba', '东芝') THEN 'preset:brand/toshiba'
    WHEN LOWER(TRIM(name)) IN ('adata', '威刚', 'xpg') THEN 'preset:brand/adata'
    WHEN LOWER(TRIM(name)) IN ('kingbank', '金百达') THEN 'preset:brand/kingbank'
    WHEN LOWER(TRIM(name)) IN ('acer', '宏碁', '掠夺者', 'predator') THEN 'preset:brand/acer'
    WHEN LOWER(TRIM(name)) IN ('ikbc') THEN 'preset:brand/ikbc'
    WHEN LOWER(TRIM(name)) IN ('ninebot', 'segway', '九号', '九号电动', '九号公司') THEN 'preset:brand/ninebot'
    WHEN LOWER(TRIM(name)) IN ('niu', '小牛', '小牛电动') THEN 'preset:brand/niu'
    WHEN LOWER(TRIM(name)) IN ('roborock', '石头', '石头科技') THEN 'preset:brand/roborock'
    WHEN LOWER(TRIM(name)) IN ('nissan', '日产', '东风日产', '尼桑') THEN 'preset:brand/nissan'
    WHEN LOWER(TRIM(name)) IN ('cuktech', '酷态科', '紫米', 'zmi') THEN 'preset:brand/cuktech'
    WHEN LOWER(TRIM(name)) IN ('rayneo', 'ffalcon', '雷鸟', '雷鸟创新') THEN 'preset:brand/rayneo'
    WHEN LOWER(TRIM(name)) IN ('xreal', 'nreal') THEN 'preset:brand/xreal'
    WHEN LOWER(TRIM(name)) IN ('pico') THEN 'preset:brand/pico'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 品牌图标回填第 2 轮：对仍为空的记录按别名匹配
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('3w') THEN 'preset:brand/3w'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('3m') THEN 'preset:brand/3m'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('lazzi') THEN 'preset:brand/lazzi'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('tita') THEN 'preset:brand/tita'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('bialetti', '比乐蒂') THEN 'preset:brand/bialetti'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('tesla', 'telsa', '特斯拉') THEN 'preset:brand/tesla'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('mazda', '马自达') THEN 'preset:brand/mazda'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('haloblk', '黑洛') THEN 'preset:brand/haloblk'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('kingston', '金士顿', 'fury') THEN 'preset:brand/kingston'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('lexar', '雷克沙') THEN 'preset:brand/lexar'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('seagate', '希捷') THEN 'preset:brand/seagate'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('crucial', '英睿达', '美光', 'micron') THEN 'preset:brand/crucial'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('kioxia', '铠侠') THEN 'preset:brand/kioxia'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('zhitai', '致态', '长江存储') THEN 'preset:brand/zhitai'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('corsair', '海盗船', '美商海盗船') THEN 'preset:brand/corsair'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('g.skill', 'gskill', '芝奇') THEN 'preset:brand/gskill'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('toshiba', '东芝') THEN 'preset:brand/toshiba'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('adata', '威刚', 'xpg') THEN 'preset:brand/adata'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('kingbank', '金百达') THEN 'preset:brand/kingbank'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('acer', '宏碁', '掠夺者', 'predator') THEN 'preset:brand/acer'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('ikbc') THEN 'preset:brand/ikbc'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('ninebot', 'segway', '九号', '九号电动', '九号公司') THEN 'preset:brand/ninebot'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('niu', '小牛', '小牛电动') THEN 'preset:brand/niu'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('roborock', '石头', '石头科技') THEN 'preset:brand/roborock'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('nissan', '日产', '东风日产', '尼桑') THEN 'preset:brand/nissan'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('cuktech', '酷态科', '紫米', 'zmi') THEN 'preset:brand/cuktech'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('rayneo', 'ffalcon', '雷鸟', '雷鸟创新') THEN 'preset:brand/rayneo'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('xreal', 'nreal') THEN 'preset:brand/xreal'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('pico') THEN 'preset:brand/pico'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 4. 平台图标回填：补齐微信、小红书、小特商店、支付宝、爱回收、云闪付
UPDATE dict_platform
SET icon = CASE
    WHEN LOWER(name) LIKE '%微信%' OR LOWER(name) LIKE '%wechat%' OR LOWER(name) LIKE '%weixin%'
      THEN 'preset:platform/wechat'
    WHEN LOWER(name) LIKE '%小红书%' OR LOWER(name) LIKE '%xiaohongshu%'
      THEN 'preset:platform/xiaohongshu'
    WHEN LOWER(name) LIKE '%小特%' OR LOWER(name) LIKE '%xiaote%'
      THEN 'preset:platform/xiaote'
    WHEN LOWER(name) LIKE '%支付宝%' OR LOWER(name) LIKE '%alipay%'
      THEN 'preset:platform/alipay'
    WHEN LOWER(name) LIKE '%爱回收%' OR LOWER(name) LIKE '%aihuishou%'
      THEN 'preset:platform/aihuishou'
    WHEN LOWER(name) LIKE '%云闪付%' OR LOWER(name) LIKE '%银联%' OR LOWER(name) LIKE '%unionpay%'
      OR LOWER(COALESCE(link, '')) LIKE '%unionpay.com%' OR LOWER(COALESCE(link, '')) LIKE '%95516.com%'
      THEN 'preset:platform/unionpay'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 5. 数字会员使用平台图标回填：补齐 Google Play
UPDATE dict_membership_use_platform
SET icon = 'preset:use-platform/google-play'
WHERE (icon IS NULL OR TRIM(icon) = '')
  AND (
    LOWER(TRIM(code)) IN ('google-play', 'google_play', 'googleplay')
    OR LOWER(TRIM(name)) IN ('google play', 'googleplay', 'play store', '谷歌商店')
  );
