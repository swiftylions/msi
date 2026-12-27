import { Play } from 'lucide-react'
import { Modal } from '../../shared/Modal'
import { VideoPlayer } from '../../shared/VideoPlayer'
import { BUTTON } from '../../shared/styles'
import { useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams, useSearchParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { showToast } from '../../shared/toast'
import type { Me } from '../auth/api'
import { BuyButton } from '../checkout/BuyButton'
import { SuspendCourseDialog, type SuspendDetails } from '../admin/SuspendCourseDialog'
import { coverUrl } from '../courses/cover'
import { courseUrl } from './courseUrl'
import { total } from '../courses/duration'
import { GoalList } from '../courses/GoalList'
import { changeVisibility } from '../courses/removal'
import { LEVEL_LABEL, tierSuffix, TYPE_LABEL } from '../courses/types'
import { hashtag, TopicList } from '../courses/TopicPicker'
import { SaveToPlaylist } from '../playlists/SaveToPlaylist'
import { toman } from '../pricing/price'
import type { LearnCourse } from '../learn/types'
import { useProgress } from '../learn/useProgress'
import { Curriculum } from './Curriculum'
import { ReportButton } from '../reports/ReportButton'
import { Ratings } from './Ratings'
import { RatingSummary } from './Stars'
import type { PublicCourse, PublicLesson } from './types'

/** /username/courses/number: finds the course, then shows it. */
export function CoursePage() {
  const { username = '', number = '' } = useParams()
  const { data, status } = useLoad<{ id: string }>(
    `/api/catalog/by/${encodeURIComponent(username)}/${encodeURIComponent(number)}`)
  if (!data) return <LoadState status={status} />
  return <Course key={data.id} id={data.id} />
}

/** Old address /courses/:id (bookmarks, notifications): goes on to the course's own address. */
export function LegacyCoursePage() {
  const { id = '' } = useParams()
  const { data, status } = useLoad<PublicCourse>(`/api/catalog/${encodeURIComponent(id)}`)
  if (!data) return <LoadState status={status} />
  if (data.instructor && data.number) return <Navigate to={courseUrl(data)} replace />
  return <Course key={id} id={id} />
}

function Course({ id }: { id: string }) {
  const { data, status } = useLoad<PublicCourse>(`/api/catalog/${encodeURIComponent(id)}`)
  useTitle(data?.details.title)
  const { data: me } = useLoad<Me>('/api/auth/me')
  // Owner-scoped, so it is the source of truth: 200 is mine, 404 someone else's. Anything else offers no action.
  const mine = useLoad(`/api/my-courses/${encodeURIComponent(id)}`)
  const access = useLoad<LearnCourse>(`/api/learn/${encodeURIComponent(id)}`)
  // Only an owner gets this; it carries where they left off. The whole course then plays on this page.
  const learn = access.status === 200 ? access.data : undefined
  const progress = useProgress(learn)
  const [params] = useSearchParams()
  const [busy, setBusy] = useState(false)
  const [suspending, setSuspending] = useState(false)
  const [purging, setPurging] = useState(false)
  const [error, setError] = useState('')
  const navigate = useNavigate()
  const [chosen, setChosen] = useState<string>()
  const [started, setStarted] = useState(false)
  const player = useRef<HTMLDivElement>(null)

  const credits = useLoad<{ username: string; displayName: string }[]>(`/api/catalog/${id}/collaborators`).data ?? []
  if (!data) return <LoadState status={status} />
  const { title, topics, type, level, tier, description } = data.details
  const courseId = data.id
  const isCourseOwner = mine.status === 200
  const canSuspend = mine.status === 404 && (me?.role === 'ADMIN' || me?.role === 'OWNER')
  const lessons = data.chapters.flatMap((c) => c.lessons)
  const firstPreview = lessons.find((l) => l.preview)
  const owned = learn !== undefined
  const learnLessons = learn?.chapters.flatMap((c) => c.lessons) ?? []
  // An owner sees a lesson loaded at once: the one asked for, else where they left off, else the first.
  const asked = params.get('lesson')
  const startAt = [chosen, asked, learn?.resumeLessonId, learnLessons[0]?.id].find((x) => x && lessons.some((l) => l.id === x))
  const playing = owned ? lessons.find((l) => l.id === startAt) : lessons.find((l) => l.id === chosen)
  const learning = playing && learnLessons.find((l) => l.id === playing.id)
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
    else if (problem === '') navigate('/', { replace: true })
    setBusy(false)
  }

  /** Site owner only: removes the course and its videos from the server for good. */
  async function deleteForGood() {
    setBusy(true)
    setError('')
    try {
      const response = await send('DELETE', `/api/admin/courses/${courseId}`)
      if (response.status === 204) {
        setPurging(false)
        showToast('دوره و ویدیوهایش برای همیشه حذف شد')
        navigate('/', { replace: true })
        return
      }
      setError('حذف کامل انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setPurging(false)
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
        navigate('/', { replace: true })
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
    setChosen(lesson.id)
    setStarted(true)
    player.current?.scrollIntoView?.({ behavior: 'smooth', block: 'nearest' })
  }

  const staff = me?.role === 'ADMIN' || me?.role === 'OWNER'
  const watchLabel = isCourseOwner || staff ? 'تماشای دوره' : 'ادامه‌ی یادگیری'
  const danger = 'rounded-full border border-brand-red/50 px-4 py-2 text-brand-red transition hover:bg-brand-red/10 disabled:opacity-50'

  return (
    <article className="grid w-full max-w-5xl gap-6 text-start break-words lg:grid-cols-[minmax(0,1fr)_20rem]">
      <div className="flex min-w-0 flex-col gap-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="flex flex-col gap-1">
            <h2 className="text-2xl font-bold">{title}</h2>
            {me && <ReportButton kind="COURSE" target={courseId} />}
            {data.instructor && (
              <p>
                مدرس: <Link className="link" to={`/${data.instructor.username}`}>{data.instructor.displayName}</Link>
              </p>
            )}
            {credits.length > 0 && (
              <p>
                با همکاری:{' '}
                {credits.map((c, i) => (
                  <span key={c.username}>{i > 0 && '، '}<Link className="link" to={`/${c.username}`}>{c.displayName}</Link></span>
                ))}
              </p>
            )}
          </div>
          {me && <SaveToPlaylist courseId={courseId} />}
        </div>
        {/* The player: the cover until a preview lesson is chosen. Always 16:9. */}
        <div ref={player} className="relative aspect-video w-full overflow-hidden rounded-3xl bg-black">
          {playing ? (
            <VideoPlayer key={playing.id} className="h-full w-full" controls autoPlay={started}
              poster={data.cover ? coverUrl(data.id, data.cover) : undefined} aria-label={playing.title}
              src={owned ? `/api/learn/${data.id}/lessons/${playing.id}/video` : `/api/catalog/${data.id}/lessons/${playing.id}/preview`}
              {...(learning ? progress.videoProps(learning) : {})} />
          ) : (
            <>
              {data.cover && <img className="h-full w-full object-cover" src={coverUrl(data.id, data.cover)} alt="" />}
              {firstPreview && (
                <button type="button" onClick={() => play(firstPreview)}
                  className="absolute inset-0 m-auto flex h-fit w-fit items-center gap-2 rounded-full bg-black/70 px-5 py-3 text-white">
                  <Play size={18} aria-hidden /> تماشای پیش‌نمایش
                </button>
              )}
            </>
          )}
        </div>
        {owned && (
          <p className="text-sm">
            {progress.done.toLocaleString('fa')} از {lessons.length.toLocaleString('fa')} درس تمام شده
            {progress.error && <span role="alert" className="text-brand-red"> · {progress.error}</span>}
          </p>
        )}
        <TopicList names={topics}
          item={(name) => <Link className="link" to={`/?q=${encodeURIComponent(name)}`}>{hashtag(name)}</Link>} />
        <GoalList details={data.details} name="outcomes" />
        {data.chapters.length > 0 && (
          <Curriculum chapters={data.chapters} playing={playing?.id} onPlay={play} owned={owned}
            completed={owned ? progress.completed : undefined} />
        )}
        <GoalList details={data.details} name="requirements" />
        <p className="whitespace-pre-line">{description}</p>
        <GoalList details={data.details} name="audience" />
        <Ratings courseId={courseId} signedIn={!!me} staff={staff} />
      </div>

      <aside className="flex h-fit flex-col gap-3 rounded-3xl border border-brand-moss/20 p-4 shadow-s lg:sticky lg:top-4">
        <p className="text-brand-violet">{TYPE_LABEL[type]}{tierSuffix(tier)}</p>
        <RatingSummary average={data.ratingAverage} count={data.ratingCount} students={data.students} favorites={data.favorites} />
        {!!data.priceRial && <p className="text-2xl font-bold">{toman(data.priceRial)}</p>}
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        {owned && (playing ?? lessons[0]) && (
          <button type="button" className={BUTTON} onClick={() => play((playing ?? lessons[0])!)}>{watchLabel}</button>
        )}
        {/* Offered only once we know the course is neither theirs nor already open to them. */}
        {!!data.priceRial && (access.status === 401
          ? <Link className={BUTTON} to="/account">برای خرید وارد حساب شوید</Link>
          : mine.status === 404 && (access.status === 403 || access.status === 404) && <BuyButton courseId={courseId} priceRial={data.priceRial} onBought={access.reload} />)}
        <dl className="grid grid-cols-2 gap-3 border-t border-brand-moss/20 pt-3 text-center">
          {facts.map(([name, value]) => (
            <div key={name}>
              <dt className="text-sm opacity-70">{name}</dt>
              <dd className="font-bold">{value}</dd>
            </div>
          ))}
        </dl>
        {(isCourseOwner || canSuspend || me?.role === 'OWNER') && (
          <div className="flex flex-wrap gap-2 border-t border-brand-moss/20 pt-3">
            {(me?.role === 'ADMIN' || me?.role === 'OWNER') && <Link className="link self-center" to={`/admin/courses/${courseId}/edit`}>ویرایش دوره</Link>}
            {isCourseOwner && <button type="button" className={danger} disabled={busy} onClick={archive}>بایگانی دوره</button>}
            {canSuspend && <button type="button" className={danger} disabled={busy} onClick={() => setSuspending(true)}>توقیف دوره</button>}
            {me?.role === 'OWNER' && <button type="button" className={danger} disabled={busy} onClick={() => setPurging(true)}>حذف کامل</button>}
          </div>
        )}
      </aside>
      {purging && (
        <Modal title="حذف کامل دوره" onClose={() => setPurging(false)}>
          <p>دوره‌ی «{title}» با همه‌ی درس‌ها و ویدیوهایش از سایت و از آروان پاک می‌شود و برگشت ندارد.</p>
          <p className="text-sm opacity-80">اگر کسی این دوره را خریده، پول کامل او از درآمد استاد کسر و به کیف پولش برمی‌گردد و دسترسی‌اش قطع می‌شود.</p>
          <div className="flex justify-end gap-2">
            <button type="button" className="rounded-full border border-brand-moss/30 px-4 py-2" onClick={() => setPurging(false)}>انصراف</button>
            <button type="button" className={danger} disabled={busy} onClick={deleteForGood}>حذف کامل</button>
          </div>
        </Modal>
      )}
      {suspending && (
        <SuspendCourseDialog courseTitle={title} busy={busy}
          onCancel={() => setSuspending(false)} onConfirm={suspend} />
      )}
    </article>
  )
}
