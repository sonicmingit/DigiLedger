import { buildOssUrl } from '@/utils/storage'

export type DictIconKind = 'brand' | 'platform' | 'membership' | 'use-platform' | 'quick-login'

export interface DictIconPreset {
  /** 落库与接口传输使用的唯一标识，格式 preset:brand/<slug> 或 preset:platform/<slug> */
  key: string
  kind: DictIconKind
  slug: string
  label: string
  /** 官方主色 HEX，用于预览提示与风格规范文档对照 */
  brandColor: string
  /** 匹配与搜索关键词（含中英文名称、常用别名、常见域名片段） */
  keywords: string[]
  /** 打包后的静态 SVG 资源地址 */
  src: string
}

interface PresetSeed {
  slug: string
  label: string
  brandColor: string
  keywords: string[]
}

const BRAND_SVG_MODULES = import.meta.glob<string>('@/assets/dict-icons/brands/*.{svg,png}', {
  eager: true,
  import: 'default',
})

const PLATFORM_SVG_MODULES = import.meta.glob<string>('@/assets/dict-icons/platforms/*.{svg,png}', {
  eager: true,
  import: 'default',
})

const MEMBERSHIP_ICON_MODULES = import.meta.glob<string>('@/assets/dict-icons/memberships/*.{svg,png}', {
  eager: true,
  import: 'default',
})

const USE_PLATFORM_ICON_MODULES = import.meta.glob<string>('@/assets/dict-icons/use-platforms/*.svg', {
  eager: true,
  import: 'default',
})

const QUICK_LOGIN_ICON_MODULES = import.meta.glob<string>('@/assets/dict-icons/quick-logins/*.svg', {
  eager: true,
  import: 'default',
})

const extractSlug = (filePath: string) => {
  const filename = filePath.split('/').pop() || ''
  return filename.replace(/\.(svg|png)$/i, '')
}

const buildSvgMap = (modules: Record<string, string>) => {
  const map: Record<string, string> = {}
  for (const [filePath, src] of Object.entries(modules)) {
    map[extractSlug(filePath)] = src
  }
  return map
}

const BRAND_SVG_MAP = buildSvgMap(BRAND_SVG_MODULES)
const PLATFORM_SVG_MAP = buildSvgMap(PLATFORM_SVG_MODULES)
const MEMBERSHIP_SVG_MAP = buildSvgMap(MEMBERSHIP_ICON_MODULES)
const USE_PLATFORM_SVG_MAP = buildSvgMap(USE_PLATFORM_ICON_MODULES)
const QUICK_LOGIN_SVG_MAP = buildSvgMap(QUICK_LOGIN_ICON_MODULES)

