import { type FormEvent, useState } from 'react'
import { send } from '../../shared/api'
import { BUTTON, INPUT } from '../../shared/styles'
import { LessonList } from './LessonList'
import type { Lesson } from './types'
import { uploadVideo } from './upload'

const UPLOAD_ERRORS: Record<number, string> = {
  409: 'دوره قفل است.',
  413: 'حجم فایل بیشتر از حد مجاز است.',
  415: 'فقط فایل MP4 پذیرفته می‌شود.',
}

export function LessonManager({ courseId, lessons, editable, reload }: {
  courseId: string
  lessons: Lesson[]
  editable: boolean
  reload: () => void
}) {
  const [title, setTitle] = useState('')
  const [progress, setProgress] = useState<{ id: string; percent: number }>()
  const [error, setError] = useState('')
  const base = `/api/courses/${courseId}/lessons`

  async function add(event: FormEvent) {
    event.preventDefault()
    setError('')
    try {
      const res = await send('POST', base, { title })
      if (res.status !== 201) return setError('درس اضافه نشد.')
      setTitle('')
      reload()
    } catch {
      setError('درس اضافه نشد.')
    }
  }

  async function remove(lesson: Lesson) {
    if (!window.confirm(`درس «${lesson.title}» و ویدیوی آن حذف شود؟`)) return
    setError('')
    try {
      const res = await send('DELETE', `${base}/${lesson.id}`)
      if (res.status !== 204) return setError('حذف نشد.')
      reload()
    } catch {
      setError('حذف نشد.')
    }
  }

  async function upload(lesson: Lesson, file: File) {
    setError('')
    setProgress({ id: lesson.id, percent: 0 })
    try {
      const status = await uploadVideo(`${base}/${lesson.id}/video`, file, (percent) =>
        setProgress({ id: lesson.id, percent }),
      )
      if (status !== 204) setError(UPLOAD_ERRORS[status] ?? 'آپلود ناموفق بود. دوباره امتحان کنید.')
      else reload()
    } catch {
      setError('آپلود ناموفق بود. دوباره امتحان کنید.')
    } finally {
      setProgress(undefined)
    }
  }

  return (
    <section className="flex flex-col gap-3">
      <h3 className="font-bold">درس‌ها</h3>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <LessonList
        lessons={lessons}
        actions={editable ? (lesson) => (
          <div className="mt-2 flex flex-col gap-2">
            <label className="text-sm">
              {lesson.videoName ? 'جایگزینی ویدیو' : 'انتخاب ویدیو'} (MP4)
              <input type="file" accept="video/mp4" disabled={progress !== undefined}
                onChange={(e) => {
                  const file = e.target.files?.[0]
                  e.target.value = ''
                  if (file) upload(lesson, file)
                }} />
            </label>
            {progress?.id === lesson.id && (
              <progress className="w-full" max={100} value={progress.percent} aria-label="پیشرفت آپلود" />
            )}
            <button type="button" className="self-start text-sm text-brand-red underline"
              disabled={progress !== undefined} onClick={() => remove(lesson)}>
              حذف درس
            </button>
          </div>
        ) : undefined}
      />
      {editable && (
        <form onSubmit={add} className="flex items-end gap-2">
          <label className="flex-1">
            عنوان درس جدید
            <input className={INPUT} required maxLength={120} value={title} onChange={(e) => setTitle(e.target.value)} />
          </label>
          <button type="submit" className={BUTTON}>افزودن</button>
        </form>
      )}
    </section>
  )
}
