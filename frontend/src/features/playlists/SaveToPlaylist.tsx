import { Link } from 'react-router'
import { useLoad } from '../../shared/useLoad'
import type { Mine } from './types'
import { useAction } from './useAction'

/** The heart and the list checkboxes on a course page, for signed-in users. */
export function SaveToPlaylist({ courseId }: { courseId: string }) {
  const containing = useLoad<{ favorite: boolean; playlistIds: string[] }>(`/api/my-playlists/containing/${courseId}`)
  const mine = useLoad<Mine>('/api/my-playlists')
  const { run, busy, error } = useAction(containing.reload)
  if (!containing.data?.playlistIds || !mine.data?.custom) return null
  const { favorite, playlistIds } = containing.data
  const toggle = (list: string, on: boolean) =>
    run(on ? 'PUT' : 'DELETE', `/api/my-playlists/${list}/courses/${courseId}`)

  return (
    <div className="flex flex-wrap items-start gap-3">
      <button type="button" aria-pressed={favorite} disabled={busy} onClick={() => toggle('favorites', !favorite)}
        className="rounded-lg border border-brand-moss/30 px-3 py-1">
        <span className="text-brand-red">{favorite ? '♥' : '♡'}</span> مورد علاقه
      </button>
      <details className="rounded-lg border border-brand-moss/30 px-3 py-1">
        <summary>افزودن به پلی‌لیست</summary>
        <div className="flex flex-col gap-1 py-2">
          {mine.data.custom.map((p) => (
            <label key={p.id} className="flex items-center gap-2">
              <input type="checkbox" disabled={busy} checked={playlistIds.includes(p.id)}
                onChange={(e) => toggle(p.id, e.target.checked)} />
              {p.title}
            </label>
          ))}
          <Link className="underline" to="/account/playlists">ساخت پلی‌لیست</Link>
        </div>
      </details>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </div>
  )
}
