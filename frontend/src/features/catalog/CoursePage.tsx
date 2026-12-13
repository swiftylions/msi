import { useRef, useState } from 'react'
import { Link, useParams } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { coverUrl } from '../courses/cover'
import { total } from '../courses/duration'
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
  const [playing, setPlaying] = useState<PublicLesson>()
  const player = useRef<HTMLDivElement>(null)
  if (!data) return <LoadState status={status} />
  const { title, topics, type, level, tier, description } = data.details
  const lessons = data.chapters.flatMap((c) => c.lessons)
  const firstPreview = lessons.find((l) => l.preview)
  const facts = [
    ['مدت', total(lessons)],
    ['درس‌ها', lessons.length.toLocaleString('fa')],
    ['سطح', LEVEL_LABEL[level]],
    ['به‌روزرسانی', data.publishedAt ? new Date(data.publishedAt).toLocaleDateString('fa-IR') : ''],
  ].filter(([, value]) => value)

  function play(lesson: PublicLesson) {
    setPlaying(lesson)
    player.current?.scrollIntoView?.({ behavior: 'smooth', block: 'nearest' })
  }

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-right break-words">
      <h2 className="text-2xl font-bold">{title}</h2>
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
      <p className="whitespace-pre-line">{description}</p>
      {data.chapters.length > 0 && (
        <Curriculum chapters={data.chapters} playing={playing?.id} onPlay={play} />
      )}
      <Link className="underline" to="/">همه‌ی دوره‌ها</Link>
    </article>
  )
}
