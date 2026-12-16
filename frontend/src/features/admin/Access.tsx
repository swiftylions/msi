import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'

type Grant = { id: string; courseId: string; courseTitle: string; phone: string; source: string; grantedAt: string }
type CourseRow = { id: string; details: { title: string } }

const PROBLEMS: Record<number, string> = {
  404: 'حساب فعالی با این شماره پیدا نشد.',
  409: 'این حساب از قبل به این دوره دسترسی دارد.',
  422: 'فقط به دوره‌ی منتشرشده می‌شود دسترسی داد.',
}

export function Access() {
  const grants = useLoad<Grant[]>('/api/admin/access')
  const courses = useLoad<CourseRow[]>('/api/admin/courses')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function run(request: () => Promise<Response>, success: string) {
    setBusy(true)
    setError('')
    try {
      const response = await request()
      if (response.status === 204) {
        showToast(success)
        grants.reload()
      } else {
        setError(PROBLEMS[response.status] ?? 'انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  function grant(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const body = Object.fromEntries(new FormData(event.currentTarget))
    void run(() => send('POST', '/api/admin/access', body), 'دسترسی داده شد')
  }

  if (!grants.data || !courses.data) return <LoadState status={grants.data ? courses.status : grants.status} />

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">دسترسی دوره‌ها</h2>
      <form onSubmit={grant} className="flex flex-col gap-3">
        <label>
          دوره
          <select name="courseId" required className={INPUT}>
            {courses.data.map((c) => <option key={c.id} value={c.id}>{c.details.title}</option>)}
          </select>
        </label>
        <label>
          شماره تلفن کاربر
          <input name="phone" type="tel" dir="ltr" required maxLength={32} className={INPUT} />
        </label>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <button type="submit" className={BUTTON} disabled={busy}>دادن دسترسی</button>
      </form>
      {grants.data.length === 0 && <p>هنوز دسترسی‌ای داده نشده.</p>}
      <ul className="flex flex-col gap-2">
        {grants.data.map((g) => (
          <li key={g.id} className="flex flex-wrap items-center gap-2 rounded-lg border border-brand-moss/20 p-3">
            <span className="flex-1">{g.courseTitle}</span>
            <bdi dir="ltr">{g.phone}</bdi>
            {g.source === 'ADMIN_GRANT' && (
              <button type="button" className="text-sm text-brand-red underline" disabled={busy}
                onClick={() => {
                  if (window.confirm(`دسترسی ${g.phone} لغو شود؟`)) {
                    void run(() => send('DELETE', `/api/admin/access/${g.id}`), 'دسترسی لغو شد')
                  }
                }}>لغو دسترسی</button>
            )}
          </li>
        ))}
      </ul>
      <Link className="underline" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}
