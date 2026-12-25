import { Check, Pencil, Plus, Trash2, X } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'

type Category = { id: string; name: string; courses: number }
type Group = { id: string; name: string; categories: Category[] }

/** What went wrong, in words, from the status and the server's reason. */
async function failure(response: Response): Promise<string> {
  if (response.status === 409) {
    const detail = String((await response.json().catch(() => ({}))).detail ?? '')
    return detail.includes('still use')
      ? 'هنوز دوره‌ای به این مورد وصل است؛ اول دوره‌ها را عوض کنید.'
      : 'این نام قبلاً وجود دارد.'
  }
  return response.status === 400 ? 'نام باید بین ۱ تا ۱۰۰ نویسه باشد.' : 'انجام نشد.'
}

/** The owner's page for course groups and categories; every change happens in place. */
export function AdminCategories() {
  const [version, setVersion] = useState(0)
  const list = useLoad<Group[]>(`/api/admin/categories?v=${version}`)

  /** Runs one change; on success reloads the list, otherwise says why. */
  async function act(method: 'POST' | 'PUT' | 'DELETE', url: string, body?: object): Promise<boolean> {
    const response = await send(method, url, body)
    if (response.ok) {
      setVersion((v) => v + 1)
      return true
    }
    showToast(await failure(response))
    return false
  }

  if (!list.data) return <LoadState status={list.status} />
  const groups = list.data
  return (
    <section className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">دسته‌بندی دوره‌ها</h2>
      <p className="text-sm opacity-80">
        تغییر نام یک دسته روی دوره‌های موجود هم اعمال می‌شود. دسته یا گروهی که دوره‌ای به آن وصل است حذف نمی‌شود.
      </p>
      <AddForm placeholder="نام گروه تازه" label="افزودن گروه" onAdd={(name) => act('POST', '/api/admin/category-groups', { name })} />
      {groups.map((g) => (
        <GroupCard key={g.id} group={g} groups={groups} act={act} />
      ))}
      <Link className="link" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}

function GroupCard({ group, groups, act }: {
  group: Group
  groups: Group[]
  act: (method: 'POST' | 'PUT' | 'DELETE', url: string, body?: object) => Promise<boolean>
}) {
  return (
    <div className="flex flex-col gap-2 rounded-2xl border border-brand-moss/30 p-3">
      <div className="flex items-center gap-2">
        <Name value={group.name} bold onSave={(name) => act('PUT', `/api/admin/category-groups/${group.id}`, { name })} />
        <span className="text-sm opacity-70">{group.categories.length.toLocaleString('fa')} دسته</span>
        <IconButton label={`حذف گروه ${group.name}`} onClick={() => {
          if (window.confirm(`گروه «${group.name}» و همه‌ی دسته‌هایش حذف شود؟`)) void act('DELETE', `/api/admin/category-groups/${group.id}`)
        }}><Trash2 size={18} aria-hidden /></IconButton>
      </div>
      <ul className="flex flex-col gap-1">
        {group.categories.map((c) => (
          <li key={c.id} className="flex flex-wrap items-center gap-2 rounded-xl bg-brand-moss/10 px-2 py-1">
            <Name value={c.name} onSave={(name) => act('PUT', `/api/admin/categories/${c.id}`, { name })} />
            <span className="text-sm opacity-70" title="تعداد دوره‌ها">{c.courses.toLocaleString('fa')} دوره</span>
            <select aria-label={`انتقال ${c.name} به گروه دیگر`} className="rounded-lg border border-brand-moss/30 p-1 text-sm"
              value={group.id} onChange={(e) => void act('PUT', `/api/admin/categories/${c.id}`, { groupId: e.target.value })}>
              {groups.map((other) => <option key={other.id} value={other.id}>{other.name}</option>)}
            </select>
            <IconButton label={`حذف ${c.name}`} onClick={() => {
              if (window.confirm(`دسته‌ی «${c.name}» حذف شود؟`)) void act('DELETE', `/api/admin/categories/${c.id}`)
            }}><Trash2 size={18} aria-hidden /></IconButton>
          </li>
        ))}
      </ul>
      <AddForm placeholder="نام دسته‌ی تازه" label={`افزودن دسته به ${group.name}`}
        onAdd={(name) => act('POST', `/api/admin/category-groups/${group.id}/categories`, { name })} />
    </div>
  )
}

function IconButton({ label, onClick, children }: { label: string; onClick: () => void; children: React.ReactNode }) {
  return (
    <button type="button" aria-label={label} title={label} onClick={onClick}
      className="rounded-full p-1.5 hover:bg-brand-moss/20">{children}</button>
  )
}

/** A name with a pencil: edit it right there. */
function Name({ value, bold, onSave }: { value: string; bold?: boolean; onSave: (name: string) => Promise<boolean> }) {
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(value)
  if (!editing) {
    return (
      <span className="flex flex-1 items-center gap-1">
        <span className={bold ? 'font-bold' : ''}>{value}</span>
        <IconButton label={`ویرایش ${value}`} onClick={() => { setDraft(value); setEditing(true) }}><Pencil size={16} aria-hidden /></IconButton>
      </span>
    )
  }
  async function save(event: FormEvent) {
    event.preventDefault()
    if (await onSave(draft)) setEditing(false)
  }
  return (
    <form onSubmit={save} className="flex flex-1 items-center gap-1">
      <input className={INPUT} value={draft} onChange={(e) => setDraft(e.target.value)} aria-label="نام" autoFocus maxLength={100} />
      <IconButton label="ذخیره" onClick={() => void save({ preventDefault() {} } as FormEvent)}><Check size={18} aria-hidden /></IconButton>
      <IconButton label="انصراف" onClick={() => setEditing(false)}><X size={18} aria-hidden /></IconButton>
    </form>
  )
}

function AddForm({ placeholder, label, onAdd }: { placeholder: string; label: string; onAdd: (name: string) => Promise<boolean> }) {
  const [name, setName] = useState('')
  async function submit(event: FormEvent) {
    event.preventDefault()
    if (name.trim() && (await onAdd(name))) setName('')
  }
  return (
    <form onSubmit={submit} className="flex items-center gap-2">
      <input className={INPUT} value={name} onChange={(e) => setName(e.target.value)} placeholder={placeholder} aria-label={placeholder} maxLength={100} />
      <button type="submit" className={BUTTON} aria-label={label}><Plus size={18} aria-hidden /> افزودن</button>
    </form>
  )
}
