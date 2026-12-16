import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { coverUrl } from '../courses/cover'
import { CourseFields } from '../courses/CourseFields'
import { GoalList } from '../courses/GoalList'
import { LessonList } from '../courses/LessonList'
import { TopicList } from '../courses/TopicPicker'
import { type CourseDetails, type CourseState, LEVEL_LABEL, tierSuffix, TYPE_LABEL } from '../courses/types'

export function ReviewQueue() {
  const { data, status, reload } = useLoad<CourseState[]>('/api/admin/reviews')
  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">دوره‌های در انتظار بررسی</h2>
      {data.length === 0 && <p>موردی نیست.</p>}
      {data.map((course) => <ReviewItem key={course.id} course={course} done={reload} />)}
      <Link className="underline" to="/">صفحه‌ی اصلی</Link>
    </section>
  )
}

function ReviewItem({ course, done }: { course: CourseState; done: () => void }) {
  const [note, setNote] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [edited, setEdited] = useState<CourseDetails>()
  const changed = edited !== undefined && JSON.stringify(edited) !== JSON.stringify(course.details)
  const { title, topics, type, level, tier, description } = course.details

  async function decide(action: 'approve' | 'request-changes' | 'reject') {
    if (action === 'reject' && !window.confirm('رد دائمی است و مدرس نمی‌تواند همین دوره را دوباره بفرستد. رد شود؟')) return
    setBusy(true)
    setError('')
    try {
      const body = action !== 'approve' ? { note } : changed ? { course: edited, note } : { note }
      const res = await send('POST', `/api/admin/reviews/${course.id}/${action}`, body)
      if (res.status === 204 || res.status === 409) return done()
      if (res.status === 403) return setError('دوره‌ی خودتان را مدیر دیگر یا مالک سایت بررسی می‌کند.')
      if (res.status === 400 || res.status === 422) return setError('مقدارها، رده‌ی دوره و توضیح را بررسی کنید.')
      setError('انجام نشد.')
    } catch {
      setError('انجام نشد.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <article className="flex flex-col gap-2 rounded-lg border border-brand-moss/20 p-3 break-words">
      <h3 className="font-bold">{title}</h3>
      {course.cover && <img className="aspect-video w-full rounded-lg object-cover" src={coverUrl(course.id, course.cover)} alt="" />}
      <p className="text-sm text-brand-violet">{TYPE_LABEL[type]}، {LEVEL_LABEL[level]}{tierSuffix(tier)}</p>
      <TopicList names={topics} />
      <p className="whitespace-pre-line">{description}</p>
      <GoalList details={course.details} name="outcomes" />
      <GoalList details={course.details} name="requirements" />
      <GoalList details={course.details} name="audience" />
      <LessonList chapters={course.chapters} />
      <button type="button" className="self-start underline"
        onClick={() => setEdited(edited ? undefined : course.details)}>
        {edited ? 'انصراف از اصلاح' : 'اصلاح توسط ادمین'}
      </button>
      {edited && <CourseFields value={edited} onChange={setEdited} />}
      <label>
        توضیح برای مدرس
        <input className={INPUT} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <div className="flex flex-wrap gap-2">
        <button type="button" className={BUTTON} disabled={busy || (changed && !note.trim())}
          onClick={() => decide('approve')}>
          {changed ? 'اصلاح و انتشار' : 'تأیید'}
        </button>
        <button type="button" className={BUTTON} disabled={busy || !note.trim()}
          onClick={() => decide('request-changes')}>
          برگشت برای اصلاح
        </button>
        <button type="button" className="underline text-brand-red disabled:opacity-50" disabled={busy || !note.trim()}
          onClick={() => decide('reject')}>
          رد دائمی
        </button>
      </div>
    </article>
  )
}
