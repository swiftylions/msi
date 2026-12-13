import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { type CourseState, STATUS_LABEL } from './types'

export function MyCourses() {
  const { data, status, reload } = useLoad<CourseState[]>('/api/my-courses')
  const [title, setTitle] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [deletingId, setDeletingId] = useState<string>()
  const navigate = useNavigate()

  async function create(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const res = await send('POST', '/api/courses', {
        title, topics: [], type: 'SHORT', level: 'BEGINNER', tier: null, description: '',
      })
      if (res.status !== 201) return setError('دوره ساخته نشد.')
      const { id } = await res.json()
      navigate(`/account/courses/uploaded/${id}`)
    } catch {
      setError('خطایی رخ داد. دوباره امتحان کنید.')
    } finally {
      setBusy(false)
    }
  }

  async function softDelete(course: CourseState) {
    if (!window.confirm(`دوره «${course.details.title}» به‌صورت نرم حذف شود؟`)) return
    setDeletingId(course.id)
    setError('')
    try {
      const response = await send('DELETE', `/api/courses/${course.id}`)
      if (response.status === 204) reload()
      else setError('حذف دوره انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setDeletingId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-md flex-col gap-4 text-right">
      <h2 className="text-xl font-bold">دوره‌های من</h2>
      {data.length === 0 && <p>هنوز دوره‌ای نساخته‌اید.</p>}
      <ul className="flex flex-col gap-2">
        {data.map((c) => (
          <li key={c.id} className="rounded-lg border border-brand-moss/20 p-3">
            <Link className="underline" to={`/account/courses/uploaded/${c.id}`}>{c.details.title}</Link>
            <span className="mr-2 text-sm text-brand-violet">{STATUS_LABEL[c.status]}</span>
            <button type="button" className="mr-3 text-sm text-brand-red underline disabled:opacity-50"
              disabled={deletingId === c.id} onClick={() => softDelete(c)}>حذف نرم</button>
            {c.reviewNote && <span className="mr-2 text-sm">· پیام ادمین دارد</span>}
          </li>
        ))}
      </ul>
      <form onSubmit={create} className="flex flex-col gap-3">
        <h3 className="font-bold">دوره‌ی جدید</h3>
        <label>
          عنوان دوره
          <input className={INPUT} required maxLength={120} value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <button type="submit" className={BUTTON} disabled={busy}>شروع ساخت دوره</button>
      </form>
      <Link className="underline" to="/">صفحه‌ی اصلی</Link>
    </section>
  )
}
