import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { REASONS } from '../reports/ReportButton'

type Row = {
  id: string; kind: 'PROFILE' | 'COURSE' | 'RATING'; targetId: string; label: string; reason: string
  note: string; status: 'OPEN' | 'RESOLVED' | 'DISMISSED'; createdAt: string; handledAt: string | null
}
type Listing = { open: number; items: Row[]; hasMore: boolean }

const KIND: Record<Row['kind'], string> = { PROFILE: 'پروفایل', COURSE: 'دوره', RATING: 'نظر' }
const STATUS: Record<Row['status'], string> = { OPEN: 'باز', RESOLVED: 'رسیدگی شد', DISMISSED: 'رد شد' }

/** Where staff look at the thing reported: the page itself, or the ratings list for a rating. */
const target = (r: Row) =>
  r.kind === 'PROFILE' ? `/${r.label.replace(/^@/, '')}` : r.kind === 'COURSE' ? `/courses/${r.targetId}` : '/admin/ratings'

/** Open reports first, oldest first; staff mark each as handled or dismissed. */
export function AdminReports() {
  const [open, setOpen] = useState(true)
  const [page, setPage] = useState(0)
  const [version, setVersion] = useState(0)
  const list = useLoad<Listing>(`/api/admin/reports?open=${open}&page=${page}&v=${version}`)

  async function decide(row: Row, status: 'RESOLVED' | 'DISMISSED') {
    const response = await send('PUT', `/api/admin/reports/${row.id}`, { status })
    if (response.status === 204) {
      showToast('ثبت شد')
      setVersion((v) => v + 1)
    } else {
      showToast('ثبت نشد')
    }
  }

  if (!list.data) return <LoadState status={list.status} />
  return (
    <section className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">گزارش‌های کاربران</h2>
      <div className="flex gap-2">
        <button type="button" aria-pressed={open} className={open ? 'font-bold underline' : 'link'}
          onClick={() => { setOpen(true); setPage(0) }}>باز ({list.data.open})</button>
        <button type="button" aria-pressed={!open} className={!open ? 'font-bold underline' : 'link'}
          onClick={() => { setOpen(false); setPage(0) }}>رسیدگی‌شده</button>
      </div>
      {list.data.items.length === 0 && <p>گزارشی نیست.</p>}
      <ul className="flex flex-col gap-2">
        {list.data.items.map((r) => (
          <li key={r.id} className="flex flex-col gap-1 rounded-2xl border border-brand-moss/20 p-3 break-words">
            <p>
              <span className="font-bold">{KIND[r.kind]}: </span>
              <Link className="link" to={target(r)}>{r.label}</Link>
            </p>
            <p className="text-sm">
              {REASONS.find(([value]) => value === r.reason)?.[1] ?? r.reason}
              {' · '}{new Date(r.createdAt).toLocaleDateString('fa-IR')}
              {r.status !== 'OPEN' && ` · ${STATUS[r.status]}`}
            </p>
            {r.note && <p className="whitespace-pre-line">{r.note}</p>}
            {r.status === 'OPEN' && (
              <div className="flex gap-3">
                <button type="button" className="link" onClick={() => void decide(r, 'RESOLVED')}>رسیدگی شد</button>
                <button type="button" className="link" onClick={() => void decide(r, 'DISMISSED')}>رد گزارش</button>
              </div>
            )}
          </li>
        ))}
      </ul>
      <div className="flex gap-3">
        {page > 0 && <button type="button" className="link" onClick={() => setPage(page - 1)}>قبلی</button>}
        {list.data.hasMore && <button type="button" className="link" onClick={() => setPage(page + 1)}>بعدی</button>}
      </div>
    </section>
  )
}
