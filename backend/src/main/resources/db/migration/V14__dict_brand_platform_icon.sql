-- 为品牌字典与平台字典幂等新增图标字段，并按名称/别名/主机名回填常见内置图标
SET @brand_icon_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dict_brand' AND COLUMN_NAME = 'icon'
);
SET @brand_icon_sql := IF(@brand_icon_exists = 0,
    'ALTER TABLE dict_brand ADD COLUMN icon VARCHAR(500) NULL COMMENT ''图标标识（preset:...）或对象存储路径'' AFTER initial',
    'SELECT 1'
);
PREPARE brand_icon_stmt FROM @brand_icon_sql;
EXECUTE brand_icon_stmt;
DEALLOCATE PREPARE brand_icon_stmt;

SET @platform_icon_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dict_platform' AND COLUMN_NAME = 'icon'
);
SET @platform_icon_sql := IF(@platform_icon_exists = 0,
    'ALTER TABLE dict_platform ADD COLUMN icon VARCHAR(500) NULL COMMENT ''图标标识（preset:...）或对象存储路径'' AFTER link',
    'SELECT 1'
);
PREPARE platform_icon_stmt FROM @platform_icon_sql;
EXECUTE platform_icon_stmt;
DEALLOCATE PREPARE platform_icon_stmt;

