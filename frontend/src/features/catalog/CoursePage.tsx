import { Link, useParams } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { coverUrl } from '../courses/cover'
import { LEVEL_LABEL, tierSuffix, TYPE_LABEL } from '../courses/types'
import { hashtag, TopicList } from '../courses/TopicPicker'
import type { PublicCourse } from './types'

export function CoursePage() {
  const { id = '' } = useParams()
  return <Course key={id} id={id} />
}

function Course({ id }: { id: string }) {
  const { data, status } = useLoad<PublicCourse>(`/api/catalog/${encodeURIComponent(id)}`)
  useTitle(data?.details.title)
  if (!data) return <LoadState status={status} />
  const { title, topics, type, level, tier, description } = data.details

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-right break-words">
      <h2 className="text-2xl font-bold">{title}</h2>
      {data.cover && <img className="aspect-video w-full rounded-lg object-cover" src={coverUrl(data.id, data.cover)} alt="" />}
      <p className="text-brand-violet">{TYPE_LABEL[type]}، {LEVEL_LABEL[level]}{tierSuffix(tier)}</p>
      <TopicList names={topics}
        item={(name) => <Link className="underline" to={`/?q=${encodeURIComponent(name)}`}>{hashtag(name)}</Link>} />
      {data.instructor && (
        <p>
          مدرس: <Link className="underline" to={`/${data.instructor.username}`}>{data.instructor.displayName}</Link>
        </p>
      )}
      <p className="whitespace-pre-line">{description}</p>
      {data.lessons.length > 0 && (
        <section>
          <h3 className="font-bold">سرفصل‌ها</h3>
          <ol className="list-inside list-decimal">
            {data.lessons.map((lesson, i) => <li key={i}>{lesson}</li>)}
          </ol>
        </section>
      )}
      <Link className="underline" to="/">همه‌ی دوره‌ها</Link>
    </article>
  )
}
