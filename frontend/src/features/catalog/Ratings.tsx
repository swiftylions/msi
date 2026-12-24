import { type FormEvent, useState } from 'react'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { BUTTON, INPUT } from '../../shared/styles'
import { RatingSummary, Stars } from './Stars'

type Item = { id: string; rating: number; comment: string | null; username: string | null; displayName: string | null; createdAt: string }
type Listing = { average: number | null; count: number; items: Item[]; hasMore: boolean }
type Mine = { canRate: boolean; rating: number | null; comment: string | null }

/** Reviews of one course: everyone reads; a buyer writes one; staff can remove any. */
export function Ratings({ courseId, signedIn, staff }: { courseId: string; signedIn: boolean; staff: boolean }) {
  const [pages, setPages] = useState(1)
  const [version, setVersion] = useState(0)
  const refresh = () => setVersion((v) => v + 1)
  const first = useLoad<Listing>(`/api/catalog/${encodeURIComponent(courseId)}/ratings?page=0&v=${version}`)
  if (!first.data) return null
  return (
    <section className="flex flex-col gap-3" aria-label={tr('نظرات', 'Reviews')}>
      <h3 className="text-xl font-bold">{tr('نظرات دانشجویان', 'Student reviews')}</h3>
      <RatingSummary average={first.data.average} count={first.data.count} />
      {signedIn && <Write key={version} courseId={courseId} onChanged={refresh} />}
      {first.data.count === 0 && <p>{tr('هنوز نظری ثبت نشده.', 'No reviews yet.')}</p>}
      <ul className="flex flex-col gap-3">
        {Array.from({ length: pages }, (_, page) => {
          const onMore = page === pages - 1 ? () => setPages(pages + 1) : undefined
          return page === 0
            ? <Rows key={`0-${version}`} data={first.data!} staff={staff} onChanged={refresh} onMore={onMore} />
            : <Page key={`${page}-${version}`} courseId={courseId} page={page} staff={staff} onChanged={refresh} onMore={onMore} />
        })}
      </ul>
    </section>
  )
}

function Page({ courseId, page, staff, onChanged, onMore }: {
  courseId: string
  page: number
  staff: boolean
  onChanged: () => void
  onMore?: () => void
}) {
  const loaded = useLoad<Listing>(`/api/catalog/${encodeURIComponent(courseId)}/ratings?page=${page}`)
  return loaded.data ? <Rows data={loaded.data} staff={staff} onChanged={onChanged} onMore={onMore} /> : null
}

function Rows({ data, staff, onChanged, onMore }: { data: Listing; staff: boolean; onChanged: () => void; onMore?: () => void }) {
  async function remove(id: string) {
    if (!window.confirm(tr('این نظر حذف شود؟', 'Remove this review?'))) return
    const response = await send('DELETE', `/api/admin/ratings/${id}`)
    if (response.status === 204) {
      showToast(tr('نظر حذف شد', 'Review removed'))
      onChanged()
    } else {
      showToast(tr('حذف انجام نشد', 'Could not remove it'))
    }
  }
  return (
    <>
      {data.items.map((r) => (
        <li key={r.id} className="flex flex-col gap-1 rounded-2xl border border-brand-moss/20 p-3">
          <div className="flex flex-wrap items-center gap-2">
            <Stars value={r.rating} />
            <span className="font-bold">{r.displayName ?? tr('کاربر', 'User')}</span>
            <span className="text-sm opacity-70">{new Date(r.createdAt).toLocaleDateString('fa-IR')}</span>
            {staff && (
              <button type="button" className="ms-auto text-sm text-brand-red link" onClick={() => void remove(r.id)}>
                {tr('حذف نظر', 'Remove')}
              </button>
            )}
          </div>
          {r.comment && <p className="whitespace-pre-line">{r.comment}</p>}
        </li>
      ))}
      {data.hasMore && onMore && (
        <li><button type="button" className="link" onClick={onMore}>{tr('نظرهای بیشتر', 'More reviews')}</button></li>
      )}
    </>
  )
}

/** The signed-in reader's own rating; only someone with access to the course sees the form. */
function Write({ courseId, onChanged }: { courseId: string; onChanged: () => void }) {
  const url = `/api/my-ratings/${encodeURIComponent(courseId)}`
  const mine = useLoad<Mine>(url)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (!mine.data?.canRate) return null

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const rating = Number(form.get('rating'))
    if (!rating) {
      setError(tr('ستاره‌ها را انتخاب کنید.', 'Choose the stars.'))
      return
    }
    setBusy(true)
    setError('')
    try {
      const response = await send('PUT', url, { rating, comment: String(form.get('comment') ?? '') })
      if (response.status === 204) {
        showToast(tr('نظر شما ثبت شد', 'Your review was saved'))
        onChanged()
      } else {
        setError(response.status === 403 ? tr('نظر شما توسط مدیریت حذف شده و دوباره ثبت نمی‌شود.', 'Staff removed your review; it cannot be posted again.')
          : tr('ثبت نشد.', 'Could not save.'))
      }
    } catch {
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    } finally {
      setBusy(false)
    }
  }

  async function withdraw() {
    setBusy(true)
    const response = await send('DELETE', url)
    setBusy(false)
    if (response.status === 204) onChanged()
  }

  return (
    <form onSubmit={save} className="flex flex-col gap-2 rounded-2xl border border-brand-moss/20 p-3">
      <fieldset className="flex flex-wrap items-center gap-3">
        <legend className="font-bold">{mine.data.rating ? tr('نظر شما', 'Your review') : tr('امتیاز شما به این دوره', 'Rate this course')}</legend>
        {[1, 2, 3, 4, 5].map((n) => (
          <label key={n} className="flex items-center gap-1">
            <input type="radio" name="rating" value={n} defaultChecked={mine.data?.rating === n} />
            {n.toLocaleString('fa')} ★
          </label>
        ))}
      </fieldset>
      <label>
        {tr('نظر (اختیاری)', 'Comment (optional)')}
        <textarea name="comment" className={INPUT} rows={3} maxLength={2000} defaultValue={mine.data.comment ?? ''} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <div className="flex gap-3">
        <button type="submit" className={BUTTON} disabled={busy}>{tr('ثبت نظر', 'Save review')}</button>
        {mine.data.rating !== null && (
          <button type="button" className="link text-brand-red" disabled={busy} onClick={() => void withdraw()}>
            {tr('پس گرفتن نظر', 'Withdraw')}
          </button>
        )}
      </div>
    </form>
  )
}