-- 品牌回填第 1 轮：优先按完整品牌名称精确匹配（防止别名抢占主名称）
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(name)) IN ('apple', '苹果') THEN 'preset:brand/apple'
    WHEN LOWER(TRIM(name)) IN ('sony', '索尼') THEN 'preset:brand/sony'
    WHEN LOWER(TRIM(name)) IN ('canon', '佳能') THEN 'preset:brand/canon'
    WHEN LOWER(TRIM(name)) IN ('nikon', '尼康') THEN 'preset:brand/nikon'
    WHEN LOWER(TRIM(name)) IN ('fujifilm', 'fuji', '富士') THEN 'preset:brand/fujifilm'
    WHEN LOWER(TRIM(name)) IN ('dji', '大疆', '大疆创新') THEN 'preset:brand/dji'
    WHEN LOWER(TRIM(name)) IN ('xiaomi', 'mi', '小米', '米家', 'redmi', '红米') THEN 'preset:brand/xiaomi'
    WHEN LOWER(TRIM(name)) IN ('huawei', '华为') THEN 'preset:brand/huawei'
    WHEN LOWER(TRIM(name)) IN ('honor', '荣耀') THEN 'preset:brand/honor'
    WHEN LOWER(TRIM(name)) IN ('samsung', '三星') THEN 'preset:brand/samsung'
    WHEN LOWER(TRIM(name)) IN ('sigma', '适马') THEN 'preset:brand/sigma'
    WHEN LOWER(TRIM(name)) IN ('tamron', '腾龙') THEN 'preset:brand/tamron'
    WHEN LOWER(TRIM(name)) IN ('leica', '徕卡') THEN 'preset:brand/leica'
    WHEN LOWER(TRIM(name)) IN ('bambu lab', 'bambulab', '拓竹', '拓竹科技') THEN 'preset:brand/bambulab'
    WHEN LOWER(TRIM(name)) IN ('logitech', 'logi', '罗技') THEN 'preset:brand/logitech'
    WHEN LOWER(TRIM(name)) IN ('anker', '安克', '安克创新') THEN 'preset:brand/anker'
    WHEN LOWER(TRIM(name)) IN ('nintendo', '任天堂') THEN 'preset:brand/nintendo'
    WHEN LOWER(TRIM(name)) IN ('lenovo', '联想', 'thinkpad') THEN 'preset:brand/lenovo'
    WHEN LOWER(TRIM(name)) IN ('asus', '华硕', 'rog', '玩家国度') THEN 'preset:brand/asus'
    WHEN LOWER(TRIM(name)) IN ('dell', '戴尔', 'alienware') THEN 'preset:brand/dell'
    WHEN LOWER(TRIM(name)) IN ('hp', '惠普') THEN 'preset:brand/hp'
    WHEN LOWER(TRIM(name)) IN ('microsoft', '微软', 'surface', 'xbox') THEN 'preset:brand/microsoft'
    WHEN LOWER(TRIM(name)) IN ('google', '谷歌', 'pixel') THEN 'preset:brand/google'
    WHEN LOWER(TRIM(name)) IN ('bose', '博士') THEN 'preset:brand/bose'
    WHEN LOWER(TRIM(name)) IN ('sennheiser', '森海塞尔') THEN 'preset:brand/sennheiser'
    WHEN LOWER(TRIM(name)) IN ('marshall', '马歇尔') THEN 'preset:brand/marshall'
    WHEN LOWER(TRIM(name)) IN ('audio-technica', 'audiotechnica', '铁三角') THEN 'preset:brand/audiotechnica'
    WHEN LOWER(TRIM(name)) IN ('gopro', '狗牌') THEN 'preset:brand/gopro'
    WHEN LOWER(TRIM(name)) IN ('insta360', '影石', '影石insta360') THEN 'preset:brand/insta360'
    WHEN LOWER(TRIM(name)) IN ('synology', '群晖') THEN 'preset:brand/synology'
    WHEN LOWER(TRIM(name)) IN ('sandisk', '闪迪') THEN 'preset:brand/sandisk'
    WHEN LOWER(TRIM(name)) IN ('wd', 'western digital', '西数', '西部数据') THEN 'preset:brand/wd'
    WHEN LOWER(TRIM(name)) IN ('ugreen', '绿联') THEN 'preset:brand/ugreen'
    WHEN LOWER(TRIM(name)) IN ('baseus', '倍思') THEN 'preset:brand/baseus'
    WHEN LOWER(TRIM(name)) IN ('dyson', '戴森') THEN 'preset:brand/dyson'
    WHEN LOWER(TRIM(name)) IN ('garmin', '佳明') THEN 'preset:brand/garmin'
    WHEN LOWER(TRIM(name)) IN ('oppo', '欧珀') THEN 'preset:brand/oppo'
    WHEN LOWER(TRIM(name)) IN ('vivo', '维沃', 'iqoo') THEN 'preset:brand/vivo'
    WHEN LOWER(TRIM(name)) IN ('panasonic', '松下', 'lumix') THEN 'preset:brand/panasonic'
    WHEN LOWER(TRIM(name)) IN ('hasselblad', '哈苏') THEN 'preset:brand/hasselblad'
    WHEN LOWER(TRIM(name)) IN ('razer', '雷蛇') THEN 'preset:brand/razer'
    WHEN LOWER(TRIM(name)) IN ('shokz', '韶音', 'aftershokz') THEN 'preset:brand/shokz'
    WHEN LOWER(TRIM(name)) IN ('keychron', '渴创') THEN 'preset:brand/keychron'
    WHEN LOWER(TRIM(name)) IN ('godox', '神牛') THEN 'preset:brand/godox'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 品牌回填第 2 轮：对仍为空的记录再按别名精确匹配
