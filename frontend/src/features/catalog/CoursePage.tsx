import { Link, useParams } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { LEVEL_LABEL, TYPE_LABEL } from '../courses/types'
import { hashtag } from '../courses/TopicPicker'
import type { PublicCourse } from './types'

export function CoursePage() {
  const { id = '' } = useParams()
  return <Course key={id} id={id} />
}

function Course({ id }: { id: string }) {
  const { data, status } = useLoad<PublicCourse>(`/api/catalog/${encodeURIComponent(id)}`)
  useTitle(data?.details.title)
  if (!data) return <LoadState status={status} />
  const { title, topics, type, level, description } = data.details

  return (
    <article className="flex w-full max-w-2xl flex-col gap-3 text-right break-words">
      <h2 className="text-2xl font-bold">{title}</h2>
      <p className="text-brand-violet">{TYPE_LABEL[type]}، {LEVEL_LABEL[level]}</p>
      <p className="flex flex-wrap gap-2">
        {topics.map((name) => (
          <Link key={name} className="underline" to={`/?q=${encodeURIComponent(name)}`}>{hashtag(name)}</Link>
        ))}
      </p>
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
