import { type FormEvent } from 'react'
import { Link } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { BUILT_IN, type Mine, type Visibility } from './types'
import { useAction } from './useAction'

function PublicSwitch({ name, visibility, busy, onChange }: {
  name: string
  visibility: Visibility
  busy: boolean
  onChange: (next: Visibility) => void
}) {
  return (
    <label className="flex items-center gap-1 text-sm">
      <input type="checkbox" disabled={busy} checked={visibility === 'PUBLIC'} aria-label={`عمومی بودن ${name}`}
        onChange={(e) => onChange(e.target.checked ? 'PUBLIC' : 'PRIVATE')} />
      در پروفایلم دیده شود
    </label>
  )
}

export function MyPlaylists() {
  useTitle('پلی‌لیست‌های من')
  const { data, status, reload } = useLoad<Mine>('/api/my-playlists')
  const { run, busy, error } = useAction(reload)
  if (!data) return <LoadState status={status} />

  async function create(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const values = new FormData(form)
    const created = await run('POST', '/api/my-playlists', {
      title: values.get('title'),
      visibility: values.get('public') ? 'PUBLIC' : 'PRIVATE',
    })
    if (created) form.reset()
  }

  const row = 'flex flex-wrap items-center gap-3 rounded-lg border border-brand-moss/20 p-3'

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-right">
      <h2 className="text-xl font-bold">پلی‌لیست‌های من</h2>
      <ul className="flex flex-col gap-2">
        {data.builtIn.map((p) => (
          <li key={p.kind} className={row}>
            <Link className="flex-1 font-bold underline" to={BUILT_IN[p.kind].path}>{BUILT_IN[p.kind].title}</Link>
            <PublicSwitch name={BUILT_IN[p.kind].title} visibility={p.visibility} busy={busy}
              onChange={(visibility) => run('PUT', `/api/my-playlists/visibility/${p.kind}`, { visibility })} />
          </li>
        ))}
        {data.custom.map((p) => (
          <li key={p.id} className={row}>
            <Link className="flex-1 underline" to={`/account/playlists/${p.id}`}>{p.title}</Link>
            <span className="text-sm">{p.courses.toLocaleString('fa')} دوره</span>
            <PublicSwitch name={p.title} visibility={p.visibility} busy={busy}
              onChange={(visibility) => run('PUT', `/api/my-playlists/${p.id}`, { title: p.title, visibility })} />
          </li>
        ))}
      </ul>
      <form onSubmit={create} className="flex flex-wrap items-end gap-2">
        <label className="min-w-40 flex-1">
          پلی‌لیست جدید
          <input className={INPUT} name="title" required maxLength={100} />
        </label>
        <label className="flex items-center gap-1">
          <input type="checkbox" name="public" />
          عمومی
        </label>
        <button type="submit" className={BUTTON} disabled={busy}>ساختن</button>
      </form>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <Link className="underline" to="/account">بازگشت به حساب</Link>
    </section>
  )
}
