const two = (n: number) => n.toLocaleString('fa', { minimumIntegerDigits: 2, useGrouping: false })
const fa = (n: number) => n.toLocaleString('fa')

/** One lesson: ۰۸:۴۷, or ۱:۰۲:۰۵ past an hour. */
export function clock(seconds: number) {
  const hours = Math.floor(seconds / 3600)
  const rest = `${two(Math.floor(seconds / 60) % 60)}:${two(seconds % 60)}`
  return hours ? `${fa(hours)}:${rest}` : rest
}

/** A chapter or course, exact and never rounded: 40:23:32 is 40 hours 23 minutes 32 seconds; '' when nothing is measured. */
export function total(lessons: { durationSeconds: number | null }[]) {
  const seconds = lessons.reduce((sum, l) => sum + (l.durationSeconds ?? 0), 0)
  if (!seconds) return ''
  return `${two(Math.floor(seconds / 3600))}:${two(Math.floor(seconds / 60) % 60)}:${two(seconds % 60)}`
}
