import { type CourseDetails, FIELD_LABEL } from './types'

type Props = { details: CourseDetails; name: 'outcomes' | 'requirements' | 'audience' }

/** One of the course's three lists with its heading; nothing when it is empty. */
export function GoalList({ details, name }: Props) {
  const items = details[name].map((item) => item.trim()).filter(Boolean)
  if (items.length === 0) return null
  const learn = name === 'outcomes'
  return (
    <section className={learn ? 'flex flex-col gap-2 rounded-2xl border border-brand-moss/20 p-4' : 'flex flex-col gap-2'}>
      <h3 className="text-lg font-bold">{FIELD_LABEL[name]}</h3>
      <ul className={learn ? 'grid gap-2 sm:grid-cols-2' : 'flex list-disc flex-col gap-1 ps-5'}>
        {items.map((item, i) => (
          <li key={i} className={learn ? 'flex gap-2' : undefined}>
            {learn && <span aria-hidden="true" className="text-brand-moss">✓</span>}
            {item}
          </li>
        ))}
      </ul>
    </section>
  )
}
