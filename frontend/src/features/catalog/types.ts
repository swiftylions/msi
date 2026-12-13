import type { CourseDetails } from '../courses/types'

export type PublicLesson = { id: string; title: string; durationSeconds: number | null; preview: boolean }

export type PublicChapter = { title: string; lessons: PublicLesson[] }

export type PublicCourse = {
  id: string
  details: CourseDetails
  cover: string | null
  /** Empty in search results. */
  chapters: PublicChapter[]
  publishedAt: string | null
  instructor: { username: string; displayName: string } | null
}