UPDATE dict_brand
SET icon = CASE
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('apple', '苹果') THEN 'preset:brand/apple'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('sony', '索尼') THEN 'preset:brand/sony'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('canon', '佳能') THEN 'preset:brand/canon'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('nikon', '尼康') THEN 'preset:brand/nikon'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('fujifilm', 'fuji', '富士') THEN 'preset:brand/fujifilm'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('dji', '大疆', '大疆创新') THEN 'preset:brand/dji'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('xiaomi', 'mi', '小米', '米家', 'redmi', '红米') THEN 'preset:brand/xiaomi'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('huawei', '华为') THEN 'preset:brand/huawei'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('honor', '荣耀') THEN 'preset:brand/honor'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('samsung', '三星') THEN 'preset:brand/samsung'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('sigma', '适马') THEN 'preset:brand/sigma'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('tamron', '腾龙') THEN 'preset:brand/tamron'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('leica', '徕卡') THEN 'preset:brand/leica'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('bambu lab', 'bambulab', '拓竹', '拓竹科技') THEN 'preset:brand/bambulab'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('logitech', 'logi', '罗技') THEN 'preset:brand/logitech'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('anker', '安克', '安克创新') THEN 'preset:brand/anker'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('nintendo', '任天堂') THEN 'preset:brand/nintendo'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('lenovo', '联想', 'thinkpad') THEN 'preset:brand/lenovo'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('asus', '华硕', 'rog', '玩家国度') THEN 'preset:brand/asus'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('dell', '戴尔', 'alienware') THEN 'preset:brand/dell'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('hp', '惠普') THEN 'preset:brand/hp'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('microsoft', '微软', 'surface', 'xbox') THEN 'preset:brand/microsoft'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('google', '谷歌', 'pixel') THEN 'preset:brand/google'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('bose', '博士') THEN 'preset:brand/bose'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('sennheiser', '森海塞尔') THEN 'preset:brand/sennheiser'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('marshall', '马歇尔') THEN 'preset:brand/marshall'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('audio-technica', 'audiotechnica', '铁三角') THEN 'preset:brand/audiotechnica'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('gopro', '狗牌') THEN 'preset:brand/gopro'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('insta360', '影石', '影石insta360') THEN 'preset:brand/insta360'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('synology', '群晖') THEN 'preset:brand/synology'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('sandisk', '闪迪') THEN 'preset:brand/sandisk'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('wd', 'western digital', '西数', '西部数据') THEN 'preset:brand/wd'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('ugreen', '绿联') THEN 'preset:brand/ugreen'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('baseus', '倍思') THEN 'preset:brand/baseus'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('dyson', '戴森') THEN 'preset:brand/dyson'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('garmin', '佳明') THEN 'preset:brand/garmin'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('oppo', '欧珀') THEN 'preset:brand/oppo'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('vivo', '维沃', 'iqoo') THEN 'preset:brand/vivo'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('panasonic', '松下', 'lumix') THEN 'preset:brand/panasonic'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('hasselblad', '哈苏') THEN 'preset:brand/hasselblad'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('razer', '雷蛇') THEN 'preset:brand/razer'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('shokz', '韶音', 'aftershokz') THEN 'preset:brand/shokz'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('keychron', '渴创') THEN 'preset:brand/keychron'
    WHEN LOWER(TRIM(COALESCE(alias, ''))) IN ('godox', '神牛') THEN 'preset:brand/godox'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';

