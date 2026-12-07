import { computed, ref } from 'vue'

/**
 * 已关闭内容折叠:
 * - 默认只展示进行中的条目,已关闭条目汇总为一条分隔项
 * - 展开后把已关闭条目追加到末尾
 * - 用户主动筛选「已关闭」时不分折叠,直接平铺
 *
 * @param {import('vue').Ref<Array>} source 数据源
 * @param {(item: any) => boolean} isClosed 判断是否已关闭
 * @param {{ forceFlat?: () => boolean, dividerKey?: string, dividerId?: string, countLabel?: string }} options
 */
export function useClosedFold(source, isClosed, options = {}) {
  const expanded = ref(false)
  const dividerKey = options.dividerKey || 'divider'
  const dividerId = options.dividerId || '__closed__'

  const items = computed(() => {
    // 主动筛选已关闭时,直接平铺展示
    if (options.forceFlat && options.forceFlat()) {
      return source.value
    }
    const active = []
    const closed = []
    for (const item of source.value) {
      if (isClosed(item)) {
        closed.push(item)
      } else {
        active.push(item)
      }
    }
    const result = [...active]
    if (closed.length) {
      result.push({ [dividerKey]: true, id: dividerId, count: closed.length })
      if (expanded.value) {
        result.push(...closed)
      }
    }
    return result
  })

  return { expanded, items }
}
