import type { PublicCourse } from '../catalog/types'

export type Visibility = 'PRIVATE' | 'PUBLIC'
export type Kind = 'CUSTOM' | 'FAVORITES' | 'PURCHASED' | 'UPLOADED'

export type Mine = {
  builtIn: { kind: Exclude<Kind, 'CUSTOM'>; visibility: Visibility }[]
  custom: { id: string; title: string; visibility: Visibility; courses: number }[]
}

export type Detail = {
  id: string | null
  kind: Kind
  title: string | null
  visibility: Visibility
  courses: PublicCourse[]
}

export const BUILT_IN = {
  FAVORITES: { title: 'مورد علاقه‌ها', path: '/account/playlists/favorites' },
  PURCHASED: { title: 'دوره‌های خریداری‌شده', path: '/account/courses/purchased' },
  UPLOADED: { title: 'دوره‌های بارگذاری‌شده', path: '/account/courses/uploaded' },
}

export const playlistTitle = (p: { kind: Kind; title: string | null }) =>
  p.kind === 'CUSTOM' ? p.title ?? '' : BUILT_IN[p.kind].title
