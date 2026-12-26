import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { PriceStep } from '../pricing/PriceStep'
import { coverUrl } from './cover'
import { AboutFields, BasicFields } from './CourseFields'
import { CoverField } from './CoverField'
import { GoalList } from './GoalList'
import { LessonManager } from './LessonManager'
import { TopicList } from './TopicPicker'
import {
  type CourseDetails,
  type CourseState,
  FIELD_LABEL,
  LEVEL_LABEL,
  STATUS_LABEL,
  tierSuffix,
  TYPE_LABEL,
  valueLabel,
} from './types'

const STEPS = ['اطلاعات پایه', 'توضیحات', 'درس‌ها', 'قیمت', 'بازبینی و ارسال']

export function CourseEditor({ staff = false }: { staff?: boolean }) {
  const { id = '' } = useParams()
  const { data, status, reload } = useLoad<CourseState>(
    staff ? `/api/admin/courses/${encodeURIComponent(id)}/state` : `/api/my-courses/${encodeURIComponent(id)}`)
  if (!data) return <LoadState status={status} />
  return <Wizard key={data.id} course={data} reload={reload} staff={staff} />
}

/** ADMIN and OWNER open any course here, also after it is published. */
export function StaffCourseEditor() {
  return <CourseEditor staff />
}

function Corrections({ changes }: { changes: CourseState['corrections'] }) {
  return (
    <section className="flex flex-col gap-2 rounded-2xl border border-brand-violet/40 p-3 break-words">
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

/** One step per screen. Leaving a step saves what was typed. */
function Wizard({ course, reload, staff }: { course: CourseState; reload: () => void; staff: boolean }) {
  const [details, setDetails] = useState<CourseDetails>(course.details)
  const [saved, setSaved] = useState(() => JSON.stringify(course.details))
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const [params, setParams] = useSearchParams()
  const step = Math.min(Math.max(Number(params.get('step')) || 1, 1), STEPS.length)
  const suspended = course.suspensionMessage !== null
  // Staff change a course in any state; the owner only while it is a draft or sent back.
  const editable = staff || (!suspended && (course.status === 'DRAFT' || course.status === 'NEEDS_CHANGES'))

  async function save() {
    const current = JSON.stringify(details)
    if (!editable || current === saved) return true
    const res = await send('PUT', `/api/courses/${course.id}`, details)
    if (res.status !== 204) {
      setMessage(res.status >= 500
        ? 'ذخیره نشد؛ سرور خطا داد. کمی بعد دوباره امتحان کنید.'
        : 'ذخیره نشد. عنوان نباید خالی باشد، دسته‌بندی‌ها باید از فهرست باشند و هر فهرست حداکثر ۱۰ مورد ۲۰۰ نویسه‌ای دارد.')
      return false
    }
    setSaved(current)
    return true
  }

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setMessage('')
    try {
      await action()
    } catch {
      setMessage('خطایی رخ داد. دوباره امتحان کنید.')
    } finally {
      setBusy(false)
    }
  }

  const goTo = (target: number) =>
    run(async () => {
      if (await save()) setParams({ step: String(target) })
    })

  const submit = () =>
    run(async () => {
      if (!(await save())) return
      const res = await send('POST', `/api/my-courses/${course.id}/submit`)
      if (res.status === 422) {
        return setMessage('برای ارسال، پروفایل (نام کامل)، تصویر کاور، رده، توضیحات، دسته‌بندی و دست‌کم یک درس لازم است و همه‌ی درس‌ها باید ویدیو داشته باشند.')
      }
      if (res.status !== 204) return setMessage('ارسال نشد. دوباره امتحان کنید.')
      reload()
    })

  const lessons = course.chapters.flatMap((c) => c.lessons)
  // Every step stays mounted, so an upload keeps its progress while you move around.
  const panel = (n: number) => ({ hidden: step !== n, className: step === n ? 'flex flex-col gap-3' : 'hidden' })

  return (
    <div className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <p>وضعیت: <strong>{STATUS_LABEL[course.status]}</strong>{course.archived && ' (بایگانی‌شده)'}</p>
      {course.chapters.some((c) => c.lessons.some((l) => l.videoName)) && (
        <Link className="self-start link" to={`/courses/${course.id}`}>تماشای دوره</Link>
      )}
      {suspended && (
        <p role="alert" className="rounded-2xl border border-brand-red/40 p-3">
          <strong className="text-brand-red">دوره توقیف شده و قابل تغییر نیست. </strong>
          {course.suspensionMessage}
        </p>
      )}
      {course.reviewNote && (
        <p role="note" className="rounded-2xl bg-brand-sky/20 p-3">
          <strong>توضیح ادمین: </strong>
          {course.reviewNote}
        </p>
      )}
      {course.corrections.length > 0 && <Corrections changes={course.corrections} />}

      <nav aria-label="مراحل">
        <ol className="flex flex-wrap gap-2">
          {STEPS.map((label, i) => (
            <li key={label}>
              <button type="button" disabled={busy} aria-current={step === i + 1 ? 'step' : undefined}
                className="rounded-full border border-brand-moss/30 px-3 py-1 aria-[current=step]:bg-brand-moss aria-[current=step]:text-white"
                onClick={() => goTo(i + 1)}>
                {(i + 1).toLocaleString('fa')}. {label}
              </button>
            </li>
          ))}
        </ol>
      </nav>

      <section {...panel(1)}>
        <fieldset disabled={!editable} className="flex flex-col gap-3">
          <BasicFields value={details} onChange={setDetails} />
        </fieldset>
        <CoverField courseId={course.id} cover={course.cover} editable={editable} reload={reload} />
      </section>
      <section {...panel(2)}>
        <fieldset disabled={!editable} className="flex flex-col gap-3">
          <AboutFields value={details} onChange={setDetails} />
        </fieldset>
      </section>
      <section {...panel(3)}>
        <LessonManager courseId={course.id} chapters={course.chapters} editable={editable} reload={reload} />
      </section>
      <section {...panel(4)}>
        {staff
          ? <p className="rounded-2xl border border-brand-moss/20 p-3">قیمت را فقط صاحب دوره تغییر می‌دهد.</p>
          : <PriceStep courseId={course.id} locked={suspended} />}
      </section>
      <section {...panel(5)}>
        <dl className="flex flex-col gap-2 rounded-2xl border border-brand-moss/20 p-4 break-words">
          <dt className="font-bold">{details.title}</dt>
          <dd>
            {course.cover
              ? <img className="aspect-video w-full rounded-2xl object-cover" src={coverUrl(course.id, course.cover)} alt="" />
              : 'بدون کاور'}
          </dd>
          <dd>{TYPE_LABEL[details.type]}، {LEVEL_LABEL[details.level]}{tierSuffix(details.tier)}</dd>
          <dd>{details.topics.length > 0 ? <TopicList names={details.topics} /> : 'بدون دسته‌بندی'}</dd>
          <dd className="whitespace-pre-line">{details.description || 'بدون توضیحات'}</dd>
          <dd className="flex flex-col gap-2">
            <GoalList details={details} name="outcomes" />
            <GoalList details={details} name="requirements" />
            <GoalList details={details} name="audience" />
          </dd>
          <dd>
            {course.chapters.length.toLocaleString('fa')} فصل،{' '}
            {lessons.length.toLocaleString('fa')} درس،{' '}
            {lessons.filter((l) => l.videoName).length.toLocaleString('fa')} ویدیو،{' '}
            {lessons.filter((l) => l.preview).length.toLocaleString('fa')} پیش‌نمایش رایگان
          </dd>
        </dl>
        {editable && !staff && (
          <button type="button" className={BUTTON} disabled={busy} onClick={submit}>ارسال برای بررسی</button>
        )}
        {staff && <p className="text-sm opacity-80">تغییرها با «ذخیره و بعدی» همان لحظه روی دوره اعمال می‌شود.</p>}
      </section>

      {message && <p role="alert" className="text-brand-red">{message}</p>}
      <div className="flex justify-between">
        <button type="button" className={BUTTON} disabled={busy || step === 1} onClick={() => goTo(step - 1)}>
          قبلی
        </button>
        <button type="button" className={BUTTON} disabled={busy || step === STEPS.length} onClick={() => goTo(step + 1)}>
          {editable ? 'ذخیره و بعدی' : 'بعدی'}
        </button>
      </div>
      {staff
        ? <Link className="link" to="/admin/courses">بازگشت به مدیریت دوره‌ها</Link>
        : <Link className="link" to="/account/courses/uploaded">بازگشت به دوره‌های من</Link>}
    </div>
  )
}
