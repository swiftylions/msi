import { tr } from '../../shared/i18n'

export type CourseDetails = {
  title: string
  topics: string[]
  type: 'SHORT' | 'COMPREHENSIVE' | 'PROFESSIONAL'
  level: 'BEGINNER' | 'INTERMEDIATE' | 'ADVANCED'
  tier: 'SILVER' | 'GOLD' | 'DIAMOND' | null
  description: string
  outcomes: string[]
  requirements: string[]
  audience: string[]
}

export type Lesson = {
  id: string
  title: string
  videoName: string | null
  videoBytes: number | null
  durationSeconds: number | null
  preview: boolean
}

export type Chapter = {
  id: string
  title: string
  lessons: Lesson[]
}

export type CourseState = {
  chapters: Chapter[]
  id: string
  cover: string | null
  everPublished: boolean
  archived: boolean
  /** null unless staff suspended the course */
  suspensionMessage: string | null
  details: CourseDetails
  status: 'DRAFT' | 'PENDING' | 'NEEDS_CHANGES' | 'PUBLISHED' | 'REJECTED'
  reviewNote: string | null
  corrections: { field: keyof CourseDetails; before: string; after: string }[]
}

export const STATUS_LABEL = {
  DRAFT: 'پیش‌نویس',
  PENDING: 'در انتظار بررسی',
  PUBLISHED: 'منتشرشده',
  NEEDS_CHANGES: 'نیاز به اصلاح',
  REJECTED: 'رد شده',
}
export const TYPE_LABEL = {
  get SHORT() { return tr('کوتاه', 'Short') },
  get COMPREHENSIVE() { return tr('جامع', 'Comprehensive') },
  get PROFESSIONAL() { return tr('تخصصی', 'Professional') },
}
export const LEVEL_LABEL = {
  get BEGINNER() { return tr('مقدماتی', 'Beginner') },
  get INTERMEDIATE() { return tr('متوسط', 'Intermediate') },
  get ADVANCED() { return tr('پیشرفته', 'Advanced') },
}
export const TIER_LABEL = {
  get SILVER() { return tr('نقره‌ای', 'Silver') },
  get GOLD() { return tr('طلایی', 'Gold') },
  get DIAMOND() { return tr('الماس', 'Diamond') },
}
export const FIELD_LABEL = {
  title: 'عنوان',
  topics: 'دسته‌بندی',
  type: 'نوع دوره',
  level: 'سطح',
  tier: 'رده',
  description: 'توضیحات',
  outcomes: 'آنچه یاد می‌گیرید',
  requirements: 'پیش‌نیازها',
  audience: 'مناسب چه کسانی',
}
/** «، رده‌ی طلایی», or nothing for a course without a tier. */
export const tierSuffix = (tier: CourseDetails['tier']) => (tier ? `${tr('، رده‌ی ', ', tier ')}${TIER_LABEL[tier]}` : '')
/** Turns stored values such as SHORT into their Persian labels. */
export const valueLabel = (value: string) =>
  ({ ...TYPE_LABEL, ...LEVEL_LABEL, ...TIER_LABEL } as Record<string, string>)[value] ?? (value || '—')
