import { VideoPlayer } from '../../shared/VideoPlayer'
import { closestCenter, DndContext, type DragEndEvent, KeyboardSensor, PointerSensor, useSensor, useSensors } from '@dnd-kit/core'
import { SortableContext, sortableKeyboardCoordinates, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { useState } from 'react'
import { send } from '../../shared/api'
import { INPUT } from '../../shared/styles'
import { clock, total } from './duration'
import { LessonList } from './LessonList'
import { flatten, type Item, move, regroup } from './outline'
import type { Chapter, Lesson } from './types'
import { uploadVideo } from './upload'

const UPLOAD_ERRORS: Record<number, string> = {
  409: 'دوره قفل است.',
  413: 'حجم فایل بیشتر از حد مجاز است.',
  415: 'فقط فایل MP4 پذیرفته می‌شود.',
  502: 'آروان پاسخ نداد. دوباره امتحان کنید.',
  503: 'ذخیره‌ساز ویدیو (آروان) تنظیم نشده است؛ ویدیو جایی ذخیره نشد.',
}
const FAILED = 'انجام نشد. دوباره امتحان کنید.'

const titleFrom = (fileName: string) => fileName.replace(/\.mp4$/i, '').replaceAll('_', ' ').trim().slice(0, 120) || 'درس'

export function LessonManager({ courseId, chapters, editable, reload }: {
  courseId: string
  chapters: Chapter[]
  editable: boolean
  reload: () => void
}) {
  const [progress, setProgress] = useState<{ name: string; percent: number }>()
  const [errors, setErrors] = useState<string[]>([])
  // The order just dropped, shown until the server's answer arrives.
  const [dropped, setDropped] = useState<{ base: Chapter[]; outline: Chapter[] }>()
  const outline = dropped?.base === chapters ? dropped.outline : chapters
  const items = flatten(outline)
  const busy = progress !== undefined
  const course = `/api/courses/${courseId}`
  const base = `${course}/lessons`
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

  /** Each chosen file becomes a lesson, uploaded one after another. Without a chapter, the last one gets them. */
  const addFiles = (files: File[], chapterId?: string) =>
    run(async () => {
      for (const file of files) {
        const res = await send('POST', base, { title: titleFrom(file.name), chapterId })
        if (res.status !== 201) throw new Error(`lesson: ${res.status}`)
        const { id } = await res.json()
        await upload(id, file)
      }
    })

  const change = (method: 'POST' | 'PUT' | 'DELETE', url: string, body?: object) =>
    run(async () => {
      const res = await send(method, url, body)
      if (res.status !== 204 && res.status !== 201) setErrors([FAILED])
    })

  function arrange(next: Chapter[]) {
    setDropped({ base: chapters, outline: next })
    change('PUT', `${course}/outline`, {
      chapters: next.map((c) => ({ id: c.id, lessonIds: c.lessons.map((l) => l.id) })),
    })
  }

  function reorder({ active, over }: DragEndEvent) {
    if (!over || active.id === over.id) return
    arrange(regroup(move(items, String(active.id), String(over.id))))
  }

  function swapChapters(index: number, other: number) {
    const next = [...outline]
    ;[next[index], next[other]] = [next[other], next[index]]
    arrange(next)
  }

  if (!editable) return <LessonList chapters={chapters} />

  let number = 0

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
        <span className="rounded-full bg-brand-moss px-4 py-2 text-white" aria-hidden="true">انتخاب فایل‌ها</span>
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
      {items.length > 2 && <p className="text-sm">دستگیره‌ی ⠿ را بکشید؛ درس را می‌توانید به فصل دیگر هم ببرید.</p>}

      <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={reorder}>
        <SortableContext items={items.map((item) => item.id)} strategy={verticalListSortingStrategy}>
          <ul className="flex flex-col gap-2">
            {items.map((item: Item) => {
              if (item.kind === 'chapter') {
                const { chapter } = item
                const index = outline.findIndex((c) => c.id === chapter.id)
                return (
                  <ChapterRow key={chapter.id} chapter={chapter} number={index + 1} busy={busy}
                    onUp={index > 0 ? () => swapChapters(index, index - 1) : undefined}
                    onDown={index < outline.length - 1 ? () => swapChapters(index, index + 1) : undefined}
                    onRename={(title) => change('PUT', `${course}/chapters/${chapter.id}`, { title })}
                    onRemove={() => change('DELETE', `${course}/chapters/${chapter.id}`)}
                    onAdd={(files) => addFiles(files, chapter.id)} />
                )
              }
              const { lesson } = item
              number += 1
              return (
                <SortableLesson key={lesson.id} lesson={lesson} number={number} busy={busy}
                  onChange={(title, preview) => change('PUT', `${base}/${lesson.id}`, { title, preview })}
                  onReplace={(file) => run(() => upload(lesson.id, file))}
                  onRemove={() => {
                    if (window.confirm(`درس «${lesson.title}» و ویدیوی آن حذف شود؟`)) {
                      change('DELETE', `${base}/${lesson.id}`)
                    }
                  }} />
              )
            })}
          </ul>
        </SortableContext>
      </DndContext>
      <button type="button" className="self-start link" disabled={busy}
        onClick={() => change('POST', `${course}/chapters`, {
          title: `فصل ${(outline.length + 1).toLocaleString('fa')}`,
        })}>
        + فصل جدید
      </button>
    </div>
  )
}

