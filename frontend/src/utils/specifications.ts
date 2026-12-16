import type { AssetSpecItem } from '@/types'

const KEY_VALUE_RE = /^([^：:\r\n]{1,28})\s*[：:]\s*(.+)$/
const PROTOCOL_OR_NUM_RE = /^(?:https?|ftp|\d+(?:\.\d+)?)$/i

export const SPEC_PRESET_LABELS = [
  '外观颜色',
  '机身材质',
  '屏幕规格',
  '核心芯片',
  '内存与存储',
  '电池与续航',
  '网络版本',
  '接口与扩展'
]

/** 将单条文本按规则拆成 { label, value }，兼容无冒号的旧版条目。 */
export function parseSpecLine(raw: string): AssetSpecItem | null {
  const cleaned = raw.trim().replace(/^(?:[-*•]\s+)/, '').trim()
  if (!cleaned) return null
  const match = KEY_VALUE_RE.exec(cleaned)
  if (match) {
    const label = match[1].trim()
    const value = match[2].trim()
    if (!value.startsWith('//') && !PROTOCOL_OR_NUM_RE.test(label)) {
      return { label, value }
    }
  }
  return { label: '', value: cleaned }
}

/** 优先使用后端返回的 specItems；否则前端解析 specifications 文本，完整保留历史内容。 */
export function parseSpecItems(specifications?: string | null, specItems?: AssetSpecItem[] | null): AssetSpecItem[] {
  if (Array.isArray(specItems) && specItems.length > 0) {
    return specItems
      .filter(item => item && typeof item.value === 'string' && item.value.trim().length > 0)
      .map(item => ({ label: (item.label || '').trim(), value: item.value.trim() }))
  }
  if (!specifications || !specifications.trim()) return []
  return specifications
    .split(/\r?\n/)
    .map(parseSpecLine)
    .filter((item): item is AssetSpecItem => item !== null)
}

/** 将结构化规格列表格式化为规范多行「参数名：参数值」文本。 */
export function formatSpecItems(items: AssetSpecItem[]): string {
  return items
    .map(item => {
      const label = (item.label || '').replace(/[\r\n]+/g, ' ').trim()
      const value = (item.value || '').replace(/[\r\n]+/g, ' ').trim()
      if (!value) return ''
      return label ? `${label}：${value}` : value
    })
    .filter(Boolean)
    .join('\n')
}

/** 判断是否为历史单段长文本规格（无结构化键名，或单行含多个分号），用于编辑器提示一键拆分。 */
export function isLegacyUnstructuredSpecs(items: AssetSpecItem[]): boolean {
  if (!items.length) return false
  return items.length === 1 && !items[0].label && /[；;]/.test(items[0].value)
}

/** 将历史分号/换行拼接的段落文本智能拆分为多条参数项，内容零丢失。 */
export function splitLegacySpecifications(raw: string): AssetSpecItem[] {
  if (!raw || !raw.trim()) return []
  const chunks = raw
    .split(/\r?\n|[；;]+/)
    .map(part => part.trim())
    .filter(Boolean)
  return chunks
    .map(parseSpecLine)
    .filter((item): item is AssetSpecItem => item !== null)
}
