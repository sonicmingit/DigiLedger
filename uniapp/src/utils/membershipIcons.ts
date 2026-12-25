import { resolveMediaUrl } from "@/services/media";

export type MembershipIconPreset = {
  key: string;
  slug: string;
  label: string;
  src: string;
};

const SEED_LIST: Array<{ slug: string; file: string; label: string }> = [
  { slug: "chatgpt", file: "chatgpt.svg", label: "GPT" },
  { slug: "deepseek", file: "deepseek.svg", label: "DeepSeek" },
  { slug: "claude", file: "claude.svg", label: "Claude" },
  { slug: "gemini", file: "gemini.svg", label: "Gemini" },
  { slug: "quicker", file: "quicker.png", label: "Quicker" },
  { slug: "utools", file: "utools.png", label: "uTools" },
  { slug: "pixpin", file: "pixpin.svg", label: "PixPin" },
  { slug: "listary", file: "listary.png", label: "Listary" },
  { slug: "yinxiang", file: "yinxiang.svg", label: "印象笔记" },
  { slug: "mubu", file: "mubu.png", label: "幕布" },
  { slug: "getnote", file: "getnote.png", label: "得到大脑" },
  { slug: "jd-plus", file: "jd-plus.png", label: "京东Plus" },
  { slug: "88vip", file: "88vip.svg", label: "88VIP" },
  { slug: "qq-music", file: "qq-music.png", label: "QQ音乐" },
  { slug: "netease-music", file: "netease-music.svg", label: "网易云" },
  { slug: "iqiyi", file: "iqiyi.png", label: "爱奇艺" },
  { slug: "tencent-video", file: "tencent-video.svg", label: "腾讯视频" },
  { slug: "emby", file: "emby.svg", label: "EMBY" },
  { slug: "mtphoto", file: "mtphoto.png", label: "MT Photos" },
  { slug: "tasker", file: "tasker.png", label: "Tasker" },
  { slug: "stash", file: "stash.png", label: "Stash" },
  { slug: "muhan", file: "muhan.png", label: "一个木函" },
  { slug: "hcfy", file: "hcfy.png", label: "划词翻译" },
  { slug: "jiakechuang-adb", file: "jiakechuang-adb.png", label: "甲壳虫ADB" },
  { slug: "sence", file: "sence.png", label: "Sence" },
  { slug: "purewriter", file: "purewriter.png", label: "纯纯写作" },
  { slug: "icebox", file: "icebox.png", label: "冰箱" },
  { slug: "appops", file: "appops.png", label: "App Ops" },
  { slug: "nfc-emulator", file: "nfc-emulator.png", label: "NFC卡模拟" },
  { slug: "femind", file: "femind.png", label: "Femind" },
  { slug: "thanox", file: "thanox.png", label: "Thanox" },
  { slug: "qingqidong", file: "qingqidong.png", label: "轻启动" },
  { slug: "stardock-groupy", file: "stardock-groupy.png", label: "Groupy" },
  { slug: "stardock-fences", file: "stardock-fences.png", label: "Fences" },
  { slug: "brevent", file: "brevent.png", label: "黑域" },
  { slug: "join", file: "join.png", label: "Join" },
  { slug: "yibenriji", file: "yibenriji.png", label: "一本日记" },
  { slug: "rizi", file: "rizi.png", label: "日子" },
  { slug: "notifybuddy", file: "notifybuddy.png", label: "NotifyBuddy" },
  { slug: "journal", file: "journal.png", label: "Journal" },
  { slug: "liuzhou-file", file: "liuzhou-file.png", label: "流舟文件" },
  { slug: "aiwanji", file: "aiwanji.png", label: "爱玩机" },
  { slug: "eleme", file: "eleme.png", label: "饿了么" },
  { slug: "mgtv", file: "mgtv.png", label: "芒果TV" },
  { slug: "pptv", file: "pptv.png", label: "PPTV" },
  { slug: "fandeng", file: "fandeng.png", label: "樊登" },
  { slug: "tencent-docs", file: "tencent-docs.png", label: "腾讯文档" },
  { slug: "bilibili", file: "bilibili.svg", label: "B站大会员" },
  { slug: "xterminal", file: "xterminal.svg", label: "Xterminal" },
  { slug: "mi-fitness", file: "mi-fitness.svg", label: "小米运动" },
  { slug: "core-watch-face", file: "core-watch-face.svg", label: "Core表盘" },
  { slug: "hitman-sniper", file: "hitman-sniper.svg", label: "Hitman" },
  { slug: "flow-desktop", file: "flow-desktop.svg", label: "Flow桌面" },
  { slug: "fluid-pro", file: "fluid-pro.svg", label: "Fluid Pro" },
  { slug: "lifetime-pro", file: "lifetime-pro.svg", label: "Lifetime" },
  { slug: "dler", file: "dler.png", label: "Dler" },
  { slug: "shenyi-assistant", file: "shenyi-assistant.svg", label: "神医助手" },
  { slug: "storage-organizer", file: "storage-organizer.svg", label: "存储整理" },
  { slug: "gilisoft-ramdisk", file: "gilisoft-ramdisk.svg", label: "RAMDisk" },
  { slug: "opstools", file: "opstools.svg", label: "OPSTools" },
  { slug: "unknown-game", file: "unknown-game.svg", label: "Play游戏" },
];

export const MEMBERSHIP_ICON_PRESETS: MembershipIconPreset[] = SEED_LIST.map((item) => ({
  key: `preset:membership/${item.slug}`,
  slug: item.slug,
  label: item.label,
  src: `/static/membership-icons/${item.file}`,
}));

const LOOKUP = new Map(MEMBERSHIP_ICON_PRESETS.map((p) => [p.key, p]));

export function findMembershipIconPreset(icon?: string | null) {
  if (!icon) return undefined;
  return LOOKUP.get(icon.trim().toLowerCase());
}

export function isPresetMembershipIcon(icon?: string | null) {
  return Boolean(icon && icon.trim().toLowerCase().startsWith("preset:"));
}

export function resolveMembershipIconImageUrl(icon?: string | null, iconUrl?: string | null) {
  if (iconUrl && !isPresetMembershipIcon(iconUrl)) return resolveMediaUrl(iconUrl);
  if (icon && !isPresetMembershipIcon(icon)) return resolveMediaUrl(icon);
  return "";
}
