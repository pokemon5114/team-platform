/**
 * 轻量 Markdown 渲染器,仅支持标题、有序/无序列表、加粗与行内代码。
 * 先转义 HTML 再生成标签,避免大模型输出中的 HTML 被直接执行。
 */
const escapeHtml = text => text
  .replace(/&/g, '&amp;')
  .replace(/</g, '&lt;')
  .replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;')
  .replace(/'/g, '&#39;')

const inline = text => text
  .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
  .replace(/`([^`]+)`/g, '<code>$1</code>')

export function renderMarkdown(source) {
  if (!source) return ''
  const lines = escapeHtml(source).replace(/\r\n/g, '\n').split('\n')
  const html = []
  let list = null

  const closeList = () => {
    if (list) {
      html.push(`</${list}>`)
      list = null
    }
  }

  for (const raw of lines) {
    const line = raw.trim()
    if (!line) {
      closeList()
      continue
    }
    const heading = line.match(/^(#{1,4})\s+(.+)$/)
    if (heading) {
      closeList()
      html.push(`<h4>${inline(heading[2])}</h4>`)
      continue
    }
    const ordered = line.match(/^\d+[.、)]\s+(.+)$/)
    if (ordered) {
      if (list !== 'ol') {
        closeList()
        html.push('<ol>')
        list = 'ol'
      }
      html.push(`<li>${inline(ordered[1])}</li>`)
      continue
    }
    const unordered = line.match(/^[-*•]\s+(.+)$/)
    if (unordered) {
      if (list !== 'ul') {
        closeList()
        html.push('<ul>')
        list = 'ul'
      }
      html.push(`<li>${inline(unordered[1])}</li>`)
      continue
    }
    closeList()
    html.push(`<p>${inline(line)}</p>`)
  }
  closeList()
  return html.join('')
}