const BRAND_SEEDS: PresetSeed[] = [
  { slug: 'apple', label: 'Apple 苹果', brandColor: '#111111', keywords: ['apple', '苹果', 'mac', 'iphone', 'ipad'] },
  { slug: 'sony', label: 'Sony 索尼', brandColor: '#111111', keywords: ['sony', '索尼', '大法', 'alpha'] },
  { slug: 'canon', label: 'Canon 佳能', brandColor: '#BC0024', keywords: ['canon', '佳能', 'eos'] },
  { slug: 'nikon', label: 'Nikon 尼康', brandColor: '#FFE600', keywords: ['nikon', '尼康', 'nikkor'] },
  { slug: 'fujifilm', label: 'Fujifilm 富士', brandColor: '#009B4D', keywords: ['fujifilm', 'fuji', '富士'] },
  { slug: 'dji', label: 'DJI 大疆', brandColor: '#111111', keywords: ['dji', '大疆', '大疆创新'] },
  { slug: 'xiaomi', label: 'Xiaomi 小米', brandColor: '#FF6900', keywords: ['xiaomi', 'mi', '小米', '米家', 'redmi', '红米'] },
  { slug: 'huawei', label: 'Huawei 华为', brandColor: '#CF0A2C', keywords: ['huawei', '华为'] },
  { slug: 'honor', label: 'HONOR 荣耀', brandColor: '#00A9E0', keywords: ['honor', '荣耀'] },
  { slug: 'samsung', label: 'Samsung 三星', brandColor: '#1428A0', keywords: ['samsung', '三星', 'galaxy'] },
  { slug: 'sigma', label: 'Sigma 适马', brandColor: '#111111', keywords: ['sigma', '适马'] },
  { slug: 'tamron', label: 'Tamron 腾龙', brandColor: '#C6A253', keywords: ['tamron', '腾龙'] },
  { slug: 'leica', label: 'Leica 徕卡', brandColor: '#E20612', keywords: ['leica', '徕卡'] },
  { slug: 'bambulab', label: 'Bambu Lab 拓竹', brandColor: '#00AE42', keywords: ['bambu lab', 'bambulab', '拓竹', '拓竹科技'] },
  { slug: 'logitech', label: 'Logitech 罗技', brandColor: '#00B8FC', keywords: ['logitech', 'logi', '罗技'] },
  { slug: 'anker', label: 'Anker 安克', brandColor: '#00A7E1', keywords: ['anker', '安克', '安克创新'] },
  { slug: 'nintendo', label: 'Nintendo 任天堂', brandColor: '#E60012', keywords: ['nintendo', '任天堂', 'switch'] },
  { slug: 'lenovo', label: 'Lenovo 联想', brandColor: '#E2231A', keywords: ['lenovo', '联想', 'thinkpad'] },
  { slug: 'asus', label: 'ASUS 华硕', brandColor: '#00539B', keywords: ['asus', '华硕', 'rog', '玩家国度'] },
  { slug: 'dell', label: 'Dell 戴尔', brandColor: '#007DB8', keywords: ['dell', '戴尔', 'alienware'] },
  { slug: 'hp', label: 'HP 惠普', brandColor: '#0096D6', keywords: ['hp', '惠普'] },
  { slug: 'microsoft', label: 'Microsoft 微软', brandColor: '#00A4EF', keywords: ['microsoft', '微软', 'surface', 'xbox'] },
  { slug: 'google', label: 'Google 谷歌', brandColor: '#4285F4', keywords: ['google', '谷歌', 'pixel'] },
  { slug: 'bose', label: 'Bose 博士', brandColor: '#111111', keywords: ['bose', '博士'] },
  { slug: 'sennheiser', label: 'Sennheiser 森海塞尔', brandColor: '#0093D0', keywords: ['sennheiser', '森海塞尔'] },
  { slug: 'marshall', label: 'Marshall 马歇尔', brandColor: '#111111', keywords: ['marshall', '马歇尔'] },
  { slug: 'audiotechnica', label: 'Audio-Technica 铁三角', brandColor: '#C8102E', keywords: ['audio-technica', 'audiotechnica', '铁三角'] },
  { slug: 'gopro', label: 'GoPro', brandColor: '#009FDF', keywords: ['gopro', '狗牌'] },
  { slug: 'insta360', label: 'Insta360 影石', brandColor: '#FFD100', keywords: ['insta360', '影石'] },
  { slug: 'synology', label: 'Synology 群晖', brandColor: '#111111', keywords: ['synology', '群晖'] },
  { slug: 'sandisk', label: 'SanDisk 闪迪', brandColor: '#E2231A', keywords: ['sandisk', '闪迪'] },
  { slug: 'wd', label: 'Western Digital 西数', brandColor: '#0067B8', keywords: ['wd', 'western digital', '西数', '西部数据'] },
  { slug: 'ugreen', label: 'UGREEN 绿联', brandColor: '#00C853', keywords: ['ugreen', '绿联'] },
  { slug: 'baseus', label: 'Baseus 倍思', brandColor: '#FFD100', keywords: ['baseus', '倍思'] },
  { slug: 'dyson', label: 'Dyson 戴森', brandColor: '#C81E78', keywords: ['dyson', '戴森'] },
  { slug: 'garmin', label: 'Garmin 佳明', brandColor: '#007CC3', keywords: ['garmin', '佳明'] },
  { slug: 'oppo', label: 'OPPO', brandColor: '#046A38', keywords: ['oppo', '欧珀'] },
  { slug: 'vivo', label: 'vivo', brandColor: '#415FFF', keywords: ['vivo', '维沃', 'iqoo'] },
  { slug: 'panasonic', label: 'Panasonic 松下', brandColor: '#0F58A8', keywords: ['panasonic', '松下', 'lumix'] },
  { slug: 'hasselblad', label: 'Hasselblad 哈苏', brandColor: '#FF6A00', keywords: ['hasselblad', '哈苏'] },
  { slug: 'razer', label: 'Razer 雷蛇', brandColor: '#44D62C', keywords: ['razer', '雷蛇'] },
  { slug: 'shokz', label: 'Shokz 韶音', brandColor: '#FF5A00', keywords: ['shokz', '韶音', 'aftershokz'] },
  { slug: 'keychron', label: 'Keychron 渴创', brandColor: '#FF6B00', keywords: ['keychron', '渴创'] },
  { slug: 'godox', label: 'Godox 神牛', brandColor: '#E60012', keywords: ['godox', '神牛'] },
  { slug: 'nokia', label: 'Nokia 诺基亚', brandColor: '#005AFF', keywords: ['nokia', '诺基亚'] },
  { slug: 'motorola', label: 'Motorola 摩托罗拉', brandColor: '#005FBE', keywords: ['motorola', 'moto', '摩托罗拉'] },
  { slug: 'lg', label: 'LG', brandColor: '#A50034', keywords: ['lg'] },
  { slug: 'scishare', label: 'SCISHARE 心想', brandColor: '#171915', keywords: ['scishare', '心想'] },
  { slug: 'flair', label: 'Flair / Wizard', brandColor: '#D62828', keywords: ['flair', 'wizard', 'flair espresso'] },
  { slug: 'smartisan', label: 'Smartisan 锤子', brandColor: '#C82027', keywords: ['smartisan', '锤子', '锤子手机', '锤子科技', '坚果'] },
  { slug: 'worx', label: 'WORX 威克士', brandColor: '#FF6600', keywords: ['worx', '威克士'] },
  { slug: 'bosch', label: 'Bosch 博世', brandColor: '#EA0016', keywords: ['bosch', '博世'] },
  { slug: 'hoto', label: 'HOTO 小猴', brandColor: '#111111', keywords: ['hoto', '小猴', '小猴工具'] },
  { slug: 'olympus', label: 'Olympus 奥林巴斯', brandColor: '#08107B', keywords: ['olympus', '奥林巴斯', 'om system'] },
  { slug: 'oneplus', label: 'OnePlus 一加', brandColor: '#EB0029', keywords: ['oneplus', '一加'] },
  { slug: '3w', label: '3W', brandColor: '#F5D000', keywords: ['3w'] },
  { slug: '3m', label: '3M', brandColor: '#FF0000', keywords: ['3m'] },
  { slug: 'lazzi', label: 'Lazzi', brandColor: '#476A8B', keywords: ['lazzi'] },
  { slug: 'tita', label: 'TITA', brandColor: '#FF5A1F', keywords: ['tita'] },
  { slug: 'bialetti', label: 'Bialetti 比乐蒂', brandColor: '#180D08', keywords: ['bialetti', '比乐蒂'] },
  { slug: 'tesla', label: 'Tesla 特斯拉', brandColor: '#CC0000', keywords: ['tesla', 'telsa', '特斯拉'] },
  { slug: 'mazda', label: 'Mazda 马自达', brandColor: '#111111', keywords: ['mazda', '马自达'] },
  { slug: 'haloblk', label: 'HALOBLK 黑洛', brandColor: '#111111', keywords: ['haloblk', '黑洛'] },
  { slug: 'kingston', label: 'Kingston 金士顿', brandColor: '#E2001A', keywords: ['kingston', '金士顿', 'fury'] },
  { slug: 'lexar', label: 'Lexar 雷克沙', brandColor: '#0055A5', keywords: ['lexar', '雷克沙'] },
  { slug: 'seagate', label: 'Seagate 希捷', brandColor: '#231F20', keywords: ['seagate', '希捷'] },
  { slug: 'crucial', label: 'Crucial 英睿达', brandColor: '#0077C8', keywords: ['crucial', '英睿达', '美光', 'micron'] },
  { slug: 'kioxia', label: 'KIOXIA 铠侠', brandColor: '#E60033', keywords: ['kioxia', '铠侠'] },
  { slug: 'zhitai', label: 'ZHITAI 致态', brandColor: '#005BAC', keywords: ['zhitai', '致态', '长江存储', 'ymtc'] },
  { slug: 'corsair', label: 'Corsair 海盗船', brandColor: '#F5D000', keywords: ['corsair', '海盗船', '美商海盗船'] },
  { slug: 'gskill', label: 'G.SKILL 芝奇', brandColor: '#E60012', keywords: ['g.skill', 'gskill', '芝奇'] },
  { slug: 'toshiba', label: 'TOSHIBA 东芝', brandColor: '#FF0000', keywords: ['toshiba', '东芝'] },
  { slug: 'adata', label: 'ADATA 威刚', brandColor: '#0072CE', keywords: ['adata', '威刚', 'xpg'] },
  { slug: 'kingbank', label: 'KingBank 金百达', brandColor: '#D91E2A', keywords: ['kingbank', '金百达'] },
  { slug: 'acer', label: 'Acer 宏碁', brandColor: '#83B81A', keywords: ['acer', '宏碁', '掠夺者', 'predator'] },
  { slug: 'ikbc', label: 'ikbc', brandColor: '#171915', keywords: ['ikbc'] },
  { slug: 'ninebot', label: 'Ninebot 九号', brandColor: '#111111', keywords: ['ninebot', 'segway', '九号', '九号电动', '九号公司'] },
  { slug: 'niu', label: 'NIU 小牛', brandColor: '#DF1B12', keywords: ['niu', '小牛', '小牛电动'] },
  { slug: 'roborock', label: 'Roborock 石头', brandColor: '#E60023', keywords: ['roborock', '石头', '石头科技'] },
  { slug: 'nissan', label: 'Nissan 日产', brandColor: '#111111', keywords: ['nissan', '日产', '东风日产', '尼桑'] },
  { slug: 'cuktech', label: 'CUKTECH 酷态科', brandColor: '#00A0E9', keywords: ['cuktech', '酷态科', '紫米', 'zmi'] },
  { slug: 'rayneo', label: 'RayNeo 雷鸟', brandColor: '#111111', keywords: ['rayneo', 'ffalcon', '雷鸟', '雷鸟创新'] },
  { slug: 'xreal', label: 'XREAL', brandColor: '#111111', keywords: ['xreal', 'nreal'] },
  { slug: 'pico', label: 'PICO', brandColor: '#1664FF', keywords: ['pico'] },
]

