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

/** The same loose matching the server does: Arabic yeh and kaf are Persian ones, case does not matter. */
export function normalize(text: string) {
  return text.replaceAll('\u064A', '\u06CC').replaceAll('\u0643', '\u06A9').toLowerCase().trim()
}

/** Instant filter of what is already on screen, by title and topics; the server does the full search. */
export function matchesText(course: { details: { title: string; topics: string[] } }, text: string) {
  const wanted = normalize(text)
  return !wanted || [course.details.title, ...course.details.topics].some((field) => normalize(field).includes(wanted))
}
