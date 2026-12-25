import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { fetchMe } from '../auth/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'
import { SuspendCourseDialog, type SuspendDetails } from './SuspendCourseDialog'

type CourseRow = {
  id: string
  ownerAccountId: string
  details: { title: string }
  createdAt: string
  archived: boolean
  ownedByCurrentAccount: boolean
}

export function Courses() {
  const { data, status, reload } = useLoad<CourseRow[]>('/api/admin/courses')
  const [selected, setSelected] = useState<CourseRow>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [owner, setOwner] = useState(false)
  const [picked, setPicked] = useState<string[]>([])

  useEffect(() => {
    let current = true
    fetchMe().then((me) => { if (current) setOwner(me?.role === 'OWNER') }).catch(() => undefined)
    return () => { current = false }
  }, [])

  function toggle(id: string) {
    setPicked((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id]))
  }

  /** Site owner only: removes each course for good (buyers refunded, files deleted). */
  async function deleteForGood(ids: string[]) {
    if (ids.length === 0) return
    const note = ids.length === 1 ? 'این دوره' : `${ids.length.toLocaleString('fa')} دوره`
    if (!window.confirm(`${note} برای همیشه حذف شود؟ خریداران پولشان را پس می‌گیرند، دسترسی‌ها تمام می‌شود و ویدیوها و فایل‌ها پاک می‌شوند. این کار برگشت ندارد.`)) return
    setBusy(true)
    setError('')
    let failed = 0
    for (const id of ids) {
      try {
        const response = await send('DELETE', `/api/admin/courses/${id}`)
        if (response.status !== 204) failed += 1
      } catch {
        failed += 1
      }
    }
    setBusy(false)
    setPicked([])
    reload()
    if (failed) setError(`${failed.toLocaleString('fa')} دوره حذف نشد.`)
    else showToast('حذف شد')
  }

  async function suspend(details: SuspendDetails) {
    if (!selected) return
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/admin/courses/${selected.id}/suspend`, details)
      if (response.status === 204) {
        setSelected(undefined)
        reload()
        showToast('دوره توقیف شد')
      } else {
        setError(response.status === 401 || response.status === 403
          ? 'اجازه‌ی توقیف این دوره را ندارید.'
          : 'توقیف دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-start">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">مدیریت دوره‌ها</h2>
        <Link className="link" to="/admin/suspensions">دوره‌های توقیف‌شده</Link>
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {owner && data.length > 0 && (
        <div className="flex flex-wrap items-center gap-3">
          <button type="button" className="link" onClick={() => setPicked(picked.length === data.length ? [] : data.map((c) => c.id))}>
            {picked.length === data.length ? 'برداشتن انتخاب همه' : 'انتخاب همه'}
          </button>
          <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busy || picked.length === 0}
            onClick={() => deleteForGood(picked)}>
            حذف کامل انتخاب‌شده‌ها ({picked.length.toLocaleString('fa')})
          </button>
        </div>
      )}
      {data.length === 0 ? <p>دوره‌ای برای نمایش وجود ندارد.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-start">
                {owner && <th className="p-2" />}
                <th className="p-2">عنوان دوره</th>
                <th className="p-2">شناسه صاحب دوره</th>
                <th className="p-2">تاریخ ایجاد</th>
                <th className="p-2">عملیات</th>
              </tr>
            </thead>
            <tbody>
              {data.map((course) => (
                <tr key={course.id} className="border-b border-brand-moss/15">
                  {owner && (
                    <td className="p-2">
                      <input type="checkbox" aria-label={`انتخاب ${course.details.title}`}
                        checked={picked.includes(course.id)} onChange={() => toggle(course.id)} />
                    </td>
                  )}
                  <td className="p-2">{course.details.title}{course.archived && ' (بایگانی‌شده)'}</td>
                  <td className="p-2"><bdi dir="ltr">{course.ownerAccountId}</bdi></td>
                  <td className="p-2"><bdi dir="ltr">{new Date(course.createdAt).toLocaleDateString('fa-IR')}</bdi></td>
                  <td className="space-x-3 space-x-reverse p-2">
                    <Link className="link" to={`/courses/${course.id}`}>تماشا</Link>
                    <Link className="link" to={`/admin/courses/${course.id}/edit`}>ویرایش</Link>
                    {owner && (
                      <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busy}
                        aria-label={`حذف کامل ${course.details.title}`}
                        onClick={() => deleteForGood([course.id])}>حذف کامل</button>
                    )}
                    {course.ownedByCurrentAccount ? (
                      <Link className="link" to="/account/courses/uploaded">در دوره‌های من</Link>
                    ) : (
                      <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busy}
                        onClick={() => setSelected(course)}>توقیف</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Link className="link" to="/admin">بازگشت به پنل مدیریت</Link>
      {selected && (
        <SuspendCourseDialog courseTitle={selected.details.title} busy={busy}
          onCancel={() => setSelected(undefined)} onConfirm={suspend} />
      )}
    </section>
  )
}
