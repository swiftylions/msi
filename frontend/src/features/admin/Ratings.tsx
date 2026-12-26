import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { Stars } from '../catalog/Stars'

type Row = {
  id: string; courseId: string; courseTitle: string | null; rating: number; comment: string | null
  displayName: string | null; createdAt: string; removedAt: string | null; removeReason: string | null
}
type Listing = { items: Row[]; hasMore: boolean }

/** Newest first, removed ones marked; ADMIN and OWNER may remove any. */
export function AdminRatings() {
  const [page, setPage] = useState(0)
  const [version, setVersion] = useState(0)
  const list = useLoad<Listing>(`/api/admin/ratings?page=${page}&v=${version}`)

  async function remove(row: Row) {
    const reason = window.prompt('دلیل حذف (اختیاری)', '')
    if (reason === null) return
    const response = await send('DELETE', `/api/admin/ratings/${row.id}`, { reason })
    if (response.status === 204) {
      showToast('نظر حذف شد')
      setVersion((v) => v + 1)
    } else {
      showToast('حذف انجام نشد')
    }
  }

  if (!list.data) return <LoadState status={list.status} />
  return (
    <section className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">نظرات دوره‌ها</h2>
      {list.data.items.length === 0 && <p>هنوز نظری ثبت نشده.</p>}
      <ul className="flex flex-col gap-2">
        {list.data.items.map((r) => (
          <li key={r.id} className={`flex flex-col gap-1 rounded-2xl border border-brand-moss/20 p-3 ${r.removedAt ? 'opacity-60' : ''}`}>
            <div className="flex flex-wrap items-center gap-2">
              <Stars value={r.rating} />
              <Link className="link" to={`/courses/${r.courseId}`}>{r.courseTitle ?? r.courseId}</Link>
              <span>{r.displayName ?? 'کاربر'}</span>
              <span className="text-sm opacity-70">{new Date(r.createdAt).toLocaleDateString('fa-IR')}</span>
              {r.removedAt ? (
                <span className="ms-auto text-sm">حذف‌شده{r.removeReason ? `: ${r.removeReason}` : ''}</span>
              ) : (
                <button type="button" className="ms-auto text-sm text-brand-red link" onClick={() => void remove(r)}>حذف</button>
              )}
            </div>
            {r.comment && <p className="whitespace-pre-line">{r.comment}</p>}
          </li>
        ))}
      </ul>
      <div className="flex gap-4">
        {page > 0 && <button type="button" className="link" onClick={() => setPage(page - 1)}>قبلی</button>}
        {list.data.hasMore && <button type="button" className="link" onClick={() => setPage(page + 1)}>بعدی</button>}
      </div>
      <Link className="link" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}
