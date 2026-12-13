export type LearnLesson = {
  id: string
  title: string
  durationSeconds: number | null
  positionSeconds: number
  completed: boolean
}

export type LearnCourse = {
  id: string
  title: string
  cover: string | null
  percent: number
  resumeLessonId: string | null
  chapters: { title: string; lessons: LearnLesson[] }[]
}
