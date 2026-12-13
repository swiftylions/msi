import { type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { coverUrl } from '../courses/cover'
import { LEVEL_LABEL, TIER_LABEL, TYPE_LABEL } from '../courses/types'
import { hashtag } from '../courses/TopicPicker'
import { type Category, categoryValue, DURATION_LABEL, searchParams } from './filters'
import type { PublicCourse } from './types'

const FILTERS = [
  { name: 'type', label: 'نوع دوره', options: TYPE_LABEL },
  { name: 'level', label: 'سطح', options: LEVEL_LABEL },
  { name: 'duration', label: 'مدت', options: DURATION_LABEL },
]

/** The home page. Search and filters live in the URL, so results can be shared. */
export function Catalog() {
  useTitle()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const { data, status } = useLoad<{ items: PublicCourse[]; hasMore: boolean }>(
    `/api/catalog?${params}`,
  )

  const categories = useLoad<Category[]>('/api/categories').data ?? []
  const filtered = [...params.keys()].some((key) => key !== 'page')

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setParams(searchParams(new FormData(event.currentTarget)))
  }

  const goTo = (target: number) => {
    const next = new URLSearchParams(params)
    next.set('page', String(target))
    setParams(next)
  }

  return (
    <section className="flex w-full max-w-4xl flex-col gap-4 text-right">
      {/* Remounted when the URL changes, so the fields follow back and forward. */}
      <form key={`${params}|${categories.length}`} role="search" onSubmit={search} className="flex flex-wrap items-end gap-2">
        <label className="min-w-48 flex-1">
          جستجو
          <input className={INPUT} type="search" name="q" maxLength={100} defaultValue={params.get('q') ?? ''} />
        </label>
        {FILTERS.map((filter) => (
          <label key={filter.name}>
            {filter.label}
            <select className={INPUT} name={filter.name} defaultValue={params.get(filter.name) ?? ''}>
              <option value="">همه</option>
              {Object.entries(filter.options).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
            </select>
          </label>
        ))}
        <label className="max-w-full">
          دسته
          <select className={INPUT} name="topic" defaultValue={categoryValue(params)}>
            <option value="">همه</option>
            {categories.map((group) => (
              <optgroup key={group.name} label={group.name}>
                <option value={`group:${group.name}`}>همه‌ی {group.name}</option>
                {group.categories.map((name) => <option key={name} value={`category:${name}`}>{name}</option>)}
              </optgroup>
            ))}
          </select>
        </label>
        <fieldset className="flex gap-3">
          <legend>رده</legend>
          {Object.entries(TIER_LABEL).map(([key, label]) => (
            <label key={key} className="flex items-center gap-1">
              <input type="checkbox" name="tier" value={key} defaultChecked={params.getAll('tier').includes(key)} />
              {label}
            </label>
          ))}
        </fieldset>
        <button type="submit" className={BUTTON}>نمایش</button>
        {filtered && <Link className="underline" to="/">پاک‌کردن فیلترها</Link>}
      </form>

      {!data ? <LoadState status={status} /> : data.items.length === 0 ? <p>دوره‌ای پیدا نشد.</p> : (
        <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {data.items.map((c) => (
            <li key={c.id} className="rounded-lg border border-brand-moss/20 p-4 break-words">
              {c.cover && (
                <img className="mb-2 aspect-video w-full rounded object-cover" src={coverUrl(c.id, c.cover)} alt=""
                  loading="lazy" />
              )}
              <h2 className="font-bold">
                <Link className="underline" to={`/courses/${c.id}`}>{c.details.title}</Link>
              </h2>
              <p className="text-sm text-brand-violet">
                {c.details.topics.map(hashtag).join(' ')}، {TYPE_LABEL[c.details.type]}، {LEVEL_LABEL[c.details.level]}
              </p>
              {c.instructor && <p className="text-sm">{c.instructor.displayName}</p>}
            </li>
          ))}
        </ul>
      )}

      {data && (page > 0 || data.hasMore) && (
        <nav aria-label="صفحه‌بندی" className="flex justify-center gap-2">
          <button type="button" className={BUTTON} disabled={page === 0} onClick={() => goTo(page - 1)}>قبلی</button>
          <button type="button" className={BUTTON} disabled={!data.hasMore} onClick={() => goTo(page + 1)}>بعدی</button>
        </nav>
      )}
    </section>
  )
}
