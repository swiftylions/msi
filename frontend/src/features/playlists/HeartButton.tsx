import { Heart } from 'lucide-react'
import { useState } from 'react'
import { tr } from '../../shared/i18n'
import { useFavorites } from './useFavorites'

/** The heart on a course card: acts in place, nothing is shown to visitors who are not signed in. */
export function HeartButton({ courseId }: { courseId: string }) {
  const favorites = useFavorites()
  const [busy, setBusy] = useState(false)
  if (!favorites.signedIn) return null
  const on = favorites.has(courseId)
  return (
    <button type="button" aria-pressed={on} disabled={busy}
      aria-label={on ? tr('برداشتن از علاقه‌مندی‌ها', 'Remove from favorites') : tr('افزودن به علاقه‌مندی‌ها', 'Add to favorites')}
      onClick={async () => {
        setBusy(true)
        await favorites.toggle(courseId)
        setBusy(false)
      }}
      className="absolute end-5 top-5 z-10 rounded-full bg-black/55 p-2 text-white transition hover:bg-black/75 disabled:opacity-60">
      <Heart size={20} strokeWidth={1.75} className={on ? 'fill-brand-red text-brand-red' : ''} aria-hidden />
    </button>
  )
}