const PLATFORM_SEEDS: PresetSeed[] = [
  { slug: 'jd', label: '京东', brandColor: '#E1251B', keywords: ['京东', 'jd', 'jd.com', '京东自营'] },
  { slug: 'taobao', label: '淘宝', brandColor: '#FF5000', keywords: ['淘宝', 'taobao', 'taobao.com', '淘宝海外'] },
  { slug: 'tmall', label: '天猫', brandColor: '#FF0036', keywords: ['天猫', 'tmall', 'tmall.com', '天猫国际'] },
  { slug: 'pinduoduo', label: '拼多多', brandColor: '#E02E24', keywords: ['拼多多', 'pdd', 'pinduoduo'] },
  { slug: 'xianyu', label: '闲鱼', brandColor: '#FFDA00', keywords: ['闲鱼', 'xianyu', 'goofish'] },
  { slug: 'douyin', label: '抖音商城', brandColor: '#111111', keywords: ['抖音', 'douyin', '抖音商城'] },
  { slug: 'xiaohongshu', label: '小红书', brandColor: '#FF2442', keywords: ['小红书', 'xiaohongshu', 'xhs'] },
  { slug: 'dewu', label: '得物', brandColor: '#00C2C2', keywords: ['得物', 'poizon', 'dewu', '毒'] },
  { slug: 'xiaomi-youpin', label: '小米有品', brandColor: '#845F3F', keywords: ['小米有品', '有品', 'xiaomiyoupin'] },
  { slug: 'xiaomi-mall', label: '小米商城', brandColor: '#FF6900', keywords: ['小米商城', '小米', 'mi.com'] },
  { slug: 'apple-store', label: 'Apple 官网', brandColor: '#111111', keywords: ['apple 官网', 'apple store', '苹果官网', 'apple.com'] },
  { slug: 'huawei-vmall', label: '华为商城', brandColor: '#CF0A2C', keywords: ['华为商城', '华为', 'vmall', 'vmall.com'] },
  { slug: 'amazon', label: '亚马逊', brandColor: '#FF9900', keywords: ['亚马逊', 'amazon', 'amazon.cn', 'amazon.com'] },
  { slug: 'bhphoto', label: 'B&H', brandColor: '#B5121B', keywords: ['b&h', 'bhphoto', 'bhphotovideo'] },
  { slug: 'suning', label: '苏宁易购', brandColor: '#FFAA00', keywords: ['苏宁', '苏宁易购', 'suning'] },
  { slug: 'vip', label: '唯品会', brandColor: '#F10180', keywords: ['唯品会', 'vip.com', 'vip'] },
  { slug: 'smzdm', label: '什么值得买', brandColor: '#D9232E', keywords: ['什么值得买', '值得买', 'smzdm'] },
  { slug: 'zhuanzhuan', label: '转转', brandColor: '#FF4D4F', keywords: ['转转', 'zhuanzhuan'] },
  { slug: 'samsclub', label: '山姆会员商店', brandColor: '#0067A0', keywords: ['山姆', "sam's", 'samsclub'] },
  { slug: 'bambulab-store', label: '拓竹商城', brandColor: '#00AE42', keywords: ['拓竹商城', '拓竹', 'bambulab', 'bambulab.cn', 'bambulab.com'] },
  { slug: 'wechat', label: '微信 / 微信小店', brandColor: '#07C160', keywords: ['微信', '微信小店', 'wechat', 'weixin'] },
  { slug: 'alipay', label: '支付宝', brandColor: '#1677FF', keywords: ['支付宝', 'alipay', 'alipay.com'] },
  { slug: 'xiaote', label: '小特商店', brandColor: '#E60023', keywords: ['小特', '小特商店', '小特叔叔', 'xiaote'] },
  { slug: 'aihuishou', label: '爱回收', brandColor: '#FFD600', keywords: ['爱回收', 'aihuishou', 'ahs'] },
  { slug: 'unionpay', label: '云闪付', brandColor: '#E21836', keywords: ['云闪付', '银联', 'unionpay', 'cn.unionpay.com', '95516.com'] },
  { slug: 'forum', label: '论坛 / 社区', brandColor: '#4F46E5', keywords: ['论坛', '社区', '贴吧', 'chiphell', 'v2ex', '酷安'] },
  { slug: 'official-store', label: '品牌官网 / 官方店', brandColor: '#171915', keywords: ['官网', '官方', '官方店', '旗舰店'] },
  { slug: 'offline-store', label: '线下门店 / 实体店', brandColor: '#2563EB', keywords: ['线下', '实体店', '门店', '专卖店'] },
  { slug: 'overseas', label: '海淘 / 跨境', brandColor: '#0EA5E9', keywords: ['海淘', '跨境', '代购', '转运'] },
]

