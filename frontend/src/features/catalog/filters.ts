export const DURATION_LABEL = {
  UNDER_1H: 'کمتر از ۱ ساعت',
  FROM_1H_TO_3H: '۱ تا ۳ ساعت',
  FROM_3H_TO_10H: '۳ تا ۱۰ ساعت',
  OVER_10H: 'بیش از ۱۰ ساعت',
}

export type Category = { name: string; categories: string[] }

/** One select offers both whole groups and single subcategories, so its value says which it is. */
export function categoryValue(params: URLSearchParams) {
  const category = params.get('category')
  const group = params.get('group')
  return category ? `category:${category}` : group ? `group:${group}` : ''
}

export function searchParams(form: FormData) {
  const next = new URLSearchParams()
  form.forEach((value, key) => {
    const text = String(value)
    if (!text) return
    if (key !== 'topic') return next.append(key, text)
    const at = text.indexOf(':')
    next.set(text.slice(0, at), text.slice(at + 1))
  })
  return next
}
