import { marked } from 'marked'
import DOMPurify from 'dompurify'

marked.setOptions({
  gfm: true,
  breaks: true
})

/** 安全渲染备注 Markdown，同时兼容旧版纯文本换行；自动过滤潜在 XSS 并强化外链安全属性。 */
export function renderSafeMarkdown(source?: string | null): string {
  const text = (source || '').trim()
  if (!text) return ''
  const rawHtml = marked.parse(text, { async: false }) as string
  const sanitized = DOMPurify.sanitize(rawHtml, {
    USE_PROFILES: { html: true },
    ADD_ATTR: ['target', 'rel']
  })
  // 为渲染后的外部链接补齐安全新窗口属性
  return sanitized.replace(/<a\s+(?![^>]*\btarget=)/gi, '<a target="_blank" rel="noopener noreferrer" ')
}