const MEMBERSHIP_SEEDS: PresetSeed[] = [
  { slug: 'chatgpt', label: 'ChatGPT / GPT Plus', brandColor: '#10A37F', keywords: ['gpt', 'chatgpt', 'openai', 'plus'] },
  { slug: 'deepseek', label: 'DeepSeek API', brandColor: '#4D6BFE', keywords: ['deepseek', 'ds', 'api'] },
  { slug: 'claude', label: 'Claude', brandColor: '#C15F3C', keywords: ['claude', 'anthropic'] },
  { slug: 'gemini', label: 'Gemini', brandColor: '#4285F4', keywords: ['gemini', 'google ai'] },
  { slug: 'quicker', label: 'Quicker', brandColor: '#2563EB', keywords: ['quicker'] },
  { slug: 'utools', label: 'uTools', brandColor: '#111315', keywords: ['utools'] },
  { slug: 'pixpin', label: 'PixPin / Snipaste', brandColor: '#0EA5E9', keywords: ['pixpin', 'snipaste', '截图'] },
  { slug: 'listary', label: 'Listary Pro', brandColor: '#6366F1', keywords: ['listary'] },
  { slug: 'yinxiang', label: '印象笔记', brandColor: '#2DBE60', keywords: ['印象笔记', 'evernote'] },
  { slug: 'mubu', label: '幕布', brandColor: '#6366F1', keywords: ['幕布', 'mubu'] },
  { slug: 'getnote', label: '得到大脑 / GET笔记', brandColor: '#F59E0B', keywords: ['得到', 'get笔记', '得到大脑'] },
  { slug: 'jd-plus', label: '京东 Plus', brandColor: '#E1251B', keywords: ['京东plus', '京东', 'jd plus'] },
  { slug: '88vip', label: '淘宝 88VIP', brandColor: '#171717', keywords: ['88vip', '淘宝88', '淘宝'] },
  { slug: 'qq-music', label: 'QQ 音乐', brandColor: '#14A850', keywords: ['qq音乐', 'qqmusic'] },
  { slug: 'netease-music', label: '网易云音乐', brandColor: '#E60026', keywords: ['网易云', '云音乐', 'music'] },
  { slug: 'iqiyi', label: '爱奇艺', brandColor: '#00BE06', keywords: ['爱奇艺', 'iqiyi'] },
  { slug: 'tencent-video', label: '腾讯视频', brandColor: '#20A8FF', keywords: ['腾讯视频', 'tencent video'] },
  { slug: 'emby', label: 'EMBY / 音流', brandColor: '#52B54B', keywords: ['emby', '音流', 'plex'] },
  { slug: 'mtphoto', label: 'MT Photos', brandColor: '#06B6D4', keywords: ['mtphoto', 'mt photos', '相册'] },
  { slug: 'tasker', label: 'Tasker / 自动化', brandColor: '#F97316', keywords: ['tasker', '自动化', 'habridge'] },
  { slug: 'stash', label: 'Stash / 网络', brandColor: '#7C3AED', keywords: ['stash', 'surge', 'clash', '网络'] },
  { slug: 'muhan', label: '一个木函', brandColor: '#34D399', keywords: ['一个木函', '木函'] },
  { slug: 'hcfy', label: '划词翻译', brandColor: '#111111', keywords: ['划词翻译', 'hcfy'] },
  { slug: 'jiakechuang-adb', label: '甲壳虫ADB', brandColor: '#10B981', keywords: ['甲壳虫', 'adb'] },
  { slug: 'sence', label: 'Scene / Sence', brandColor: '#3B82F6', keywords: ['sence', 'scene', 'omarea'] },
  { slug: 'purewriter', label: '纯纯写作', brandColor: '#334155', keywords: ['纯纯写作', 'purewriter'] },
  { slug: 'icebox', label: '冰箱 IceBox', brandColor: '#2563EB', keywords: ['冰箱', 'icebox'] },
  { slug: 'appops', label: '存储重定向 / App Ops', brandColor: '#2563EB', keywords: ['存储重定向', 'app ops', 'appops'] },
  { slug: 'nfc-emulator', label: 'NFC卡模拟器', brandColor: '#3B82F6', keywords: ['nfc', '卡模拟'] },
  { slug: 'femind', label: 'Femind', brandColor: '#14B8A6', keywords: ['femind', '思维导图'] },
  { slug: 'thanox', label: 'Thanox Pro', brandColor: '#2563EB', keywords: ['thanox'] },
  { slug: 'qingqidong', label: '轻启动', brandColor: '#94A3B8', keywords: ['轻启动'] },
  { slug: 'stardock-groupy', label: 'Stardock Groupy', brandColor: '#0284C7', keywords: ['groupy', 'stardock'] },
  { slug: 'stardock-fences', label: 'Stardock Fences', brandColor: '#0284C7', keywords: ['fences', 'stardock'] },
  { slug: 'brevent', label: '黑域 Brevent', brandColor: '#1F2937', keywords: ['黑域', 'brevent'] },
  { slug: 'join', label: 'Join', brandColor: '#F59E0B', keywords: ['join', 'joaoapps'] },
  { slug: 'yibenriji', label: '一本日记', brandColor: '#93C5FD', keywords: ['一本日记', '日记'] },
  { slug: 'rizi', label: '日子 / 倒数日', brandColor: '#334155', keywords: ['日子', '倒数日'] },
  { slug: 'notifybuddy', label: 'NotifyBuddy', brandColor: '#A855F7', keywords: ['notifybuddy'] },
  { slug: 'journal', label: 'Journal / Day One', brandColor: '#38BDF8', keywords: ['journal', 'day one'] },
  { slug: 'liuzhou-file', label: '流舟文件', brandColor: '#38BDF8', keywords: ['流舟文件', '流舟'] },
  { slug: 'aiwanji', label: '爱玩机工具箱', brandColor: '#1D4ED8', keywords: ['爱玩机'] },
  { slug: 'eleme', label: '饿了么', brandColor: '#FF6A00', keywords: ['饿了么', '闪购'] },
  { slug: 'mgtv', label: '芒果 TV', brandColor: '#FF6A00', keywords: ['芒果', 'mgtv'] },
  { slug: 'pptv', label: 'PPTV / PP视频', brandColor: '#0EA5E9', keywords: ['pptv', 'pp视频'] },
  { slug: 'fandeng', label: '樊登 / 帆书', brandColor: '#F59E0B', keywords: ['樊登', '帆书'] },
  { slug: 'tencent-docs', label: '腾讯文档', brandColor: '#2563EB', keywords: ['腾讯文档'] },
  { slug: 'bilibili', label: 'B站大会员', brandColor: '#FB7299', keywords: ['bilibili', 'b站', '哔哩', '大会员', '超级大会员'] },
  { slug: 'xterminal', label: 'Xterminal', brandColor: '#1E1E2E', keywords: ['xterminal', 'terminal', 'ssh', '终端'] },
  { slug: 'mi-fitness', label: '小米运动', brandColor: '#FF6900', keywords: ['小米运动', 'mi fitness', 'zepp life', 'zepp'] },
  { slug: 'core-watch-face', label: 'Core Watch Face', brandColor: '#6366F1', keywords: ['core watch face', '表盘', 'watch face'] },
  { slug: 'hitman-sniper', label: 'Hitman Sniper', brandColor: '#E53935', keywords: ['hitman sniper', '杀手', '狙击', '极致狙击'] },
  { slug: 'flow-desktop', label: 'Flow Desktop Premium', brandColor: '#3B82F6', keywords: ['flow desktop', 'flow'] },
  { slug: 'fluid-pro', label: 'Fluid Pro', brandColor: '#06B6D4', keywords: ['fluid pro', 'fluid', '流体'] },
  { slug: 'lifetime-pro', label: 'Lifetime Pro', brandColor: '#10A37F', keywords: ['lifetime pro', '终身专业版'] },
  { slug: 'dler', label: 'Dler / oixCloud', brandColor: '#111111', keywords: ['dler', 'oixcloud', '机场'] },
  { slug: 'shenyi-assistant', label: '神医助手', brandColor: '#EF4444', keywords: ['神医助手', '神医'] },
  { slug: 'storage-organizer', label: '存储空间整理', brandColor: '#F59E0B', keywords: ['存储空间整理', '存储', '空间整理'] },
  { slug: 'gilisoft-ramdisk', label: 'Gilisoft RAMDisk', brandColor: '#0284C7', keywords: ['gilisoft', 'ramdisk', '内存虚拟磁盘', 'ram disk'] },
  { slug: 'opstools', label: 'OPSTools', brandColor: '#1D4ED8', keywords: ['opstools', 'ops'] },
  { slug: 'unknown-game', label: 'Google Play 游戏', brandColor: '#22C55E', keywords: ['google play 游戏', 'google play game'] },
]

