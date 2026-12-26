import { locale, tr } from '../../shared/i18n'

const fmt = (n: number) => n.toLocaleString(locale())

/** Five stars, filled up to the rounded value. */
export function Stars({ value }: { value: number }) {
  const filled = Math.round(value)
  return (
    <span aria-hidden className="text-brand-violet">
      {'★'.repeat(filled)}
      <span className="opacity-30">{'★'.repeat(5 - filled)}</span>
    </span>
  )
}

/** Average, how many rated and how many study it; shows only what exists. */
export function RatingSummary({ average, count, students, favorites, className = '' }: {
  average?: number | null
  count?: number
  students?: number
  favorites?: number
  className?: string
}) {
  const rated = average != null && !!count
  if (!rated && !students && !favorites) return null
  return (
    <p className={`flex flex-wrap items-center gap-x-3 text-sm ${className}`}>
      {rated && (
        <span>
          <Stars value={average} /> <bdi>{fmt(average)}</bdi> <span className="opacity-70">({fmt(count)})</span>
        </span>
      )}
      {!!favorites && <span className="opacity-80" title={tr('در فهرست علاقه‌مندی‌ها', 'In favorites lists')}>♥ {fmt(favorites)}</span>}
      {!!students && <span className="opacity-80">{fmt(students)} {tr('دانشجو', 'students')}</span>}
    </p>
  )
}
