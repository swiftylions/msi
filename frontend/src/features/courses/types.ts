export type CourseDetails = {
  title: string
  topics: string[]
  type: 'SHORT' | 'COMPREHENSIVE' | 'PROFESSIONAL'
  level: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  description: string
}

export type Lesson = {
  id: string
  title: string
  videoName: string | null
  videoBytes: number | null
}

export type CourseState = {
  lessons: Lesson[]
  id: string
  details: CourseDetails
  status: 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED'
  reviewNote: string | null
  corrections: { field: keyof CourseDetails; before: string; after: string }[]
}

export const STATUS_LABEL = {
  DRAFT: 'پیش‌نویس',
  PENDING: 'در انتظار بررسی',
  PUBLISHED: 'منتشرشده',
  REJECTED: 'نیاز به اصلاح',
}
export const TYPE_LABEL = { SHORT: 'کوتاه', COMPREHENSIVE: 'جامع', PROFESSIONAL: 'تخصصی' }
export const LEVEL_LABEL = { BEGINNER: 'مقدماتی', INTERMEDIATE: 'متوسط', ADVANCED: 'پیشرفته' }
export const FIELD_LABEL = {
  title: 'عنوان',
  topics: 'دسته‌بندی',
  type: 'نوع دوره',
  level: 'سطح',
  description: 'توضیحات',
}
/** Turns stored values such as SHORT into their Persian labels. */
export const valueLabel = (value: string) =>
  ({ ...TYPE_LABEL, ...LEVEL_LABEL } as Record<string, string>)[value] ?? value