export const BRAND_ICON_PRESETS: DictIconPreset[] = BRAND_SEEDS
  .filter((seed) => Boolean(BRAND_SVG_MAP[seed.slug]))
  .map((seed) => ({
    key: `preset:brand/${seed.slug}`,
    kind: 'brand',
    slug: seed.slug,
    label: seed.label,
    brandColor: seed.brandColor,
    keywords: seed.keywords,
    src: BRAND_SVG_MAP[seed.slug],
  }))

export const PLATFORM_ICON_PRESETS: DictIconPreset[] = PLATFORM_SEEDS
  .filter((seed) => Boolean(PLATFORM_SVG_MAP[seed.slug]))
  .map((seed) => ({
    key: `preset:platform/${seed.slug}`,
    kind: 'platform',
    slug: seed.slug,
    label: seed.label,
    brandColor: seed.brandColor,
    keywords: seed.keywords,
    src: PLATFORM_SVG_MAP[seed.slug],
  }))

export const MEMBERSHIP_ICON_PRESETS: DictIconPreset[] = MEMBERSHIP_SEEDS
  .filter((seed) => Boolean(MEMBERSHIP_SVG_MAP[seed.slug]))
  .map((seed) => ({
    key: `preset:membership/${seed.slug}`,
    kind: 'membership',
    slug: seed.slug,
    label: seed.label,
    brandColor: seed.brandColor,
    keywords: seed.keywords,
    src: MEMBERSHIP_SVG_MAP[seed.slug],
  }))

