export type CourseDetails = {
  title: string
  topic: string
  type: 'SHORT' | 'COMPREHENSIVE' | 'PROFESSIONAL'
  level: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  description: string
}

export type CourseState = {
  id: string
  details: CourseDetails
  status: 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED'
  reviewNote: string | null
}

export const STATUS_LABEL = {
  DRAFT: 'پیش‌نویس',
  PENDING: 'در انتظار بررسی',
  PUBLISHED: 'منتشرشده',
  REJECTED: 'نیاز به اصلاح',
}
export const TYPE_LABEL = { SHORT: 'کوتاه', COMPREHENSIVE: 'جامع', PROFESSIONAL: 'تخصصی' }
export const LEVEL_LABEL = { BEGINNER: 'مقدماتی', INTERMEDIATE: 'متوسط', ADVANCED: 'پیشرفته' }
