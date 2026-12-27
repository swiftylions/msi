import { courseUrl } from '../catalog/courseUrl'
import { type FormEvent } from 'react'
import { ChevronDown, ChevronUp, Trash2 } from 'lucide-react'
import { Link, useNavigate, useParams } from 'react-router'
import { CourseCard } from '../catalog/CourseCard'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { type Detail, playlistTitle } from './types'
import { useAction } from './useAction'

/** The owner's view of the favorites or of one of their own lists. */
export function MyPlaylist() {
  const { id = '' } = useParams()
  return <Owned key={id} id={encodeURIComponent(id)} />
}

const ICON = { size: 18, strokeWidth: 1.75, 'aria-hidden': true } as const
const ROW_BUTTON = 'rounded-full p-2 transition hover:bg-brand-moss/20 disabled:opacity-30'

/** @param onChanged tells a surrounding page (the list of lists) that the contents changed; @param onDeleted replaces going back */
export function Owned({ id, onChanged, onDeleted }: { id: string; onChanged?: () => void; onDeleted?: () => void }) {
  const url = `/api/my-playlists/${id}`
  const { data, status, reload } = useLoad<Detail>(url)
  const { run, busy, error } = useAction(() => { reload(); onChanged?.() })
  const navigate = useNavigate()
  useTitle(data && playlistTitle(data))
  if (!data) return <LoadState status={status} />
  const ids = data.courses.map((c) => c.id)
  const custom = data.kind === 'CUSTOM'

  function rename(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const title = new FormData(event.currentTarget).get('title')
    void run('PUT', url, { title, visibility: data!.visibility })
  }

  function move(from: number, by: number) {
    const next = [...ids]
    next.splice(from + by, 0, ...next.splice(from, 1))
    void run('PUT', `${url}/order`, { courseIds: next })
  }

  async function destroy() {
    if (!window.confirm(`پلی‌لیست «${data!.title}» حذف شود؟`)) return
    if (await run('DELETE', url)) { if (onDeleted) onDeleted(); else navigate('/account/playlists', { replace: true }) }
  }

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">{playlistTitle(data)}</h2>
      {custom && (
        <form onSubmit={rename} className="flex flex-wrap items-end gap-2">
          <label className="flex-1">
            نام پلی‌لیست
            <input key={data.title} className={INPUT} name="title" required maxLength={100}
              defaultValue={data.title ?? ''} />
          </label>
          <button type="submit" className={BUTTON} disabled={busy}>ذخیره‌ی نام</button>
        </form>
      )}
      {custom && data.visibility === 'PUBLIC' && data.id && (
        <Link className="link" to={`/playlists/${data.id}`}>دیدن صفحه‌ی عمومی</Link>
      )}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.courses.length === 0 && <p>هنوز دوره‌ای اضافه نشده. از صفحه‌ی هر دوره می‌توانید اضافه کنید.</p>}
      {/* One short row per course (name, teacher, a line of description) so long lists need little scrolling. */}
      <ul className="flex flex-col gap-1.5">
        {data.courses.map((course, i) => (
          <li key={course.id} className="flex items-center gap-2 rounded-2xl border border-brand-moss/20 px-3 py-2">
            <div className="flex min-w-0 flex-1 flex-col">
              <Link className="truncate font-bold hover:text-brand-violet" to={courseUrl(course)}>{course.details.title}</Link>
              <p className="truncate text-sm opacity-70">
                {[course.instructor?.displayName, course.details.description].filter(Boolean).join(' · ')}
              </p>
            </div>
            {custom && (
              <>
                <button type="button" className={ROW_BUTTON} aria-label="بالاتر" disabled={busy || i === 0}
                  onClick={() => move(i, -1)}><ChevronUp {...ICON} /></button>
                <button type="button" className={ROW_BUTTON} aria-label="پایین‌تر" disabled={busy || i === ids.length - 1}
                  onClick={() => move(i, 1)}><ChevronDown {...ICON} /></button>
              </>
            )}
            <button type="button" className={`${ROW_BUTTON} text-brand-red`} aria-label="حذف از این پلی‌لیست" title="حذف از این پلی‌لیست"
              disabled={busy} onClick={() => run('DELETE', `${url}/courses/${course.id}`)}><Trash2 {...ICON} /></button>
          </li>
        ))}
      </ul>
      {custom && (
        <button type="button" className="self-start text-brand-red link" disabled={busy} onClick={destroy}>
          حذف پلی‌لیست
        </button>
      )}
      {!onDeleted && <Link className="link" to="/account/playlists">همه‌ی پلی‌لیست‌ها</Link>}
    </section>
  )
}

export function SharedPlaylist() {
  const { id = '' } = useParams()
  const { data, status } = useLoad<{ playlist: Detail; owner: { username: string; displayName: string } }>(
    `/api/playlists/${encodeURIComponent(id)}`,
  )
  useTitle(data && playlistTitle(data.playlist))
  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">{playlistTitle(data.playlist)}</h2>
      <p>
        ساخته‌ی <Link className="link" to={`/${data.owner.username}`}>{data.owner.displayName}</Link>
      </p>
      <ul className="flex flex-col gap-3">
        {data.playlist.courses.map((course) => <CourseCard key={course.id} course={course} />)}
      </ul>
    </section>
  )
}