const USE_PLATFORM_SEEDS: PresetSeed[] = [
  { slug: 'all', label: '全平台', brandColor: '#171915', keywords: ['全平台', '跨平台', '多端', 'all'] },
  { slug: 'windows', label: 'Windows', brandColor: '#0078D4', keywords: ['windows', 'win', 'pc'] },
  { slug: 'macos', label: 'macOS', brandColor: '#111111', keywords: ['mac', 'macos', 'osx', '苹果电脑'] },
  { slug: 'linux', label: 'Linux', brandColor: '#FCC624', keywords: ['linux', 'ubuntu', 'debian', 'centos'] },
  { slug: 'android', label: 'Android', brandColor: '#3DDC84', keywords: ['android', '安卓'] },
  { slug: 'ios', label: 'iOS', brandColor: '#111111', keywords: ['ios', 'iphone', 'ipad', 'ipados'] },
  { slug: 'harmonyos', label: '鸿蒙', brandColor: '#000000', keywords: ['鸿蒙', 'harmony', 'harmonyos'] },
  { slug: 'web', label: 'Web', brandColor: '#2563EB', keywords: ['web', '网页', '浏览器', 'saas'] },
  { slug: 'server', label: '服务', brandColor: '#7C3AED', keywords: ['服务', 'server', 'docker', 'nas', 'api'] },
  { slug: 'google-play', label: 'Google Play', brandColor: '#34A853', keywords: ['google play', 'googleplay', 'play store', '谷歌商店'] },
]