/** A chapter's title bar. It does not drag itself, but lessons can be dropped around it. */
function ChapterRow({ chapter, number, busy, onUp, onDown, onRename, onRemove, onAdd }: {
  chapter: Chapter
  number: number
  busy: boolean
  onUp?: () => void
  onDown?: () => void
  onRename: (title: string) => void
  onRemove: () => void
  onAdd: (files: File[]) => void
}) {
  const { setNodeRef, transform, transition } = useSortable({ id: chapter.id, disabled: { draggable: true } })
  const length = total(chapter.lessons)

  return (
    <li ref={setNodeRef} style={{ transform: CSS.Translate.toString(transform), transition }}
      className="mt-3 flex flex-col gap-2 rounded-2xl bg-brand-sky/20 p-3">
      <input className={`${INPUT} font-bold`} aria-label={`عنوان فصل ${number}`} maxLength={150}
        key={chapter.title} defaultValue={chapter.title}
        onBlur={(e) => {
          const title = e.target.value.trim()
          if (title && title !== chapter.title) onRename(title)
        }} />
      <div className="flex flex-wrap items-center gap-3 text-sm">
        <span>{chapter.lessons.length.toLocaleString('fa')} درس{length && `، ${length}`}</span>
        <label className="cursor-pointer link">
          افزودن ویدیو به این فصل
          <input type="file" accept="video/mp4" multiple className="sr-only" disabled={busy}
            onChange={(e) => {
              const files = [...(e.target.files ?? [])]
              e.target.value = ''
              if (files.length) onAdd(files)
            }} />
        </label>
        <button type="button" className="px-2 disabled:opacity-30" aria-label={`بالا بردن ${chapter.title}`} disabled={busy || !onUp}
          onClick={onUp}>↑</button>
        <button type="button" className="px-2 disabled:opacity-30" aria-label={`پایین بردن ${chapter.title}`} disabled={busy || !onDown}
          onClick={onDown}>↓</button>
        {chapter.lessons.length === 0 && (
          <button type="button" className="text-brand-red link" disabled={busy} onClick={onRemove}>حذف فصل</button>
        )}
      </div>
    </li>
  )
}

function SortableLesson({ lesson, number, busy, onChange, onReplace, onRemove }: {
  lesson: Lesson
  number: number
  busy: boolean
  onChange: (title: string, preview?: boolean) => void
  onReplace: (file: File) => void
  onRemove: () => void
}) {
  const { attributes, listeners, setNodeRef, transform, transition } = useSortable({ id: lesson.id, disabled: busy })
  const [watching, setWatching] = useState(false)

  return (
    <li ref={setNodeRef} style={{ transform: CSS.Translate.toString(transform), transition }}
      className="flex flex-col gap-2 rounded-2xl border border-brand-moss/20 bg-paper p-3">
      <div className="flex items-center gap-2">
        <button type="button" className="cursor-grab touch-none px-2 text-xl" aria-label={`جابه‌جایی ${lesson.title}`}
          {...attributes} {...listeners}>
          ⠿
        </button>
        <span>{number.toLocaleString('fa')}</span>
        <input className={INPUT} aria-label={`عنوان درس ${number}`} maxLength={120} defaultValue={lesson.title}
          onBlur={(e) => {
            const title = e.target.value.trim()
            if (title && title !== lesson.title) onChange(title)
          }} />
      </div>
      <div className="flex flex-wrap items-center gap-3 text-sm">
        {lesson.videoName ? <bdi>{lesson.videoName}</bdi> : <span className="text-brand-red">هنوز ویدیو ندارد.</span>}
        {lesson.videoName && (
          <button type="button" className="link" onClick={() => setWatching(!watching)}>
            {watching ? 'بستن' : 'تماشا'}
          </button>
        )}
        {lesson.durationSeconds && <span>{clock(lesson.durationSeconds)}</span>}
        <label className="flex items-center gap-1">
          <input type="checkbox" key={String(lesson.preview)} defaultChecked={lesson.preview} disabled={busy}
            onChange={(e) => onChange(lesson.title, e.target.checked)} />
          پیش‌نمایش رایگان
        </label>
        <label className="cursor-pointer link">
          {lesson.videoName ? 'جایگزینی ویدیو' : 'انتخاب ویدیو'}
          <input type="file" accept="video/mp4" className="sr-only" disabled={busy}
            onChange={(e) => {
              const file = e.target.files?.[0]
              e.target.value = ''
              if (file) onReplace(file)
            }} />
        </label>
        <button type="button" className="text-brand-red link" disabled={busy} onClick={onRemove}>حذف</button>
      </div>
      {watching && (
        <VideoPlayer key={lesson.videoBytes} className="aspect-video w-full rounded bg-black" controls
          src={`/api/lessons/${lesson.id}/video`} />
      )}
    </li>
  )
}
