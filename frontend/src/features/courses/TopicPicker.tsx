import { type ReactNode, useState } from 'react'
import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

const MAX = 5

// Isolated, so a Latin name reads "#EQ" inside right-to-left text.
export const hashtag = (name: string) => `\u2068#${name.replaceAll(' ', '_')}\u2069`

type Category = { name: string; categories: string[] }

const useCategories = () => useLoad<Category[]>('/api/categories').data ?? []

/** The chosen subcategories, each under the name of its category. */
function Grouped({ categories, names, item }: {
  categories: Category[]
  names: string[]
  item: (name: string) => ReactNode
}) {
  const groups = categories
    .map((c) => ({ name: c.name, chosen: names.filter((n) => c.categories.includes(n)) }))
    .filter((g) => g.chosen.length > 0)
  const unknown = names.filter((n) => !categories.some((c) => c.categories.includes(n)))
  if (unknown.length > 0) groups.push({ name: 'سایر', chosen: unknown })

  return (
    <ul className="flex flex-col gap-2">
      {groups.map((group) => (
        <li key={group.name}>
          <span className="block text-sm font-bold">{group.name}</span>
          <ul className="flex flex-wrap gap-2">
            {group.chosen.map((name) => <li key={name}>{item(name)}</li>)}
          </ul>
        </li>
      ))}
    </ul>
  )
}

export function TopicList({ names, item = hashtag }: { names: string[]; item?: (name: string) => ReactNode }) {
  return <Grouped categories={useCategories()} names={names} item={item} />
}

/** A category, then one of its subcategories; the chosen ones show as hashtags. */
export function TopicPicker({ value, onChange }: { value: string[]; onChange: (value: string[]) => void }) {
  const categories = useCategories()
  const [category, setCategory] = useState('')
  const subcategories = categories.find((c) => c.name === category)?.categories ?? []

  return (
    <fieldset className="flex flex-col gap-2">
      <legend className="font-bold">دسته‌بندی (حداکثر ۵ زیردسته)</legend>
      <label>
        دسته
        <select className={INPUT} value={category} onChange={(e) => setCategory(e.target.value)}>
          <option value="">انتخاب دسته…</option>
          {categories.map((c) => <option key={c.name}>{c.name}</option>)}
        </select>
      </label>
      <label>
        زیردسته
        <select className={INPUT} value="" disabled={!category || value.length >= MAX}
          onChange={(e) => e.target.value && onChange([...value, e.target.value])}>
          <option value="">{category ? 'انتخاب زیردسته…' : 'اول دسته را انتخاب کنید'}</option>
          {subcategories.filter((n) => !value.includes(n)).map((n) => <option key={n}>{n}</option>)}
        </select>
      </label>
      <Grouped categories={categories} names={value}
        item={(name) => (
          <button type="button" className="rounded-full bg-brand-violet/20 px-3 py-1"
            aria-label={`حذف ${name}`} onClick={() => onChange(value.filter((v) => v !== name))}>
            {hashtag(name)} ×
          </button>
        )} />
    </fieldset>
  )
}
