import { type ReactNode } from 'react'
import type { Lesson } from './types'

/** Lessons with their videos; `actions` adds the owner's controls. */
export function LessonList({ lessons, actions }: { lessons: Lesson[]; actions?: (lesson: Lesson) => ReactNode }) {
  return (
    <ol className="flex list-inside list-decimal flex-col gap-2">
      {lessons.map((lesson) => (
        <li key={lesson.id} className="rounded-lg border border-brand-moss/20 p-3 break-words">
          <strong>{lesson.title}</strong>
          {lesson.videoName ? (
            <>
              <p className="text-sm"><bdi>{lesson.videoName}</bdi></p>
              <video key={`${lesson.id}-${lesson.videoBytes}`} className="w-full rounded" controls preload="none"
                src={`/api/lessons/${lesson.id}/video`} />
            </>
          ) : (
            <p className="text-sm text-brand-red">هنوز ویدیو ندارد.</p>
          )}
          {actions?.(lesson)}
        </li>
      ))}
    </ol>
  )
}
