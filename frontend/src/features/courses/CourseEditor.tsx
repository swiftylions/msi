import { type FormEvent, useState } from 'react'
import { Link, useParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { CourseFields } from './CourseFields'
import { LessonManager } from './LessonManager'
import {
  type CourseDetails,
  type CourseState,
  FIELD_LABEL,
  STATUS_LABEL,
  valueLabel,
} from './types'

export function CourseEditor() {
  const { id = '' } = useParams()
  const { data, status, reload } = useLoad<CourseState>(`/api/my-courses/${encodeURIComponent(id)}`)
  if (!data) return <LoadState status={status} />
  return <Editor key={data.id} course={data} reload={reload} />
}

function Corrections({ changes }: { changes: CourseState['corrections'] }) {
  return (
    <section className="flex flex-col gap-2 rounded-lg border border-brand-violet/40 p-3 break-words">
      <h3 className="font-bold">اصلاحاتی که ادمین انجام داده</h3>
      {changes.map((c) => (
        <dl key={c.field} className="whitespace-pre-line">
          <dt className="font-bold">{FIELD_LABEL[c.field]}</dt>
          <dd className="line-through opacity-60">{valueLabel(c.before)}</dd>
          <dd>{valueLabel(c.after)}</dd>
        </dl>
      ))}
    </section>
  )
}

function Editor({ course, reload }: { course: CourseState; reload: () => void }) {
  const [details, setDetails] = useState<CourseDetails>(course.details)
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const editable = course.status === 'DRAFT' || course.status === 'REJECTED'

  async function run(submitAfterSave: boolean) {
    setBusy(true)
    setMessage('')
    try {
      const saved = await send('PUT', `/api/courses/${course.id}`, details)
      if (saved.status !== 204) return setMessage('ذخیره نشد. مقدارها را بررسی کنید.')
      if (!submitAfterSave) return setMessage('ذخیره شد.')
      const res = await send('POST', `/api/my-courses/${course.id}/submit`)
      if (res.status === 422) return setMessage('برای ارسال، توضیحات و دست‌کم یک درس لازم است و همه‌ی درس‌ها باید ویدیو داشته باشند.')
      if (res.status !== 204) return setMessage('ارسال نشد. دوباره امتحان کنید.')
      reload()
    } catch {
      setMessage('خطایی رخ داد. دوباره امتحان کنید.')
    } finally {
      setBusy(false)
    }
  }

  const save = (event: FormEvent) => {
    event.preventDefault()
    return run(false)
  }

  return (
    <div className="flex w-full max-w-md flex-col gap-3 text-right">
      <p>وضعیت: <strong>{STATUS_LABEL[course.status]}</strong></p>
      {course.reviewNote && (
        <p role="note" className="rounded-lg bg-brand-sky/20 p-3">
          <strong>توضیح ادمین: </strong>
          {course.reviewNote}
        </p>
      )}
      {course.corrections.length > 0 && <Corrections changes={course.corrections} />}
      <form id="course-form" onSubmit={save}>
        <fieldset disabled={!editable} className="flex flex-col gap-3">
          <CourseFields value={details} onChange={setDetails} />
        </fieldset>
      </form>
      <LessonManager courseId={course.id} lessons={course.lessons} editable={editable} reload={reload} />
      {message && <p role="status">{message}</p>}
      {editable && (
        <div className="flex gap-2">
          <button type="submit" form="course-form" className={BUTTON} disabled={busy}>ذخیره</button>
          <button type="button" className={BUTTON} disabled={busy} onClick={() => run(true)}>
            ارسال برای بررسی
          </button>
        </div>
      )}
      <Link className="underline" to="/account/courses/uploaded">بازگشت به دوره‌های من</Link>
    </div>
  )
}
