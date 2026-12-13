const two = (n: number) => n.toLocaleString('fa', { minimumIntegerDigits: 2, useGrouping: false })
const fa = (n: number) => n.toLocaleString('fa')

/** One lesson: ۰۸:۴۷, or ۱:۰۲:۰۵ past an hour. */
export function clock(seconds: number) {
  const hours = Math.floor(seconds / 3600)
  const rest = `${two(Math.floor(seconds / 60) % 60)}:${two(seconds % 60)}`
  return hours ? `${fa(hours)}:${rest}` : rest
}

/** A chapter or course: «۲ ساعت و ۵ دقیقه»; '' when nothing is measured. */
export function total(lessons: { durationSeconds: number | null }[]) {
  const seconds = lessons.reduce((sum, l) => sum + (l.durationSeconds ?? 0), 0)
  if (!seconds) return ''
  const minutes = Math.max(1, Math.round(seconds / 60))
  const hours = Math.floor(minutes / 60)
  return [hours && `${fa(hours)} ساعت`, minutes % 60 && `${fa(minutes % 60)} دقیقه`].filter(Boolean).join(' و ')
}
