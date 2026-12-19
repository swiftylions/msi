import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { send } from '../../shared/api'
import type { LearnCourse, LearnLesson } from './types'

/** How often the position is saved while playing, per the build spec. */
const SAVE_EVERY_SECONDS = 15

type Video = Pick<ComponentProps<'video'>, 'onLoadedMetadata' | 'onTimeUpdate' | 'onPause' | 'onEnded'>

/**
 * Where the student is in a course they own: resumes a lesson where it was left, saves the position while it
 * plays, and counts finished lessons. `course` is undefined until we know the student owns the course.
 */
export function useProgress(course: LearnCourse | undefined) {
  const [seen, setSeen] = useState<Record<string, { position: number; completed: boolean }>>({})
  const [error, setError] = useState('')
  const saved = useRef(0)

  useEffect(() => {
    const all = course?.chapters.flatMap((c) => c.lessons) ?? []
    setSeen(Object.fromEntries(all.map((l) => [l.id, { position: l.positionSeconds, completed: l.completed }])))
  }, [course])

  async function save(lesson: LearnLesson, seconds: number, ended = false) {
    const position = Math.floor(seconds)
    saved.current = position
    try {
      const response = await send('PUT', `/api/learn/${course!.id}/lessons/${lesson.id}/progress`,
        { positionSeconds: position, ended })
      if (response.status !== 204) return setError('پیشرفت ذخیره نشد.')
      setError('')
      setSeen((old) => ({ ...old, [lesson.id]: { position, completed: old[lesson.id]?.completed || ended } }))
    } catch {
      setError('پیشرفت ذخیره نشد.')
    }
  }

  /** The handlers for the player of one lesson. */
  function videoProps(lesson: LearnLesson): Video {
    return {
      onLoadedMetadata: (e) => {
        const position = seen[lesson.id]?.position ?? lesson.positionSeconds
        // A lesson left at its very end starts over.
        if (position < (lesson.durationSeconds ?? Infinity) - 5) e.currentTarget.currentTime = position
        saved.current = position
      },
      onTimeUpdate: (e) => {
        if (Math.abs(e.currentTarget.currentTime - saved.current) >= SAVE_EVERY_SECONDS) {
          void save(lesson, e.currentTarget.currentTime)
        }
      },
      onPause: (e) => { if (!e.currentTarget.ended) void save(lesson, e.currentTarget.currentTime) },
      onEnded: (e) => void save(lesson, e.currentTarget.currentTime, true),
    }
  }

  const completed = (lessonId: string) => seen[lessonId]?.completed === true
  const done = Object.values(seen).filter((s) => s.completed).length
  return { videoProps, completed, done, error }
}
