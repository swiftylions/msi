import { type FormEvent, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'
import { type CourseState, STATUS_LABEL } from './types'

type DeletionNotice = { courseId: string; courseTitle: string; deletedAt: string; purgeAt: string; daysRemaining: number; message: string; ownerEditAllowedAfterRestore: boolean }

export function MyCourses() {
  const { data, status, reload } = useLoad<CourseState[]>('/api/my-courses')
  const { data: deletionNotices, reload: reloadNotices } = useLoad<DeletionNotice[]>('/api/my-courses/deletion-notices')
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

  async function softDelete(course: CourseState) {
    if (!window.confirm(`دوره «${course.details.title}» به‌صورت نرم حذف شود؟`)) return
    setDeletingId(course.id)
    setError('')
    try {
      const response = await send('DELETE', `/api/courses/${course.id}`)
      if (response.status === 204) {
        showToast('به سطل منتقل شد. برای حذف دائمی به سطل بروید')
        reload()
        reloadNotices()
      }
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
      <div className="flex items-center justify-between gap-3">\n        <h2 className="text-xl font-bold">دوره‌های من</h2>\n        <Link className="underline" to="/account/courses/trash">سطل زباله‌ی من</Link>\n      </div>
      {deletionNotices && deletionNotices.length > 0 && (
        <section aria-label="پیام‌های مربوط به دوره‌های حذف‌شده" className="flex flex-col gap-2 rounded-xl border border-brand-red/30 p-3">
          <h3 className="font-bold">پیام‌های مربوط به دوره‌های حذف‌شده</h3>
          {deletionNotices.map((notice) => (
            <article key={notice.courseId} className="rounded-lg bg-brand-sky/15 p-3">
              <p className="font-bold">{notice.courseTitle}</p>
              <p className="whitespace-pre-line text-sm">{notice.message}</p>
              <p className="mt-2 text-sm text-brand-red">
                تا حذف دائمی: {notice.daysRemaining.toLocaleString('fa')} روز
              </p>
              <p className="text-xs opacity-70">
                حذف دائمی پس از: {new Date(notice.purgeAt).toLocaleString('fa-IR')}
              </p>
              <p className="text-xs opacity-70">
                {notice.ownerEditAllowedAfterRestore
                  ? 'در صورت بازیابی توسط Staff، امکان اصلاح و ارسال مجدد دارید.'
                  : 'در صورت بازیابی، اجازه‌ی ویرایش این دوره داده نخواهد شد.'}
              </p>
            </article>
          ))}
        </section>
      )}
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
