export const LINK_KINDS = [
  ['SPOTIFY', 'Spotify'],
  ['APPLE_MUSIC', 'Apple Music'],
  ['YOUTUBE', 'YouTube'],
  ['SOUNDCLOUD', 'SoundCloud'],
  ['INSTAGRAM', 'Instagram'],
  ['TWITTER', 'Twitter / X'],
  ['TELEGRAM', 'Telegram'],
  ['BALE', 'Bale'],
  ['RUBIKA', 'Rubika'],
  ['WEBSITE', 'وب‌سایت'],
] as const

export type LinkKind = (typeof LINK_KINDS)[number][0]

export type Profile = {
  username: string
  displayName: string
  stageName: string
  bio: string
  activity: string
  birthYear: number | null
  showAge: boolean
  links: Partial<Record<LinkKind, string>>
  hasAvatar: boolean
  hasHeader: boolean
  version: number
  followers: number
}

export const EMPTY_PROFILE: Profile = {
  username: '', displayName: '', stageName: '', bio: '', activity: '', birthYear: null, showAge: false,
  links: {}, hasAvatar: false, hasHeader: false, version: 0, followers: 0,
}

/** The current year in the Jalali calendar. */
export function jalaliYear(date = new Date()): number {
  const part = new Intl.DateTimeFormat('en-u-ca-persian', { year: 'numeric' }).formatToParts(date)
    .find((p) => p.type === 'year')
  return Number.parseInt(part?.value ?? '0', 10)
}

export const imageUrl = (username: string, kind: 'avatar' | 'header', version: number) =>
  `/api/profiles/${encodeURIComponent(username)}/${kind}?v=${version}`
