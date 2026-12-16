-- 补齐新增内置品牌与平台图标的幂等回填（仅更新 icon 为空的记录，绝不覆盖已有配置）

-- 品牌回填第 1 轮：按完整品牌名称精确匹配
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(name)) IN ('nokia', '诺基亚') THEN 'preset:brand/nokia'
    WHEN LOWER(TRIM(name)) IN ('motorola', 'moto', '摩托罗拉') THEN 'preset:brand/motorola'
    WHEN LOWER(TRIM(name)) IN ('lg') THEN 'preset:brand/lg'
    WHEN LOWER(TRIM(name)) IN ('scishare', '心想') THEN 'preset:brand/scishare'
    WHEN LOWER(TRIM(name)) IN ('flair', 'wizard', 'flair espresso') THEN 'preset:brand/flair'
    WHEN LOWER(TRIM(name)) IN ('smartisan', '锤子', '锤子手机', '锤子科技', '坚果') THEN 'preset:brand/smartisan'
    WHEN LOWER(TRIM(name)) IN ('worx', '威克士') THEN 'preset:brand/worx'
    WHEN LOWER(TRIM(name)) IN ('bosch', '博世') THEN 'preset:brand/bosch'
    WHEN LOWER(TRIM(name)) IN ('hoto', '小猴', '小猴工具') THEN 'preset:brand/hoto'
    WHEN LOWER(TRIM(name)) IN ('olympus', '奥林巴斯', 'om system') THEN 'preset:brand/olympus'
    WHEN LOWER(TRIM(name)) IN ('oneplus', '一加') THEN 'preset:brand/oneplus'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 品牌回填第 2 轮：对仍为空的记录按别名精确匹配
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('nokia', '诺基亚') THEN 'preset:brand/nokia'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('motorola', 'moto', '摩托罗拉') THEN 'preset:brand/motorola'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('lg') THEN 'preset:brand/lg'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('scishare', '心想') THEN 'preset:brand/scishare'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('flair', 'wizard', 'flair espresso') THEN 'preset:brand/flair'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('smartisan', '锤子', '锤子手机', '锤子科技', '坚果') THEN 'preset:brand/smartisan'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('worx', '威克士') THEN 'preset:brand/worx'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('bosch', '博世') THEN 'preset:brand/bosch'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('hoto', '小猴', '小猴工具') THEN 'preset:brand/hoto'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('olympus', '奥林巴斯', 'om system') THEN 'preset:brand/olympus'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('oneplus', '一加') THEN 'preset:brand/oneplus'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 平台回填：补齐拓竹商城与论坛/社区平台图标
UPDATE dict_platform
SET icon = CASE
    WHEN LOWER(name) LIKE '%拓竹%' OR LOWER(name) LIKE '%bambulab%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('bambulab.cn', 'www.bambulab.cn', 'bambulab.com', 'www.bambulab.com', 'store.bambulab.com', 'store.bambulab.cn')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.bambulab.%'
      THEN 'preset:platform/bambulab-store'
    WHEN LOWER(name) LIKE '%论坛%' OR LOWER(name) LIKE '%社区%' OR LOWER(name) LIKE '%贴吧%'
      OR LOWER(name) LIKE '%chiphell%' OR LOWER(name) LIKE '%v2ex%' OR LOWER(name) LIKE '%酷安%'
      THEN 'preset:platform/forum'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';
