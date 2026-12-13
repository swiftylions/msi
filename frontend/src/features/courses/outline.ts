import { arrayMove } from '@dnd-kit/sortable'
import type { Chapter, Lesson } from './types'

/** Chapters and lessons as one sortable list: a lesson belongs to the chapter above it. */
export type Item =
  | { id: string; kind: 'chapter'; chapter: Chapter }
  | { id: string; kind: 'lesson'; lesson: Lesson }

export const flatten = (chapters: Chapter[]): Item[] =>
  chapters.flatMap((chapter): Item[] => [
    { id: chapter.id, kind: 'chapter', chapter },
    ...chapter.lessons.map((lesson): Item => ({ id: lesson.id, kind: 'lesson', lesson })),
  ])

export function move(items: Item[], active: string, over: string) {
  const to = items.findIndex((i) => i.id === over)
  // Nothing goes above the first chapter.
  return arrayMove(items, items.findIndex((i) => i.id === active), Math.max(to, 1))
}

export function regroup(items: Item[]): Chapter[] {
  const chapters: Chapter[] = []
  for (const item of items) {
    if (item.kind === 'chapter') chapters.push({ ...item.chapter, lessons: [] })
    else chapters.at(-1)!.lessons.push(item.lesson)
  }
  return chapters
}
