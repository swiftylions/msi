import { Check, ChevronDown, Lock, Play } from 'lucide-react'
import { useState } from 'react'
import { INPUT } from '../../shared/styles'
import { clock, total } from '../courses/duration'
import type { PublicChapter, PublicLesson } from './types'

const fa = (n: number) => n.toLocaleString('fa')
const ICON = { size: 20, strokeWidth: 1.75, 'aria-hidden': true } as const

/**
 * Chapters that open and close. A lesson is a button that plays it when the viewer may watch it: every lesson
 * for an owner, only preview lessons for anyone else. For the rest the row is just a title: no button, nothing
 * to click, and the page never receives a link to its video.
 */
export function Curriculum({ chapters, playing, onPlay, owned = false, completed }: {
  chapters: PublicChapter[]
  playing?: string
  onPlay: (lesson: PublicLesson) => void
  owned?: boolean
  completed?: (lessonId: string) => boolean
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
    <section aria-label="محتوای دوره" className="rounded-3xl border border-brand-moss/20">
      <div className="flex flex-col gap-2 border-b border-brand-moss/20 p-3">
        <h3 className="font-bold">محتوای دوره</h3>
        <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
          <span>
            {fa(chapters.length)} فصل، {fa(all.length)} درس{total(all) && `، ${total(all)}`}
          </span>
          <button type="button" className="link"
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
                  className="flex w-full items-center gap-2 bg-brand-moss/10 p-3 text-start">
                  <ChevronDown size={18} strokeWidth={1.75} aria-hidden className={`transition-transform ${expanded ? '' : '-rotate-90'}`} />
                  <span className="flex-1 font-bold">{chapter.title}</span>
                  <span className="shrink-0 text-sm">
                    {fa(chapter.lessons.length)} درس{total(chapter.lessons) && `، ${total(chapter.lessons)}`}
                  </span>
                </button>
              </h4>
              {expanded && (
                <ol>
                  {lessons.map(({ lesson, number }) => {
                    const playable = owned || lesson.preview
                    const row = 'flex w-full items-center gap-2 px-3 py-2 text-start'
                    const content = (
                      <>
                        <span className="w-7 shrink-0 text-sm opacity-60">{fa(number)}</span>
                        {playable ? <Play {...ICON} className="shrink-0 text-brand-violet" /> : <Lock {...ICON} aria-label="قفل" role="img" className="shrink-0 opacity-40" />}
                        <span className="min-w-0 flex-1">{lesson.title}</span>
                        {!owned && lesson.preview && <span className="shrink-0 rounded-full bg-brand-violet/20 px-2 text-xs">پیش‌نمایش</span>}
                        {completed?.(lesson.id) && <Check size={18} aria-label="تمام‌شده" role="img" className="shrink-0 text-brand-moss" />}
                        {lesson.durationSeconds && (
                          <span className="shrink-0 text-sm opacity-70">{clock(lesson.durationSeconds)}</span>
                        )}
                      </>
                    )
                    return (
                      <li key={lesson.id} className="border-t border-brand-moss/10">
                        {playable ? (
                          <button type="button" className={`${row} transition hover:bg-brand-moss/10 aria-[current=true]:bg-brand-moss/15`}
                            aria-current={playing === lesson.id} onClick={() => onPlay(lesson)}>{content}</button>
                        ) : (
                          <div className={`${row} cursor-not-allowed opacity-70`} aria-disabled="true">{content}</div>
                        )}
                      </li>
                    )
                  })}
                </ol>
              )}
            </div>
          )
        })}
      </div>
    </section>
  )
}
