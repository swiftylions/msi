import { VideoPlayer } from '../../shared/VideoPlayer'
import { useRef, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { clock } from '../courses/duration'
import type { LearnCourse, LearnLesson } from './types'

/** How often the position is saved while playing, per the build spec. */
const SAVE_EVERY_SECONDS = 15

export function LearnPage() {
  const { id = '' } = useParams()
  const { data, status } = useLoad<LearnCourse>(`/api/learn/${encodeURIComponent(id)}`)
  useTitle(data?.title)
  if (!data) return <LoadState status={status} />
  return <Player key={data.id} course={data} />
}

function Player({ course }: { course: LearnCourse }) {
  const all = course.chapters.flatMap((c) => c.lessons)
  // A lesson chosen on the course page wins over where the student left off.
  const [params] = useSearchParams()
  const asked = params.get('lesson')
  const [playing, setPlaying] = useState(all.some((l) => l.id === asked) ? asked : course.resumeLessonId)
  // What the server knows, updated as we save, so switching lessons resumes correctly.
  const [seen, setSeen] = useState<Record<string, { position: number; completed: boolean }>>(() =>
    Object.fromEntries(all.map((l) => [l.id, { position: l.positionSeconds, completed: l.completed }])))
  const [error, setError] = useState('')
  const saved = useRef(0)
  const lesson = all.find((l) => l.id === playing)
  const base = `/api/learn/${course.id}`

  async function save(target: LearnLesson, seconds: number, ended = false) {
    const position = Math.floor(seconds)
    saved.current = position
    try {
      const response = await send('PUT', `${base}/lessons/${target.id}/progress`, { positionSeconds: position, ended })
      if (response.status !== 204) return setError('پیشرفت ذخیره نشد.')
      setError('')
      setSeen((old) => ({ ...old, [target.id]: { position, completed: old[target.id]?.completed || ended } }))
    } catch {
      setError('پیشرفت ذخیره نشد.')
    }
  }

  function resume(video: HTMLVideoElement, target: LearnLesson) {
    const position = seen[target.id]?.position ?? 0
    // A lesson left at its very end starts over.
    if (position < (target.durationSeconds ?? Infinity) - 5) video.currentTime = position
    saved.current = position
  }

  const done = all.filter((l) => seen[l.id]?.completed).length

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-start break-words">
      <h2 className="text-2xl font-bold">{course.title}</h2>
      <p className="text-sm">
        {done.toLocaleString('fa')} از {all.length.toLocaleString('fa')} درس تمام شده
      </p>
      <div className="aspect-video w-full overflow-hidden rounded-2xl bg-black">
        {lesson && (
          <VideoPlayer key={lesson.id} className="h-full w-full" controls aria-label={lesson.title}
            poster={course.cover ? `${base}/cover?v=${course.cover}` : undefined}
            src={`${base}/lessons/${lesson.id}/video`}
            onLoadedMetadata={(e) => resume(e.currentTarget, lesson)}
            onTimeUpdate={(e) => {
              if (Math.abs(e.currentTarget.currentTime - saved.current) >= SAVE_EVERY_SECONDS) {
                void save(lesson, e.currentTarget.currentTime)
              }
            }}
            onPause={(e) => { if (!e.currentTarget.ended) void save(lesson, e.currentTarget.currentTime) }}
            onEnded={(e) => void save(lesson, e.currentTarget.currentTime, true)} />
        )}
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {course.chapters.map((chapter, i) => (
        <section key={i} className="rounded-xl border border-brand-moss/20">
          <h3 className="bg-brand-sky/15 p-3 font-bold">{chapter.title}</h3>
          <ol>
            {chapter.lessons.map((l) => (
              <li key={l.id} className="border-t border-brand-moss/10">
                <button type="button" aria-current={playing === l.id} onClick={() => setPlaying(l.id)}
                  className="flex w-full items-center gap-2 px-3 py-2 text-start aria-[current=true]:bg-brand-moss/10">
                  <span className="w-5 shrink-0 text-brand-moss">{seen[l.id]?.completed ? '✓' : ''}</span>
                  <span className="min-w-0 flex-1">{l.title}</span>
                  {l.durationSeconds && <span className="text-sm opacity-70">{clock(l.durationSeconds)}</span>}
                </button>
              </li>
            ))}
          </ol>
        </section>
      ))}
      <Link className="link" to="/account/courses/purchased">دوره‌های خریداری‌شده</Link>
    </article>
  )
}
