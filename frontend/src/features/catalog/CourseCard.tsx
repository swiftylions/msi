import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { coverUrl } from '../courses/cover'
import { LEVEL_LABEL, TYPE_LABEL } from '../courses/types'
import { hashtag } from '../courses/TopicPicker'
import { toman } from '../pricing/price'
import type { PublicCourse } from './types'
import { tr } from '../../shared/i18n'

/** One course in any list, always with its publisher's name. */
export function CourseCard({ course: c, children }: { course: PublicCourse; children?: ReactNode }) {
  return (
    <li className="rounded-lg border border-brand-moss/20 p-4 break-words">
      {c.cover && (
        <img className="mb-2 aspect-video w-full rounded object-cover" src={coverUrl(c.id, c.cover)} alt=""
          loading="lazy" />
      )}
      <h3 className="font-bold">
        <Link className="underline" to={`/courses/${c.id}`}>{c.details.title}</Link>
      </h3>
      {c.instructor && (
        <p className="text-sm">
          <Link to={`/${c.instructor.username}`}>{c.instructor.displayName}</Link>
        </p>
      )}
      <p className="text-sm text-brand-violet">
        {[...c.details.topics.map(hashtag), TYPE_LABEL[c.details.type], LEVEL_LABEL[c.details.level]].join(tr('، ', ', '))}
      </p>
      {!!c.priceRial && <p className="font-bold">{toman(c.priceRial)}</p>}
      {children}
    </li>
  )
}
