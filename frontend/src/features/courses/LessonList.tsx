import { VideoPlayer } from '../../shared/VideoPlayer'
import { clock } from './duration'
import type { Chapter } from './types'

/** The owner's and reviewer's read-only view: every chapter with its videos. */
export function LessonList({ chapters }: { chapters: Chapter[] }) {
  return (
    <div className="flex flex-col gap-3">
      {chapters.map((chapter) => (
        <section key={chapter.id} className="flex flex-col gap-2">
          <h4 className="font-bold break-words">{chapter.title}</h4>
          <ol className="flex list-inside list-decimal flex-col gap-2">
            {chapter.lessons.map((lesson) => (
              <li key={lesson.id} className="rounded-2xl border border-brand-moss/20 p-3 break-words">
                <strong>{lesson.title}</strong>
                {lesson.durationSeconds && <span className="mr-2 text-sm">{clock(lesson.durationSeconds)}</span>}
                {lesson.preview && <span className="mr-2 text-sm text-brand-violet">پیش‌نمایش رایگان</span>}
                {lesson.videoName ? (
                  <>
                    <p className="text-sm"><bdi>{lesson.videoName}</bdi></p>
                    <VideoPlayer key={`${lesson.id}-${lesson.videoBytes}`} className="aspect-video w-full rounded bg-black"
                      controls preload="none" src={`/api/lessons/${lesson.id}/video`} />
                  </>
                ) : (
                  <p className="text-sm text-brand-red">هنوز ویدیو ندارد.</p>
                )}
              </li>
            ))}
          </ol>
        </section>
      ))}
    </div>
  )
}
