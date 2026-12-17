import { type FormEvent } from 'react'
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
      <ul className="flex flex-col gap-3">
        {data.courses.map((course, i) => (
          <CourseCard key={course.id} course={course}>
            <div className="mt-2 flex gap-3 text-sm">
              {custom && i > 0 && (
                <button type="button" className="link" disabled={busy} onClick={() => move(i, -1)}>بالاتر</button>
              )}
              {custom && i < ids.length - 1 && (
                <button type="button" className="link" disabled={busy} onClick={() => move(i, 1)}>پایین‌تر</button>
              )}
              <button type="button" className="text-brand-red link" disabled={busy}
                onClick={() => run('DELETE', `${url}/courses/${course.id}`)}>حذف از این پلی‌لیست</button>
            </div>
          </CourseCard>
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
