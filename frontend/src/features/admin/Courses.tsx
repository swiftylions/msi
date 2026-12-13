import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'
import { DeleteCourseDialog, type DeleteCourseDetails } from './DeleteCourseDialog'

type CourseRow = {
  id: string
  ownerAccountId: string
  details: { title: string }
  createdAt: string
  ownedByCurrentAccount: boolean
}

export function Courses() {
  const { data, status, reload } = useLoad<CourseRow[]>('/api/admin/courses')
  const [selected, setSelected] = useState<CourseRow>()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function softDeleteOwned(course: CourseRow) {
    if (!window.confirm(`دوره «${course.details.title}» به سطل شخصی شما منتقل شود؟`)) return
    setBusy(true)
    setError('')
    try {
      const response = await send('DELETE', '/api/courses/' + course.id)
      if (response.status === 204) {
        reload()
        showToast('به سطل منتقل شد. برای حذف دائمی به سطل بروید')
      } else {
        setError(response.status === 401 || response.status === 403
          ? 'اجازه‌ی حذف این دوره را ندارید.'
          : 'حذف دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  function requestDelete(course: CourseRow) {
    if (course.ownedByCurrentAccount) {
      void softDeleteOwned(course)
    } else {
      setSelected(course)
    }
  }

  async function softDelete(details: DeleteCourseDetails) {
    if (!selected) return
    setBusy(true)
    setError('')
    try {
      const response = await send('DELETE', '/api/admin/courses/' + selected.id, details)
      if (response.status === 204) {
        setSelected(undefined)
        reload()
        showToast('به سطل منتقل شد. برای حذف دائمی به سطل بروید')
      } else {
        setError(response.status === 401 || response.status === 403
          ? 'اجازه‌ی حذف این دوره را ندارید.'
          : 'حذف دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-right">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">مدیریت دوره‌ها</h2>
        <div className="flex flex-wrap gap-3">
          <Link className="underline" to="/account/courses/trash">سطل شخصی دوره‌های من</Link>
          <Link className="underline" to="/admin/trash">سطل مدیریتی دوره‌ها</Link>
        </div>
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.length === 0 ? <p>دوره‌ای برای نمایش وجود ندارد.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-right">
                <th className="p-2">عنوان دوره</th>
                <th className="p-2">شناسه صاحب دوره</th>
                <th className="p-2">تاریخ ایجاد</th>
                <th className="p-2">عملیات</th>
              </tr>
            </thead>
            <tbody>
              {data.map((course) => (
                <tr key={course.id} className="border-b border-brand-moss/15">
                  <td className="p-2">{course.details.title}</td>
                  <td className="p-2"><bdi dir="ltr">{course.ownerAccountId}</bdi></td>
                  <td className="p-2"><bdi dir="ltr">{new Date(course.createdAt).toLocaleDateString('fa-IR')}</bdi></td>
                  <td className="p-2">
                    <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busy}
                      onClick={() => requestDelete(course)}>
                      {course.ownedByCurrentAccount ? 'انتقال به سطل شخصی' : 'حذف نرم مدیریتی'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Link className="underline" to="/account">بازگشت به حساب</Link>
      {selected && (
        <DeleteCourseDialog courseTitle={selected.details.title} busy={busy}
          onCancel={() => setSelected(undefined)} onConfirm={softDelete} />
      )}
    </section>
  )
}