export const USE_PLATFORM_ICON_PRESETS: DictIconPreset[] = USE_PLATFORM_SEEDS
  .filter((seed) => Boolean(USE_PLATFORM_SVG_MAP[seed.slug]))
  .map((seed) => ({
    key: `preset:use-platform/${seed.slug}`,
    kind: 'use-platform',
    slug: seed.slug,
    label: seed.label,
    brandColor: seed.brandColor,
    keywords: seed.keywords,
    src: USE_PLATFORM_SVG_MAP[seed.slug],
  }))

const QUICK_LOGIN_SEEDS: PresetSeed[] = [
  { slug: 'wechat', label: '微信', brandColor: '#07C160', keywords: ['微信', 'wechat', 'weixin'] },
  { slug: 'alipay', label: '支付宝', brandColor: '#1677FF', keywords: ['支付宝', 'alipay'] },
  { slug: 'google', label: 'Google', brandColor: '#4285F4', keywords: ['google', '谷歌'] },
  { slug: 'github', label: 'GitHub', brandColor: '#171915', keywords: ['github', 'git'] },
  { slug: 'telegram', label: 'Telegram', brandColor: '#26A5E4', keywords: ['telegram', 'tg', '电报'] },
  { slug: 'other', label: '其他', brandColor: '#6B7280', keywords: ['other', '其他'] },
]

