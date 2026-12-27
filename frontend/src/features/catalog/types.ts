import type { CourseDetails } from '../courses/types'

export type PublicLesson = { id: string; title: string; durationSeconds: number | null; preview: boolean }

export type PublicChapter = { title: string; lessons: PublicLesson[] }

export type PublicCourse = {
  id: string
  /** The course's place among its owner's courses: /username/courses/number. */
  number: number
  details: CourseDetails
  cover: string | null
  /** Empty in search results. */
  chapters: PublicChapter[]
  publishedAt: string | null
  /** Today's final price; null while the course cannot be priced. */
  priceRial?: number | null
  instructor: { username: string; displayName: string } | null
  /** Average stars 1 to 5; null while nobody has rated. */
  ratingAverage?: number | null
  ratingCount?: number
  /** People who bought it and still have access. */
  students?: number
  /** Favorites lists it is in. */
  favorites?: number
}
