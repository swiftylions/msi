import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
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
      {data.length === 0 ? <p>دوره‌ای برای نمایش وجود ندارد.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-start">
                <th className="p-2">عنوان دوره</th>
                <th className="p-2">شناسه صاحب دوره</th>
                <th className="p-2">تاریخ ایجاد</th>
                <th className="p-2">عملیات</th>
              </tr>
            </thead>
            <tbody>
              {data.map((course) => (
                <tr key={course.id} className="border-b border-brand-moss/15">
                  <td className="p-2">{course.details.title}{course.archived && ' (بایگانی‌شده)'}</td>
                  <td className="p-2"><bdi dir="ltr">{course.ownerAccountId}</bdi></td>
                  <td className="p-2"><bdi dir="ltr">{new Date(course.createdAt).toLocaleDateString('fa-IR')}</bdi></td>
                  <td className="space-x-3 space-x-reverse p-2">
                    <Link className="link" to={`/courses/${course.id}`}>تماشا</Link>
                    <Link className="link" to={`/admin/courses/${course.id}/edit`}>ویرایش</Link>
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