-- 平台回填：优先按平台名称与提取后的主机名匹配，旧闲鱼域名 2.taobao.com 优先于淘宝
UPDATE dict_platform
SET icon = CASE
    WHEN LOWER(name) LIKE '%闲鱼%' OR LOWER(name) LIKE '%xianyu%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('2.taobao.com', 'goofish.com', 'www.goofish.com', 'm.tb.cn')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.goofish.com'
      THEN 'preset:platform/xianyu'
    WHEN LOWER(name) LIKE '%小米有品%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('xiaomiyoupin.com', 'www.xiaomiyoupin.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.xiaomiyoupin.com'
      THEN 'preset:platform/xiaomi-youpin'
    WHEN LOWER(name) LIKE '%小米%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('mi.com', 'www.mi.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.mi.com'
      THEN 'preset:platform/xiaomi-mall'
    WHEN LOWER(name) LIKE '%天猫%' OR LOWER(name) LIKE '%tmall%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('tmall.com', 'www.tmall.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.tmall.com'
      THEN 'preset:platform/tmall'
    WHEN LOWER(name) LIKE '%淘宝%' OR LOWER(name) LIKE '%taobao%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('taobao.com', 'www.taobao.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.taobao.com'
      THEN 'preset:platform/taobao'
    WHEN LOWER(name) LIKE '%京东%' OR LOWER(TRIM(name)) = 'jd'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('jd.com', 'www.jd.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.jd.com'
      THEN 'preset:platform/jd'
    WHEN LOWER(name) LIKE '%拼多多%' OR LOWER(TRIM(name)) = 'pdd'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('pinduoduo.com', 'www.pinduoduo.com', 'yangkeduo.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.pinduoduo.com'
      THEN 'preset:platform/pinduoduo'
    WHEN LOWER(name) LIKE '%抖音%' OR LOWER(name) LIKE '%douyin%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('douyin.com', 'www.douyin.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.douyin.com'
      THEN 'preset:platform/douyin'
    WHEN LOWER(name) LIKE '%小红书%' OR LOWER(name) LIKE '%xiaohongshu%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('xiaohongshu.com', 'www.xiaohongshu.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.xiaohongshu.com'
      THEN 'preset:platform/xiaohongshu'
    WHEN LOWER(name) LIKE '%得物%' OR LOWER(name) LIKE '%poizon%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('dewu.com', 'www.dewu.com', 'poizon.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.dewu.com'
      THEN 'preset:platform/dewu'
    WHEN LOWER(name) LIKE '%apple%' OR LOWER(name) LIKE '%苹果%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('apple.com', 'www.apple.com', 'apple.com.cn', 'www.apple.com.cn')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.apple.com'
      THEN 'preset:platform/apple-store'
    WHEN LOWER(name) LIKE '%华为%' OR LOWER(name) LIKE '%vmall%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('vmall.com', 'www.vmall.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.vmall.com'
      THEN 'preset:platform/huawei-vmall'
    WHEN LOWER(name) LIKE '%亚马逊%' OR LOWER(name) LIKE '%amazon%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE 'amazon.%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.amazon.%'
      THEN 'preset:platform/amazon'
    WHEN LOWER(name) LIKE '%b&h%' OR LOWER(name) LIKE '%bhphoto%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('bhphotovideo.com', 'www.bhphotovideo.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.bhphotovideo.com'
      THEN 'preset:platform/bhphoto'
    WHEN LOWER(name) LIKE '%苏宁%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('suning.com', 'www.suning.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.suning.com'
      THEN 'preset:platform/suning'
    WHEN LOWER(name) LIKE '%唯品会%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('vip.com', 'www.vip.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.vip.com'
      THEN 'preset:platform/vip'
    WHEN LOWER(name) LIKE '%值得买%' OR LOWER(name) LIKE '%smzdm%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('smzdm.com', 'www.smzdm.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.smzdm.com'
      THEN 'preset:platform/smzdm'
    WHEN LOWER(name) LIKE '%转转%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('zhuanzhuan.com', 'www.zhuanzhuan.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.zhuanzhuan.com'
      THEN 'preset:platform/zhuanzhuan'
    WHEN LOWER(name) LIKE '%山姆%' OR LOWER(name) LIKE '%sam''s%' OR LOWER(name) LIKE '%samsclub%'
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) IN ('samsclub.cn', 'www.samsclub.cn', 'samsclub.com', 'www.samsclub.com')
      OR SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(REPLACE(REPLACE(LOWER(TRIM(COALESCE(link, ''))), 'https://', ''), 'http://', ''), '/', 1), '?', 1), ':', 1) LIKE '%.samsclub.%'
      THEN 'preset:platform/samsclub'
    WHEN LOWER(name) LIKE '%线下%' OR LOWER(name) LIKE '%实体%' OR LOWER(name) LIKE '%门店%' THEN 'preset:platform/offline-store'
    WHEN LOWER(name) LIKE '%海淘%' OR LOWER(name) LIKE '%代购%' OR LOWER(name) LIKE '%跨境%' THEN 'preset:platform/overseas'
    WHEN LOWER(name) LIKE '%官网%' OR LOWER(name) LIKE '%官方%' THEN 'preset:platform/official-store'
    ELSE icon
END
WHERE icon IS NULL OR TRIM(icon) = '';
