import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'

type Kind = 'PURCHASE_COMPLETED' | 'SALE_MADE' | 'COURSE_RATED' | 'COURSE_APPROVED' | 'COURSE_CHANGES_REQUESTED' | 'COURSE_REJECTED' | 'NEW_COURSE' | 'COLLAB_INVITE'
type Item = { id: string; kind: Kind; courseId: string | null; courseTitle: string | null; note: string | null; createdAt: string; read: boolean }
type Listing = { unread: number; items: Item[]; hasMore: boolean }

/** The sentence for each kind, and where it leads. */
function describe(n: Item): { text: string; to: string } {
  const title = `«${n.courseTitle ?? ''}»`
  switch (n.kind) {
    case 'PURCHASE_COMPLETED':
      return { text: tr(`خرید ${title} انجام شد و دوره برایتان باز شد.`, `Your purchase of ${title} went through and the course is open.`), to: '/account/courses/purchased' }
    case 'SALE_MADE':
      return { text: tr(`دوره‌ی ${title} فروخته شد.`, `Your course ${title} was bought.`), to: '/account/wallet' }
    case 'COURSE_RATED':
      return { text: tr(`دوره‌ی ${title} امتیاز و نظر تازه گرفت.`, `Your course ${title} got a new rating.`), to: n.courseId ? `/courses/${n.courseId}` : '/account/courses/uploaded' }
    case 'COURSE_APPROVED':
      return { text: tr(`دوره‌ی ${title} تأیید و منتشر شد.`, `Your course ${title} was approved and published.`), to: '/account/courses/uploaded' }
    case 'COURSE_CHANGES_REQUESTED':
      return { text: tr(`برای دوره‌ی ${title} اصلاح خواسته شده است.`, `Changes were requested for your course ${title}.`), to: '/account/courses/uploaded' }
    case 'NEW_COURSE':
      return { text: tr(`${n.note ?? 'مدرسی که دنبال می‌کنید'} دوره‌ی تازه‌ی ${title} را منتشر کرد.`, `${n.note ?? 'A teacher you follow'} published a new course ${title}.`), to: n.courseId ? `/courses/${n.courseId}` : '/' }
    case 'COLLAB_INVITE':
      return { text: tr(`${n.note ?? 'یک مدرس'} سهمی از درآمد دوره‌ی ${title} را به شما پیشنهاد داده است.`, `${n.note ?? 'A teacher'} offered you a share of the course ${title}.`), to: '/account/collaborations' }
    case 'COURSE_REJECTED':
      return { text: tr(`دوره‌ی ${title} رد شد.`, `Your course ${title} was rejected.`), to: '/account/courses/uploaded' }
  }
}

export function Notifications() {
  const [pages, setPages] = useState(1)
  const [version, setVersion] = useState(0)
  const first = useLoad<Listing>(`/api/notifications?page=0&v=${version}`)
  if (!first.data) return <LoadState status={first.status} />
  const refresh = () => setVersion((v) => v + 1)

  async function readAll() {
    if ((await send('PUT', '/api/notifications/read')).status === 204) refresh()
  }

  return (
    <section className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <div className="flex items-center gap-3">
        <h2 className="flex-1 text-xl font-bold">{tr('اعلان‌ها', 'Notifications')}</h2>
        {first.data.unread > 0 && (
          <button type="button" className="link" onClick={() => void readAll()}>{tr('همه را خوانده‌شده کن', 'Mark all as read')}</button>
        )}
      </div>
      {first.data.items.length === 0 && <p>{tr('اعلانی ندارید.', 'No notifications.')}</p>}
      <ul className="flex flex-col gap-2">
        {Array.from({ length: pages }, (_, page) => {
          const onMore = page === pages - 1 ? () => setPages(pages + 1) : undefined
          return page === 0
            ? <Rows key={`0-${version}`} data={first.data!} onMore={onMore} onRead={refresh} />
            : <Page key={`${page}-${version}`} page={page} onMore={onMore} onRead={refresh} />
        })}
      </ul>
    </section>
  )
}

function Page({ page, onMore, onRead }: { page: number; onMore?: () => void; onRead: () => void }) {
  const loaded = useLoad<Listing>(`/api/notifications?page=${page}`)
  return loaded.data ? <Rows data={loaded.data} onMore={onMore} onRead={onRead} /> : null
}

function Rows({ data, onMore, onRead }: { data: Listing; onMore?: () => void; onRead: () => void }) {
  return (
    <>
      {data.items.map((n) => {
        const { text, to } = describe(n)
        return (
          <li key={n.id} className={`flex flex-col gap-1 rounded-2xl border p-3 ${n.read ? 'border-brand-moss/20 opacity-75' : 'border-brand-violet/60 bg-brand-violet/10'}`}>
            <Link to={to} className="font-bold" onClick={() => { if (!n.read) void send('PUT', `/api/notifications/${n.id}/read`).then(onRead) }}>
              {text}
            </Link>
            {n.note && <p className="whitespace-pre-line text-sm">{n.note}</p>}
            <span className="text-sm opacity-70">{new Date(n.createdAt).toLocaleString('fa-IR')}</span>
          </li>
        )
      })}
      {data.hasMore && onMore && <li><button type="button" className="link" onClick={onMore}>{tr('اعلان‌های قدیمی‌تر', 'Older')}</button></li>}
    </>
  )
}
