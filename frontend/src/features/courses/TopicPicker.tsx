import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

const MAX = 5

export const hashtag = (name: string) => `#${name.replaceAll(' ', '_')}`

/** Categories are picked from the site's fixed list and shown as hashtags. */
export function TopicPicker({ value, onChange }: { value: string[]; onChange: (value: string[]) => void }) {
  const { data } = useLoad<{ name: string; categories: string[] }[]>('/api/categories')

  return (
    <div className="flex flex-col gap-2">
      <label>
        دسته‌بندی (حداکثر ۵)
        <select className={INPUT} value="" disabled={value.length >= MAX}
          onChange={(e) => e.target.value && onChange([...value, e.target.value])}>
          <option value="">انتخاب کنید…</option>
          {data?.map((group) => (
            <optgroup key={group.name} label={group.name}>
              {group.categories.filter((name) => !value.includes(name))
                .map((name) => <option key={name}>{name}</option>)}
            </optgroup>
          ))}
        </select>
      </label>
      <ul className="flex flex-wrap gap-2">
        {value.map((name) => (
          <li key={name}>
            <button type="button" className="rounded-full bg-brand-violet/20 px-3 py-1"
              aria-label={`حذف ${name}`} onClick={() => onChange(value.filter((v) => v !== name))}>
              {hashtag(name)} ×
            </button>
          </li>
        ))}
      </ul>
    </div>
  )
}
