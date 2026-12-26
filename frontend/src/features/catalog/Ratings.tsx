import { ThumbsDown, ThumbsUp } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { send } from '../../shared/api'
import { locale, tr } from '../../shared/i18n'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { BUTTON, INPUT } from '../../shared/styles'
import { ReportButton } from '../reports/ReportButton'
import { RatingSummary, Stars } from './Stars'

type Item = { id: string; rating: number; comment: string | null; username: string | null; displayName: string | null; createdAt: string
  likes: number; dislikes: number; own: boolean; myVote: 1 | -1 | null }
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
            ? <Rows key={`0-${version}`} data={first.data!} staff={staff} signedIn={signedIn} onChanged={refresh} onMore={onMore} />
            : <Page key={`${page}-${version}`} courseId={courseId} page={page} staff={staff} signedIn={signedIn} onChanged={refresh} onMore={onMore} />
        })}
      </ul>
    </section>
  )
}

function Page({ courseId, page, staff, signedIn, onChanged, onMore }: {
  courseId: string
  page: number
  staff: boolean
  signedIn: boolean
  onChanged: () => void
  onMore?: () => void
}) {
  const loaded = useLoad<Listing>(`/api/catalog/${encodeURIComponent(courseId)}/ratings?page=${page}`)
  return loaded.data ? <Rows data={loaded.data} staff={staff} signedIn={signedIn} onChanged={onChanged} onMore={onMore} /> : null
}

function Rows({ data, staff, signedIn, onChanged, onMore }: { data: Listing; staff: boolean; signedIn: boolean; onChanged: () => void; onMore?: () => void }) {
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
          <div className="flex items-center gap-3">
            <Reaction item={r} signedIn={signedIn} />
            {signedIn && !r.own && <ReportButton kind="RATING" target={r.id} />}
          </div>
        </li>
      ))}
      {data.hasMore && onMore && (
        <li><button type="button" className="link" onClick={onMore}>{tr('نظرهای بیشتر', 'More reviews')}</button></li>
      )}
    </>
  )
}

/** "Was this review helpful": thumbs with counts. Only signed-in readers can vote, never on their own review. */
function Reaction({ item, signedIn }: { item: Item; signedIn: boolean }) {
  const [likes, setLikes] = useState(item.likes)
  const [dislikes, setDislikes] = useState(item.dislikes)
  const [mine, setMine] = useState(item.myVote)
  const [busy, setBusy] = useState(false)
  const url = `/api/rating-votes/${item.id}`
  const canVote = signedIn && !item.own

  async function press(vote: 1 | -1) {
    setBusy(true)
    try {
      // Pressing the thumb you already gave takes it back.
      const response = mine === vote ? await send('DELETE', url) : await send('PUT', url, { vote })
      if (response.status !== 204) {
        showToast(tr('ثبت نشد', 'Could not save'))
        return
      }
      setLikes(likes - (mine === 1 ? 1 : 0) + (mine !== vote && vote === 1 ? 1 : 0))
      setDislikes(dislikes - (mine === -1 ? 1 : 0) + (mine !== vote && vote === -1 ? 1 : 0))
      setMine(mine === vote ? null : vote)
    } finally {
      setBusy(false)
    }
  }

  const thumb = (vote: 1 | -1, count: number, label: string) => {
    const Icon = vote === 1 ? ThumbsUp : ThumbsDown
    const on = mine === vote
    return (
      <button type="button" aria-pressed={on} aria-label={label} disabled={!canVote || busy} onClick={() => void press(vote)}
        className={`flex items-center gap-1 rounded-full px-2 py-1 transition ${on ? 'bg-brand-violet/15 text-brand-violet' : ''} ${canVote ? 'hover:bg-brand-moss/15' : 'opacity-70'}`}>
        <Icon size={16} strokeWidth={1.75} className={on ? 'fill-current' : ''} aria-hidden /> <bdi>{count.toLocaleString(locale())}</bdi>
      </button>
    )
  }

  return (
    <div className="flex items-center gap-2 text-sm">
      <span className="opacity-70">{tr('این نظر مفید بود؟', 'Was this helpful?')}</span>
      {thumb(1, likes, tr('مفید بود', 'Helpful'))}
      {thumb(-1, dislikes, tr('مفید نبود', 'Not helpful'))}
    </div>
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
