import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { fetchMe, type Me } from '../auth/api'
import { send } from '../../shared/api'
import { CourseCard } from '../catalog/CourseCard'
import type { PublicCourse } from '../catalog/types'
import { ProfilePlaylists } from '../playlists/ProfilePlaylists'
import { ReportButton } from '../reports/ReportButton'
import { imageUrl, jalaliYear, LINK_KINDS, type Profile } from './types'

type TeacherPage = {
  stats: { courses: number; students: number; ratingCount: number; ratingAverage: number | null }
  courses: PublicCourse[]
}

const fa = (n: number) => n.toLocaleString('fa-IR')

export function PublicProfile() {
  const { username = '' } = useParams()
  // Keyed so that moving between profiles never shows the previous one.
  return <ProfileCard key={username} username={username} />
}

function ProfileCard({ username }: { username: string }) {
  const [profile, setProfile] = useState<Profile | 'missing' | 'failed'>()
  const [page, setPage] = useState<TeacherPage>()
  const [me, setMe] = useState<Me | null>(null)
  const [following, setFollowing] = useState(false)
  const [followers, setFollowers] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    const base = `/api/profiles/${encodeURIComponent(username)}`
    fetch(base, { signal: controller.signal })
      .then(async (res) => {
        if (res.status === 404) return setProfile('missing')
        if (!res.ok) return setProfile('failed')
        const data: Profile = await res.json()
        setProfile({ ...data, links: data.links ?? {} })
        setFollowers(data.followers ?? 0)
      })
      .catch(() => {
        if (!controller.signal.aborted) setProfile('failed')
      })
    fetch(`${base}/courses`, { signal: controller.signal })
      .then(async (res) => { if (res.ok) setPage(await res.json()) })
      .catch(() => undefined)
    fetchMe()
      .then(async (account) => {
        setMe(account)
        if (!account) return
        const res = await fetch(`${base}/follow`, { signal: controller.signal })
        if (res.ok) setFollowing((await res.json()).following)
      })
      .catch(() => undefined)
    return () => controller.abort()
  }, [username])

  if (profile === undefined) return <p>…</p>
  if (profile === 'missing') return <p>چنین صفحه‌ای پیدا نشد.</p>
  if (profile === 'failed') return <p role="alert">خطایی رخ داد. دوباره امتحان کنید.</p>

  const base = `/api/profiles/${encodeURIComponent(username)}`
  const isStaff = me !== null && (me.role === 'ADMIN' || me.role === 'OWNER')
  const age = profile.birthYear ? jalaliYear() - profile.birthYear : null
  const links = LINK_KINDS.filter(([kind]) => profile.links[kind])

  async function toggleFollow() {
    const res = await send(following ? 'DELETE' : 'PUT', `${base}/follow`)
    if (res.status === 204) {
      setFollowers((n) => n + (following ? -1 : 1))
      setFollowing(!following)
    }
  }

  async function clearProfile() {
    if (!window.confirm('همه‌ی عکس‌ها و متن‌های این پروفایل پاک شود؟')) return
    if ((await send('POST', `/api/admin/profiles/${encodeURIComponent(username)}/clear`)).status === 204) {
      setProfile({ ...profile as Profile, hasAvatar: false, hasHeader: false, bio: '', activity: '', stageName: '', birthYear: null, links: {} })
    }
  }

  const canFollow = me !== null

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-start break-words">
      {profile.hasHeader && (
        <img alt="" className="h-32 w-full rounded-2xl object-cover sm:h-44" src={imageUrl(username, 'header', profile.version)} />
      )}
      <div className="flex items-center gap-3">
        {profile.hasAvatar && (
          <img alt="" className="h-20 w-20 rounded-full object-cover" src={imageUrl(username, 'avatar', profile.version)} />
        )}
        <div className="flex flex-col">
          <h2 className="text-2xl font-bold">{profile.displayName}</h2>
          <p><bdi dir="ltr" className="text-brand-violet">@{profile.username}</bdi></p>
        </div>
      </div>
      {profile.stageName && <p>نام هنری: {profile.stageName}</p>}
      {profile.activity && <p>{profile.activity}</p>}
      {age !== null && <p>{fa(age)} ساله</p>}
      {profile.bio && <p className="whitespace-pre-line">{profile.bio}</p>}
      {links.length > 0 && (
        <ul className="flex flex-wrap gap-2">
          {links.map(([kind, label]) => (
            <li key={kind}>
              <a className="link rounded-xl border border-brand-moss/30 px-3 py-1" href={profile.links[kind]}
                target="_blank" rel="noopener noreferrer nofollow">{label}</a>
            </li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap items-center gap-3">
        <span>{fa(followers)} دنبال‌کننده</span>
        {canFollow && (
          <button type="button" onClick={() => void toggleFollow()} aria-pressed={following}
            className="rounded-2xl bg-brand-moss px-4 py-1 text-white">
            {following ? 'دنبال نمی‌کنم' : 'دنبال کردن'}
          </button>
        )}
        {me && <ReportButton kind="PROFILE" target={username} />}
        {isStaff && (
          <button type="button" onClick={() => void clearProfile()} className="text-brand-red underline">
            پاک‌سازی پروفایل
          </button>
        )}
      </div>
      {page && page.stats.courses > 0 && (
        <>
          <p className="flex flex-wrap gap-4">
            <span>{fa(page.stats.courses)} دوره</span>
            <span>{fa(page.stats.students)} هنرجو</span>
            {page.stats.ratingAverage !== null && (
              <span>امتیاز {fa(Math.round(page.stats.ratingAverage * 10) / 10)} ({fa(page.stats.ratingCount)} نظر)</span>
            )}
          </p>
          <ul className="grid gap-4 sm:grid-cols-2">
            {page.courses.map((course) => <CourseCard key={course.id} course={course} />)}
          </ul>
        </>
      )}
      <ProfilePlaylists username={username} />
    </article>
  )
}
