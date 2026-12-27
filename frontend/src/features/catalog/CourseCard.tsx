import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { coverUrl } from '../courses/cover'
import { LEVEL_LABEL, TYPE_LABEL } from '../courses/types'
import { hashtag } from '../courses/TopicPicker'
import { toman } from '../pricing/price'
import { courseUrl } from './courseUrl'
import type { PublicCourse } from './types'
import { tr } from '../../shared/i18n'
import { HeartButton } from '../playlists/HeartButton'
import { RatingSummary } from './Stars'

/** One course in any list, always with its publisher's name. */
export function CourseCard({ course: c, children }: { course: PublicCourse; children?: ReactNode }) {
  return (
    <li className="group relative flex flex-col gap-3 rounded-3xl border border-brand-moss/20 bg-paper p-3 break-words shadow-s transition duration-300 hover:-translate-y-1 hover:shadow-m">
      <HeartButton courseId={c.id} />
      <div className="aspect-video w-full overflow-hidden rounded-2xl bg-brand-moss/15">
        {c.cover && (
          <img className="h-full w-full object-cover transition duration-500 group-hover:scale-105" src={coverUrl(c.id, c.cover)}
            alt="" loading="lazy" />
        )}
      </div>
      <div className="flex flex-1 flex-col gap-1 px-1">
        {/* The whole card opens the course: the title's link is stretched over it. */}
        <h3 className="text-lg leading-snug font-bold">
          <Link className="after:absolute after:inset-0 after:rounded-3xl hover:text-brand-violet" to={courseUrl(c)}>{c.details.title}</Link>
        </h3>
        {c.instructor && (
          <p className="relative z-10 w-fit text-sm opacity-80">
            <Link className="hover:text-brand-violet" to={`/${c.instructor.username}`}>{c.instructor.displayName}</Link>
          </p>
        )}
        <p className="text-sm text-brand-violet">
          {[...c.details.topics.map(hashtag), TYPE_LABEL[c.details.type], LEVEL_LABEL[c.details.level]].join(tr('، ', ', '))}
        </p>
      </div>
      <RatingSummary average={c.ratingAverage} count={c.ratingCount} students={c.students} favorites={c.favorites} className="px-1" />
      {!!c.priceRial && <p className="px-1 text-lg font-bold">{toman(c.priceRial)}</p>}
      {children && <div className="relative z-10">{children}</div>}
    </li>
  )
}
