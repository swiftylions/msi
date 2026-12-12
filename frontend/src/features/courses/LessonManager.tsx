import { closestCenter, DndContext, type DragEndEvent, KeyboardSensor, PointerSensor, useSensor, useSensors } from '@dnd-kit/core'
import { arrayMove, SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { useState } from 'react'
import { send } from '../../shared/api'
import { INPUT } from '../../shared/styles'
import { LessonList } from './LessonList'
import type { Lesson } from './types'
import { uploadVideo } from './upload'

const UPLOAD_ERRORS: Record<number, string> = {
  409: 'دوره قفل است.',
  413: 'حجم فایل بیشتر از حد مجاز است.',
  415: 'فقط فایل MP4 پذیرفته می‌شود.',
}
const FAILED = 'انجام نشد. دوباره امتحان کنید.'

const titleFrom = (fileName: string) => fileName.replace(/\.mp4$/i, '').replaceAll('_', ' ').trim().slice(0, 120) || 'درس'

export function LessonManager({ courseId, lessons, editable, reload }: {
  courseId: string
  lessons: Lesson[]
  editable: boolean
  reload: () => void
}) {
  const [progress, setProgress] = useState<{ name: string; percent: number }>()
  const [errors, setErrors] = useState<string[]>([])
  // The order just dropped, shown until the server's answer arrives.
  const [dropped, setDropped] = useState<{ base: Lesson[]; items: Lesson[] }>()
  const items = dropped?.base === lessons ? dropped.items : lessons
  const busy = progress !== undefined
  const base = `/api/courses/${courseId}/lessons`
  const sensors = useSensors(
    useSensor(PointerSensor),
    useSensor(KeyboardSensor, { coordinateGetter: sortableKeyboardCoordinates }),
  )

  async function upload(lessonId: string, file: File) {
    setProgress({ name: file.name, percent: 0 })
    const status = await uploadVideo(`${base}/${lessonId}/video`, file, (percent) =>
      setProgress({ name: file.name, percent }),
    )
    if (status !== 204) setErrors((all) => [...all, `${file.name}: ${UPLOAD_ERRORS[status] ?? 'آپلود ناموفق بود.'}`])
  }

  async function run(action: () => Promise<void>) {
    setErrors([])
    try {
      await action()
    } catch {
      setErrors((all) => [...all, FAILED])
    } finally {
      setProgress(undefined)
      reload()
    }
  }

  /** Each chosen file becomes a lesson, uploaded one after another. */
  const addFiles = (files: File[]) =>
    run(async () => {
      for (const file of files) {
        const res = await send('POST', base, { title: titleFrom(file.name) })
        if (res.status !== 201) throw new Error(`lesson: ${res.status}`)
        const { id } = await res.json()
        await upload(id, file)
      }
    })

  const change = (method: 'PUT' | 'DELETE', url: string, body?: object) =>
    run(async () => {
      const res = await send(method, url, body)
      if (res.status !== 204) setErrors([FAILED])
    })

  function reorder({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) return
    const from = items.findIndex((l) => l.id === active.id)
    const to = items.findIndex((l) => l.id === over.id)
    const next = arrayMove(items, from, to)
    setDropped({ base: lessons, items: next })
    change('PUT', `/api/courses/${courseId}/lesson-order`, { lessonIds: next.map((l) => l.id) })
  }

  if (!editable) return <LessonList lessons={lessons} />

  return (
    <div className="flex flex-col gap-3">
      <label
        className="flex cursor-pointer flex-col items-center gap-3 rounded-xl border-2 border-dashed border-brand-sky p-6 text-center focus-within:ring-2 focus-within:ring-brand-violet"
        onDragOver={(e) => e.preventDefault()}
        onDrop={(e) => {
          e.preventDefault()
          if (!busy) addFiles([...e.dataTransfer.files])
        }}>
        ویدیوها را اینجا بکشید و رها کنید، یا انتخاب کنید (MP4)
        <span className="rounded-lg bg-brand-moss px-4 py-2 text-white" aria-hidden="true">انتخاب فایل‌ها</span>
        <input type="file" accept="video/mp4" multiple disabled={busy} className="sr-only"
          onChange={(e) => {
            const files = [...(e.target.files ?? [])]
            e.target.value = ''
            if (files.length) addFiles(files)
          }} />
      </label>
      {progress && (
        <p role="status">
          در حال آپلود <bdi>{progress.name}</bdi>
          <progress className="w-full" max={100} value={progress.percent} aria-label="پیشرفت آپلود" />
        </p>
      )}
      {errors.map((error) => <p key={error} role="alert" className="text-brand-red">{error}</p>)}
      {items.length > 1 && <p className="text-sm">برای تغییر ترتیب، دستگیره‌ی ⠿ را بکشید.</p>}

      <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={reorder}>
        <SortableContext items={items.map((l) => l.id)} strategy={verticalListSortingStrategy}>
          <ol className="flex flex-col gap-2">
            {items.map((lesson, index) => (
              <SortableLesson key={lesson.id} lesson={lesson} number={index + 1} busy={busy}
                onRename={(title) => change('PUT', `${base}/${lesson.id}`, { title })}
                onReplace={(file) => run(() => upload(lesson.id, file))}
                onRemove={() => {
                  if (window.confirm(`درس «${lesson.title}» و ویدیوی آن حذف شود؟`)) {
                    change('DELETE', `${base}/${lesson.id}`)
                  }
                }} />
            ))}
          </ol>
        </SortableContext>
      </DndContext>
    </div>
  )
}

function SortableLesson({ lesson, number, busy, onRename, onReplace, onRemove }: {
  lesson: Lesson
  number: number
  busy: boolean
  onRename: (title: string) => void
  onReplace: (file: File) => void
  onRemove: () => void
}) {
  const { attributes, listeners, setNodeRef, transform, transition } = useSortable({ id: lesson.id, disabled: busy })
  const [watching, setWatching] = useState(false)

  return (
    <li ref={setNodeRef} style={{ transform: CSS.Translate.toString(transform), transition }}
      className="flex flex-col gap-2 rounded-lg border border-brand-moss/20 bg-white p-3">
      <div className="flex items-center gap-2">
        <button type="button" className="cursor-grab touch-none px-2 text-xl" aria-label={`جابه‌جایی ${lesson.title}`}
          {...attributes} {...listeners}>
          ⠿
        </button>
        <span>{number.toLocaleString('fa')}</span>
        <input className={INPUT} aria-label={`عنوان درس ${number}`} maxLength={120} defaultValue={lesson.title}
          onBlur={(e) => {
            const title = e.target.value.trim()
            if (title && title !== lesson.title) onRename(title)
          }} />
      </div>
      <div className="flex flex-wrap items-center gap-3 text-sm">
        {lesson.videoName ? <bdi>{lesson.videoName}</bdi> : <span className="text-brand-red">هنوز ویدیو ندارد.</span>}
        {lesson.videoName && (
          <button type="button" className="underline" onClick={() => setWatching(!watching)}>
            {watching ? 'بستن' : 'پیش‌نمایش'}
          </button>
        )}
        <label className="cursor-pointer underline">
          {lesson.videoName ? 'جایگزینی ویدیو' : 'انتخاب ویدیو'}
          <input type="file" accept="video/mp4" className="sr-only" disabled={busy}
            onChange={(e) => {
              const file = e.target.files?.[0]
              e.target.value = ''
              if (file) onReplace(file)
            }} />
        </label>
        <button type="button" className="text-brand-red underline" disabled={busy} onClick={onRemove}>حذف</button>
      </div>
      {watching && (
        <video key={lesson.videoBytes} className="w-full rounded" controls
          src={`/api/lessons/${lesson.id}/video`} />
      )}
    </li>
  )
}
