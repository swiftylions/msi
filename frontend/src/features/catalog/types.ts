import type { CourseDetails } from '../courses/types'

export type PublicCourse = {
  id: string
  details: CourseDetails
  cover: string | null
  lessons: string[]
  instructor: { username: string; displayName: string } | null
}