export const QUICK_LOGIN_ICON_PRESETS: DictIconPreset[] = QUICK_LOGIN_SEEDS
  .filter((seed) => Boolean(QUICK_LOGIN_SVG_MAP[seed.slug]))
  .map((seed) => ({
    key: `preset:quick-login/${seed.slug}`,
    kind: 'quick-login',
    slug: seed.slug,
    label: seed.label,
    brandColor: seed.brandColor,
    keywords: seed.keywords,
    src: QUICK_LOGIN_SVG_MAP[seed.slug],
  }))

const PRESET_LOOKUP = new Map<string, DictIconPreset>(
  [
    ...BRAND_ICON_PRESETS,
    ...PLATFORM_ICON_PRESETS,
    ...MEMBERSHIP_ICON_PRESETS,
    ...USE_PLATFORM_ICON_PRESETS,
    ...QUICK_LOGIN_ICON_PRESETS,
  ].map((preset) => [preset.key, preset]),
)

export const isPresetIcon = (icon?: string | null): boolean =>
  Boolean(icon && icon.trim().toLowerCase().startsWith('preset:'))

export const getDictIconPresets = (kind: DictIconKind): DictIconPreset[] => {
  if (kind === 'brand') return BRAND_ICON_PRESETS
  if (kind === 'platform') return PLATFORM_ICON_PRESETS
  if (kind === 'use-platform') return USE_PLATFORM_ICON_PRESETS
  if (kind === 'quick-login') return QUICK_LOGIN_ICON_PRESETS
  return MEMBERSHIP_ICON_PRESETS
}

export const findDictIconPreset = (icon?: string | null): DictIconPreset | undefined => {
  if (!icon) return undefined
  return PRESET_LOOKUP.get(icon.trim().toLowerCase())
}

/** 将 preset 标识或自定义 OSS 路径统一解析为浏览器可直接展示的图片 URL。 */
export const resolveDictIconUrl = (icon?: string | null): string => {
  if (!icon) return ''
  const trimmed = icon.trim()
  if (!trimmed) return ''
  if (isPresetIcon(trimmed)) {
    return findDictIconPreset(trimmed)?.src || ''
  }
  if (trimmed.startsWith('/oss/')) {
    return trimmed
  }
  return buildOssUrl(trimmed)
}

const escapeRegExp = (value: string) => value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

const normalizeExtraCandidate = (kind: DictIconKind, extra?: string | null): string => {
  const raw = (extra || '').trim()
  if (!raw) return ''
  if (kind === 'platform' && /^https?:\/\//i.test(raw)) {
    try {
      return new URL(raw).hostname.toLowerCase()
    } catch {
      return ''
    }
  }
  return raw.toLowerCase()
}

const matchesKeyword = (candidate: string, keyword: string): number => {
  const kw = keyword.toLowerCase()
  if (!kw) return 0
  if (candidate === kw) return 1000 + kw.length
  const isAscii = /^[a-z0-9.&'-]+$/.test(kw)
  if (isAscii) {
    // 域名关键词匹配主机名后缀（如 jd.com / www.jd.com / 2.taobao.com）
    if (kw.includes('.')) {
      if (candidate === kw || candidate.endsWith(`.${kw}`)) return 800 + kw.length
      return 0
    }
    // 短英文关键词（如 mi/hp/wd/jd/pdd/rog）仅允许独立词边界匹配，避免 Microsoft 误中 mi
    const boundary = new RegExp(`(^|[^a-z0-9])${escapeRegExp(kw)}($|[^a-z0-9])`)
    if (boundary.test(candidate)) return 500 + kw.length
    if (kw.length >= 4 && candidate.includes(kw)) return 200 + kw.length
    return 0
  }
  if (kw.length >= 2 && candidate.includes(kw)) {
    return 400 + kw.length
  }
  return 0
}

/** 根据名称、别名或链接，智能推荐最匹配的内置图标。 */
export const suggestDictIconPreset = (
  kind: DictIconKind,
  name?: string | null,
  extra?: string | null,
): DictIconPreset | undefined => {
  const nameCandidate = (name || '').trim().toLowerCase()
  const extraCandidate = normalizeExtraCandidate(kind, extra)
  if (!nameCandidate && !extraCandidate) return undefined

  const presets = getDictIconPresets(kind)
  let bestPreset: DictIconPreset | undefined
  let bestScore = 0

  for (const preset of presets) {
    let presetBest = 0
    for (const kw of preset.keywords) {
      if (nameCandidate) {
        const nameScore = matchesKeyword(nameCandidate, kw)
        if (nameScore > 0) presetBest = Math.max(presetBest, nameScore + 100)
      }
      if (extraCandidate) {
        const extraScore = matchesKeyword(extraCandidate, kw)
        if (extraScore > 0) presetBest = Math.max(presetBest, extraScore)
      }
    }
    if (presetBest > bestScore) {
      bestScore = presetBest
      bestPreset = preset
    }
  }

  return bestPreset
}
