import { resolveMediaUrl } from "@/services/media";

export type MembershipIconPreset = {
  key: string;
  label: string;
  glyph: string;
  bg: string;
  fg: string;
};

export const MEMBERSHIP_ICON_PRESETS: MembershipIconPreset[] = [
  { key: "preset:membership/chatgpt", label: "GPT", glyph: "G", bg: "#10A37F", fg: "#FFFFFF" },
  { key: "preset:membership/deepseek", label: "DeepSeek", glyph: "DS", bg: "#4D6BFE", fg: "#FFFFFF" },
  { key: "preset:membership/claude", label: "Claude", glyph: "C", bg: "#C15F3C", fg: "#FFFFFF" },
  { key: "preset:membership/quicker", label: "Quicker", glyph: "Q", bg: "#2563EB", fg: "#FFFFFF" },
  { key: "preset:membership/utools", label: "uTools", glyph: "uT", bg: "#0F100E", fg: "#FFFFFF" },
  { key: "preset:membership/yinxiang", label: "印象笔记", glyph: "印", bg: "#2DBE60", fg: "#FFFFFF" },
  { key: "preset:membership/mubu", label: "幕布", glyph: "幕", bg: "#6366F1", fg: "#FFFFFF" },
  { key: "preset:membership/getnote", label: "得到大脑", glyph: "得", bg: "#F59E0B", fg: "#FFFFFF" },
  { key: "preset:membership/jd-plus", label: "京东Plus", glyph: "京", bg: "#E1251B", fg: "#FFFFFF" },
  { key: "preset:membership/88vip", label: "88VIP", glyph: "88", bg: "#FF5000", fg: "#FFFFFF" },
  { key: "preset:membership/qq-music", label: "QQ音乐", glyph: "Q音", bg: "#22C55E", fg: "#FFFFFF" },
  { key: "preset:membership/netease-music", label: "网易云", glyph: "云", bg: "#E60026", fg: "#FFFFFF" },
  { key: "preset:membership/iqiyi", label: "爱奇艺", glyph: "爱", bg: "#00BE06", fg: "#FFFFFF" },
  { key: "preset:membership/tencent-video", label: "腾讯视频", glyph: "腾", bg: "#FF7D00", fg: "#FFFFFF" },
  { key: "preset:membership/emby", label: "EMBY", glyph: "E", bg: "#52B54B", fg: "#FFFFFF" },
  { key: "preset:membership/mtphoto", label: "MT Photos", glyph: "MT", bg: "#06B6D4", fg: "#FFFFFF" },
  { key: "preset:membership/tasker", label: "Tasker", glyph: "T", bg: "#F97316", fg: "#FFFFFF" },
  { key: "preset:membership/stash", label: "Stash", glyph: "S", bg: "#8B5CF6", fg: "#FFFFFF" },
];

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
