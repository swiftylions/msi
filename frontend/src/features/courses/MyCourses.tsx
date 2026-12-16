import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { changeVisibility } from './removal'
import { type CourseState, STATUS_LABEL } from './types'

const ACTION_LABEL = { trash: 'انتقال به سطل', archive: 'بایگانی', unarchive: 'خروج از بایگانی' }

export function MyCourses() {
  const { data, status, reload } = useLoad<CourseState[]>('/api/my-courses')
  const [title, setTitle] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [changingId, setChangingId] = useState<string>()
  const navigate = useNavigate()

  async function create(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const res = await send('POST', '/api/courses', {
        title, topics: [], type: 'SHORT', level: 'BEGINNER', tier: null, description: '',
        outcomes: [], requirements: [], audience: [],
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

  async function change(action: 'trash' | 'archive' | 'unarchive', course: CourseState) {
    setChangingId(course.id)
    setError('')
    const problem = await changeVisibility(action, course.id, course.details.title)
    if (problem) setError(problem)
    else if (problem === '') reload()
    setChangingId(undefined)
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-md flex-col gap-4 text-start">
      <div className="flex items-center justify-between gap-3">
        <h2 className="text-xl font-bold">دوره‌های من</h2>
        <Link className="underline" to="/account/courses/trash">سطل زباله‌ی من</Link>
      </div>
      {data.length === 0 && <p>هنوز دوره‌ای نساخته‌اید.</p>}
      <ul className="flex flex-col gap-2">
        {data.map((c) => {
          const action = c.archived ? 'unarchive' : c.everPublished ? 'archive' : 'trash'
          return (
            <li key={c.id} className="rounded-lg border border-brand-moss/20 p-3">
              <Link className="underline" to={`/account/courses/uploaded/${c.id}`}>{c.details.title}</Link>
              <span className="mr-2 text-sm text-brand-violet">{STATUS_LABEL[c.status]}</span>
              {c.archived && <span className="mr-2 text-sm">· بایگانی‌شده</span>}
              {c.reviewNote && <span className="mr-2 text-sm">· پیام ادمین دارد</span>}
              {c.suspensionMessage === null ? (
                <button type="button" className="mr-3 text-sm text-brand-red underline disabled:opacity-50"
                  disabled={changingId === c.id} onClick={() => change(action, c)}>{ACTION_LABEL[action]}</button>
              ) : (
                <p className="mt-2 rounded-lg bg-brand-sky/15 p-2 text-sm">
                  <strong className="text-brand-red">توقیف‌شده: </strong>{c.suspensionMessage}
                </p>
              )}
            </li>
          )
        })}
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
