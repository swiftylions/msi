import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import type { Profile } from './types'

export function PublicProfile() {
  const { username = '' } = useParams()
  // Keyed so that moving between profiles never shows the previous one.
  return <ProfileCard key={username} username={username} />
}

function ProfileCard({ username }: { username: string }) {
  const [profile, setProfile] = useState<Profile | 'missing' | 'failed'>()

  useEffect(() => {
    const controller = new AbortController()
    fetch(`/api/profiles/${encodeURIComponent(username)}`, { signal: controller.signal })
      .then(async (res) => {
        if (res.status === 404) return setProfile('missing')
        setProfile(res.ok ? await res.json() : 'failed')
      })
      .catch(() => {
        if (!controller.signal.aborted) setProfile('failed')
      })
    return () => controller.abort()
  }, [username])

  if (profile === undefined) return <p>…</p>
  if (profile === 'missing') return <p>چنین صفحه‌ای پیدا نشد.</p>
  if (profile === 'failed') return <p role="alert">خطایی رخ داد. دوباره امتحان کنید.</p>

  return (
    <article className="flex max-w-md flex-col gap-2 break-words">
      <h2 className="text-2xl font-bold">{profile.displayName}</h2>
      <bdi dir="ltr" className="text-brand-violet">@{profile.username}</bdi>
      <p className="whitespace-pre-line">{profile.bio}</p>
    </article>
  )
}
