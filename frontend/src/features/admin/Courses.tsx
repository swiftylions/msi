import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

type CourseRow = { id: string; ownerAccountId: string; details: { title: string }; createdAt: string }

export function Courses() {
  const { data, status, reload } = useLoad<CourseRow[]>('/api/admin/courses')
  const [busyId, setBusyId] = useState<string>()
  const [error, setError] = useState('')

  async function softDelete(course: CourseRow) {
    if (!window.confirm(`دوره «${course.details.title}» به‌صورت نرم حذف شود؟`)) return
    setBusyId(course.id)
    setError('')
    try {
      const response = await send('DELETE', `/api/admin/courses/${course.id}`)
      if (response.status === 204) reload()
      else setError('حذف دوره انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-right">
      <h2 className="text-xl font-bold">مدیریت دوره‌ها</h2>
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
                    <button type="button" className={BUTTON} disabled={busyId === course.id}
                      onClick={() => softDelete(course)}>حذف نرم</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Link className="underline" to="/account">بازگشت به حساب</Link>
    </section>
  )
}
