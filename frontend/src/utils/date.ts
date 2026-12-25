export type DurationUnit = 'DAY' | 'MONTH' | 'YEAR'

/** 将本地 Date 格式化为 YYYY-MM-DD（避免 UTC 偏移导致 00:00–07:59 日期慢一天） */
export function formatLocalDate(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

/** 返回当前本地时区的 YYYY-MM-DD */
export function todayLocalIso(): string {
  return formatLocalDate(new Date())
}

/** 对本地 YYYY-MM-DD 增减天数 */
export function addDaysLocal(iso: string, days: number): string {
  const d = new Date(`${iso}T00:00:00`)
  if (Number.isNaN(d.getTime())) return iso
  d.setDate(d.getDate() + days)
  return formatLocalDate(d)
}

/** 按含端日规则推算周期最后有效日（自动处理月末与闰年，避免溢出） */
export function calcExpireByDuration(
  startIso: string | null | undefined,
  count: number,
  unit: DurationUnit,
): string | null {
  if (!startIso || !count || count < 1) return null
  const d = new Date(`${startIso}T00:00:00`)
  if (Number.isNaN(d.getTime())) return null
  if (unit === 'DAY') {
    d.setDate(d.getDate() + count - 1)
  } else if (unit === 'MONTH') {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setMonth(d.getMonth() + count)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  } else {
    const targetDay = d.getDate()
    d.setDate(1)
    d.setFullYear(d.getFullYear() + count)
    const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()
    d.setDate(Math.min(targetDay, lastDay) - 1)
  }
  return formatLocalDate(d)
}
