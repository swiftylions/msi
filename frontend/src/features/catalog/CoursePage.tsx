import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { showToast } from '../../shared/toast'
import { fetchMe, type Me } from '../auth/api'
import { SuspendCourseDialog, type SuspendDetails } from '../admin/SuspendCourseDialog'
import { coverUrl } from '../courses/cover'
import { total } from '../courses/duration'
import { GoalList } from '../courses/GoalList'
import { changeVisibility } from '../courses/removal'
import { LEVEL_LABEL, tierSuffix, TYPE_LABEL } from '../courses/types'
import { hashtag, TopicList } from '../courses/TopicPicker'
import { Curriculum } from './Curriculum'
import type { PublicCourse, PublicLesson } from './types'

export function CoursePage() {
  const { id = '' } = useParams()
  return <Course key={id} id={id} />
}

function Course({ id }: { id: string }) {
  const { data, status } = useLoad<PublicCourse>(`/api/catalog/${encodeURIComponent(id)}`)
  useTitle(data?.details.title)
  const [me, setMe] = useState<Me | null>()
  const [ownership, setOwnership] = useState<'checking' | 'owner' | 'not-owner' | 'error'>('checking')
  const [busy, setBusy] = useState(false)
  const [suspending, setSuspending] = useState(false)
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const [playing, setPlaying] = useState<PublicLesson>()
  const player = useRef<HTMLDivElement>(null)

  useEffect(() => {
    let current = true
    setMe(undefined)
    setOwnership('checking')
    fetchMe().then(async (account) => {
      if (!current) return
      setMe(account)
      if (!account) {
        setOwnership('not-owner')
        return
      }
      try {
        // This owner-scoped endpoint is the source of truth; staff role alone does not imply ownership.
        const response = await fetch('/api/my-courses/' + encodeURIComponent(id))
        if (!current) return
        if (response.status === 200) setOwnership('owner')
        else if (response.status === 401 || response.status === 403 || response.status === 404) {
          setOwnership('not-owner')
        } else {
          setOwnership('error')
        }
      } catch {
        if (current) setOwnership('error')
      }
    }).catch(() => {
      if (current) {
        setMe(null)
        setOwnership('error')
      }
    })
    return () => { current = false }
  }, [id])

  if (!data) return <LoadState status={status} />
  const { title, topics, type, level, tier, description } = data.details
  const courseId = data.id
  const isCourseOwner = ownership === 'owner'
  const canSuspend = ownership === 'not-owner' && (me?.role === 'ADMIN' || me?.role === 'OWNER')
  const lessons = data.chapters.flatMap((c) => c.lessons)
  const firstPreview = lessons.find((l) => l.preview)
  const facts = [
    ['مدت', total(lessons)],
    ['درس‌ها', lessons.length.toLocaleString('fa')],
    ['سطح', LEVEL_LABEL[level]],
    ['به‌روزرسانی', data.publishedAt ? new Date(data.publishedAt).toLocaleDateString('fa-IR') : ''],
  ].filter(([, value]) => value)

  async function archive() {
    setBusy(true)
    setError('')
    const problem = await changeVisibility('archive', courseId, title)
    if (problem) setError(problem)
    else if (problem === '') navigate('/')
    setBusy(false)
  }

  async function suspend(details: SuspendDetails) {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/admin/courses/${courseId}/suspend`, details)
      if (response.status === 204) {
        setSuspending(false)
        showToast('دوره توقیف شد')
        navigate('/')
      } else if (response.status === 401 || response.status === 403) {
        setError('اجازه‌ی توقیف این دوره را ندارید.')
      } else {
        setError('توقیف دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  function play(lesson: PublicLesson) {
    setPlaying(lesson)
    player.current?.scrollIntoView?.({ behavior: 'smooth', block: 'nearest' })
  }

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-right break-words">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-2xl font-bold">{title}</h2>
        {isCourseOwner && (
          <button type="button" className="rounded-lg bg-brand-red px-4 py-2 text-white disabled:opacity-50"
            disabled={busy} onClick={archive}>بایگانی دوره</button>
        )}
        {canSuspend && (
          <button type="button" className="rounded-lg bg-brand-red px-4 py-2 text-white disabled:opacity-50"
            disabled={busy} onClick={() => setSuspending(true)}>توقیف دوره</button>
        )}
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {ownership === 'error' && me && (
        <p role="alert" className="text-brand-red">
          مالکیت دوره قابل بررسی نیست. صفحه را دوباره بارگذاری کنید.
        </p>
      )}
      {/* The player: the cover until a preview lesson is chosen. Always 16:9. */}
      <div ref={player} className="relative aspect-video w-full overflow-hidden rounded-lg bg-black">
        {playing ? (
          <video key={playing.id} className="h-full w-full" controls autoPlay
            poster={data.cover ? coverUrl(data.id, data.cover) : undefined}
            src={`/api/catalog/${data.id}/lessons/${playing.id}/preview`} aria-label={playing.title} />
        ) : (
          <>
            {data.cover && <img className="h-full w-full object-cover" src={coverUrl(data.id, data.cover)} alt="" />}
            {firstPreview && (
              <button type="button" onClick={() => play(firstPreview)}
                className="absolute inset-0 m-auto h-fit w-fit rounded-full bg-black/70 px-5 py-3 text-white">
                ▶ تماشای پیش‌نمایش
              </button>
            )}
          </>
        )}
      </div>
      <p className="text-brand-violet">{TYPE_LABEL[type]}{tierSuffix(tier)}</p>
      <dl className="flex flex-wrap gap-x-6 gap-y-2 rounded-lg bg-brand-sky/15 p-3 text-center">
        {facts.map(([name, value]) => (
          <div key={name}>
            <dt className="text-sm opacity-70">{name}</dt>
            <dd className="font-bold">{value}</dd>
          </div>
        ))}
      </dl>
      <TopicList names={topics}
        item={(name) => <Link className="underline" to={`/?q=${encodeURIComponent(name)}`}>{hashtag(name)}</Link>} />
      {data.instructor && (
        <p>
          مدرس: <Link className="underline" to={`/${data.instructor.username}`}>{data.instructor.displayName}</Link>
        </p>
      )}
      <GoalList details={data.details} name="outcomes" />
      {data.chapters.length > 0 && (
        <Curriculum chapters={data.chapters} playing={playing?.id} onPlay={play} />
      )}
      <GoalList details={data.details} name="requirements" />
      <p className="whitespace-pre-line">{description}</p>
      <GoalList details={data.details} name="audience" />
      <Link className="underline" to="/">همه‌ی دوره‌ها</Link>
      {suspending && (
        <SuspendCourseDialog courseTitle={title} busy={busy}
          onCancel={() => setSuspending(false)} onConfirm={suspend} />
      )}
    </article>
  )
}
