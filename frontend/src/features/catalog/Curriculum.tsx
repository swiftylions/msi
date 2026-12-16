import { useState } from 'react'
import { Link } from 'react-router'
import { INPUT } from '../../shared/styles'
import { clock, total } from '../courses/duration'
import type { PublicChapter, PublicLesson } from './types'

const fa = (n: number) => n.toLocaleString('fa')

const PlayIcon = () => (
  <svg className="size-5 shrink-0 text-brand-violet" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
    <path d="M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20Zm-2 14V8l6 4-6 4Z" />
  </svg>
)
const LockIcon = () => (
  <svg className="size-5 shrink-0 opacity-40" viewBox="0 0 24 24" fill="currentColor" role="img" aria-label="قفل">
    <path d="M17 9h-1V7a4 4 0 0 0-8 0v2H7a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1V10a1 1 0 0 0-1-1Zm-7-2a2 2 0 1 1 4 0v2h-4V7Z" />
  </svg>
)

/**
 * Chapters that open and close. Preview lessons can be played; the rest are locked until bought.
 * With `watchPath`, the viewer has the whole course and every lesson opens in the player.
 */
export function Curriculum({ chapters, playing, onPlay, watchPath }: {
  chapters: PublicChapter[]
  playing?: string
  onPlay: (lesson: PublicLesson) => void
  watchPath?: string
}) {
  const [open, setOpen] = useState(() => new Set([0]))
  const [query, setQuery] = useState('')
  const all = chapters.flatMap((c) => c.lessons)
  const allOpen = open.size === chapters.length
  const wanted = query.trim().toLowerCase()
  const toggle = (index: number) => {
    const next = new Set(open)
    if (!next.delete(index)) next.add(index)
    setOpen(next)
  }

  // Lessons are numbered through the whole course, so a search does not renumber them.
  let number = 0
  const shown = chapters.map((chapter, index) => ({
    index,
    chapter,
    lessons: chapter.lessons
      .map((lesson) => ({ lesson, number: ++number }))
      .filter(({ lesson }) => lesson.title.toLowerCase().includes(wanted)),
  })).filter((c) => !wanted || c.lessons.length > 0)

  return (
    <section aria-label="محتوای دوره" className="rounded-xl border border-brand-moss/20">
      <div className="flex flex-col gap-2 border-b border-brand-moss/20 p-3">
        <h3 className="font-bold">محتوای دوره</h3>
        <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
          <span>
            {fa(chapters.length)} فصل، {fa(all.length)} درس{total(all) && `، ${total(all)}`}
          </span>
          <button type="button" className="underline"
            onClick={() => setOpen(new Set(allOpen ? [] : chapters.map((_, i) => i)))}>
            {allOpen ? 'بستن همه' : 'باز کردن همه'}
          </button>
        </div>
        <input type="search" className={INPUT} aria-label="جستجوی درس" placeholder="جستجوی درس…" value={query}
          onChange={(e) => setQuery(e.target.value)} />
      </div>

      <div className="max-h-[600px] overflow-y-auto">
        {shown.length === 0 && <p className="p-3">درسی پیدا نشد.</p>}
        {shown.map(({ chapter, index, lessons }) => {
          const expanded = wanted !== '' || open.has(index)
          return (
            <div key={index} className="border-b border-brand-moss/10 last:border-b-0">
              <h4>
                <button type="button" aria-expanded={expanded} onClick={() => toggle(index)}
                  className="flex w-full items-center gap-2 bg-brand-sky/15 p-3 text-start">
                  <span aria-hidden="true" className={`transition-transform ${expanded ? '' : 'rotate-90'}`}>▾</span>
                  <span className="flex-1 font-bold">{chapter.title}</span>
                  <span className="shrink-0 text-sm">
                    {fa(chapter.lessons.length)} درس{total(chapter.lessons) && `، ${total(chapter.lessons)}`}
                  </span>
                </button>
              </h4>
              {expanded && (
                <ol>
                  {lessons.map(({ lesson, number }) => (
                    <li key={lesson.id} className="flex items-center gap-2 border-t border-brand-moss/10 px-3 py-2">
                      <span className="w-7 shrink-0 text-sm opacity-60">{fa(number)}</span>
                      {watchPath || lesson.preview ? <PlayIcon /> : <LockIcon />}
                      <span className="min-w-0 flex-1">{lesson.title}</span>
                      {watchPath ? (
                        <Link className="shrink-0 text-sm text-brand-violet underline"
                          to={`${watchPath}?lesson=${lesson.id}`}>تماشا</Link>
                      ) : lesson.preview && (
                        <button type="button" className="shrink-0 text-sm text-brand-violet underline"
                          aria-pressed={playing === lesson.id} onClick={() => onPlay(lesson)}>
                          پیش‌نمایش
                        </button>
                      )}
                      {lesson.durationSeconds && (
                        <span className="shrink-0 text-sm opacity-70">{clock(lesson.durationSeconds)}</span>
                      )}
                    </li>
                  ))}
                </ol>
              )}
            </div>
          )
        })}
      </div>
    </section>
  )
}
