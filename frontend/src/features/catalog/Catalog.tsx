import { type FormEvent, useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useReveal } from '../../shared/useReveal'
import { useTitle } from '../../shared/useTitle'
import { LEVEL_LABEL, TIER_LABEL, TYPE_LABEL } from '../courses/types'
import { CourseCard } from './CourseCard'
import { type Category, categoryValue, DURATION_LABEL, matchesText, searchParams } from './filters'
import type { PublicCourse } from './types'
import { tr } from '../../shared/i18n'

const FILTERS = [
  { name: 'type', get label() { return tr('نوع دوره', 'Course type') }, options: TYPE_LABEL },
  { name: 'level', get label() { return tr('سطح', 'Level') }, options: LEVEL_LABEL },
  { name: 'duration', get label() { return tr('مدت', 'Duration') }, options: DURATION_LABEL },
]

/** The home page. Search and filters live in the URL, so results can be shared. */
export function Catalog() {
  useTitle()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const wanted = params.get('q') ?? ''
  const { data, status, url } = useLoad<{ items: PublicCourse[]; hasMore: boolean }>(
    `/api/catalog?${params}`,
    20_000, // a course published meanwhile shows up without a reload
  )
  // What is typed now. The list narrows at once from what is loaded; the server follows a moment later.
  const [text, setText] = useState(wanted)
  useEffect(() => setText(wanted), [wanted])
  useEffect(() => {
    if (text === wanted) return
    const timer = setTimeout(() => {
      const next = new URLSearchParams(params)
      if (text.trim()) next.set('q', text)
      else next.delete('q')
      next.delete('page')
      setParams(next, { replace: true })
    }, 350)
    return () => clearTimeout(timer)
  }, [text, wanted, params, setParams])
  // The loaded list answers an older search while the server is still working on this one.
  const catching = text !== wanted || (url !== undefined && url !== `/api/catalog?${params}`)
  const items = data && catching ? data.items.filter((c) => matchesText(c, text)) : data?.items

  const categories = useLoad<Category[]>('/api/categories').data ?? []
  const grid = useRef<HTMLUListElement>(null)
  useReveal(grid, items?.map((c) => c.id).join() ?? '')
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
    <section className="flex w-full max-w-6xl flex-col gap-6 text-start">
      <header className="flex flex-col gap-2 py-6 sm:py-10">
        <h1 className="bg-gradient-to-l from-brand-sky via-brand-violet to-brand-moss bg-clip-text text-3xl font-bold text-transparent sm:text-5xl">
          {tr('موسیقی و صدا را از استادها یاد بگیرید', 'Learn music and audio from the people who do it')}
        </h1>
        <p className="max-w-2xl text-lg opacity-80">{tr('دوره‌های آهنگسازی، میکس، مسترینگ و ساخت صدا، هر وقت و هر جا که بخواهید.', 'Courses in composing, mixing, mastering and sound design, whenever and wherever you like.')}</p>
      </header>
      {/* Remounted when the URL changes, so the fields follow back and forward. */}
      <form key={`${[...params].filter(([k]) => k !== 'q')}|${categories.length}`} role="search" onSubmit={search} className="grid items-end gap-3 rounded-3xl border border-brand-moss/20 bg-brand-moss/10 p-4 backdrop-blur sm:grid-cols-2 lg:grid-cols-4">
        <label className="sm:col-span-2">
          {tr('جستجو', 'Search')}
          <input className={INPUT} type="search" name="q" maxLength={100} value={text}
            onChange={(e) => setText(e.target.value)} />
        </label>
        {FILTERS.map((filter) => (
          <label key={filter.name}>
            {filter.label}
            <select className={INPUT} name={filter.name} defaultValue={params.get(filter.name) ?? ''}>
              <option value="">{tr('همه', 'All')}</option>
              {Object.entries(filter.options).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
            </select>
          </label>
        ))}
        <label>
          {tr('مرتب‌سازی', 'Sort by')}
          <select className={INPUT} name="sort" defaultValue={params.get('sort') ?? ''}>
            <option value="">{tr('جدیدترین', 'Newest')}</option>
            <option value="POPULAR">{tr('محبوب‌ترین', 'Most popular')}</option>
            <option value="MOST_LOVED">{tr('بیشترین علاقه‌مندی', 'Most loved')}</option>
            <option value="PRICE_ASC">{tr('ارزان‌ترین', 'Cheapest')}</option>
            <option value="PRICE_DESC">{tr('گران‌ترین', 'Most expensive')}</option>
            <option value="TOP_RATED">{tr('بالاترین امتیاز', 'Top rated')}</option>
            <option value="OLDEST">{tr('قدیمی‌ترین', 'Oldest')}</option>
            <option value="TITLE">{tr('نام دوره (الفبا)', 'Title (A–Z)')}</option>
          </select>
        </label>
        <label className="max-w-full">
          {tr('دسته', 'Category')}
          <select className={INPUT} name="topic" defaultValue={categoryValue(params)}>
            <option value="">{tr('همه', 'All')}</option>
            {categories.map((group) => (
              <optgroup key={group.name} label={group.name}>
                <option value={`group:${group.name}`}>{tr('همه‌ی ', 'All of ')}{group.name}</option>
                {group.categories.map((name) => <option key={name} value={`category:${name}`}>{name}</option>)}
              </optgroup>
            ))}
          </select>
        </label>
        <fieldset className="flex flex-wrap gap-3">
          <legend>{tr('رده', 'Tier')}</legend>
          {Object.entries(TIER_LABEL).map(([key, label]) => (
            <label key={key} className="flex items-center gap-1">
              <input type="checkbox" name="tier" value={key} defaultChecked={params.getAll('tier').includes(key)} />
              {label}
            </label>
          ))}
        </fieldset>
        <button type="submit" className={BUTTON}>{tr('نمایش', 'Show')}</button>
        {filtered && <Link className="link" to="/">{tr('پاک‌کردن فیلترها', 'Clear filters')}</Link>}
      </form>

      {catching && data && (
        <p role="status" className="text-sm">{tr('نتیجه‌ی موقت از دوره‌های بارگذاری‌شده؛ جستجوی کامل در حال انجام است…', 'Temporary results from the courses already loaded; the full search is running…')}</p>
      )}
      {!data || !items ? <LoadState status={status} /> : items.length === 0 ? <p>{catching ? '…' : tr('دوره‌ای پیدا نشد.', 'No courses found.')}</p> : (
        <ul ref={grid} className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" aria-busy={catching}>
          {items.map((c) => <CourseCard key={c.id} course={c} />)}
        </ul>
      )}

      {data && (page > 0 || data.hasMore) && (
        <nav aria-label={tr('صفحه‌بندی', 'Pages')} className="flex justify-center gap-2">
          <button type="button" className={BUTTON} disabled={page === 0} onClick={() => goTo(page - 1)}>{tr('قبلی', 'Previous')}</button>
          <button type="button" className={BUTTON} disabled={!data.hasMore} onClick={() => goTo(page + 1)}>{tr('بعدی', 'Next')}</button>
        </nav>
      )}
    </section>
  )
}
