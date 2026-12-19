import { GraduationCap, Heart, ListMusic, Plus, Presentation } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { Owned } from './PlaylistPage'
import { BUILT_IN, type Mine, type Visibility } from './types'
import { useAction } from './useAction'

const ICON = { size: 18, strokeWidth: 1.75, 'aria-hidden': true } as const
const ROW = 'flex w-full items-center gap-3 rounded-full px-4 py-2 text-start transition hover:bg-brand-moss/15'

function PublicSwitch({ name, visibility, busy, onChange }: {
  name: string
  visibility: Visibility
  busy: boolean
  onChange: (next: Visibility) => void
}) {
  return (
    <label className="flex items-center gap-2 text-sm">
      <input type="checkbox" disabled={busy} checked={visibility === 'PUBLIC'} aria-label={`عمومی بودن ${name}`}
        onChange={(e) => onChange(e.target.checked ? 'PUBLIC' : 'PRIVATE')} />
      در پروفایلم دیده شود
    </label>
  )
}

/** The lists on the left, what is inside the chosen one on the right: add and remove both happen here. */
export function MyPlaylists() {
  useTitle('پلی‌لیست‌های من')
  const { data, status, reload } = useLoad<Mine>('/api/my-playlists')
  const { run, busy, error } = useAction(reload)
  const [selected, setSelected] = useState('favorites')
  const [title, setTitle] = useState('')
  if (!data) return <LoadState status={status} />

  const favorites = data.builtIn.find((p) => p.kind === 'FAVORITES')
  const current = data.custom.find((p) => p.id === selected)
  const builtInPanel = selected === 'purchased' ? data.builtIn.find((p) => p.kind === 'PURCHASED')
    : selected === 'uploaded' ? data.builtIn.find((p) => p.kind === 'UPLOADED') : undefined

  async function create(event: FormEvent) {
    event.preventDefault()
    if (!title.trim()) return
    const response = await run('POST', '/api/my-playlists', { title: title.trim(), visibility: 'PRIVATE' })
    if (response) setTitle('')
  }

  return (
    <section className="grid w-full max-w-4xl gap-6 text-start md:grid-cols-[16rem_minmax(0,1fr)]">
      <div className="flex flex-col gap-1">
        <h2 className="px-2 pb-2 text-xl font-bold">پلی‌لیست‌های من</h2>
        <button type="button" onClick={() => setSelected('favorites')}
          className={`${ROW} ${selected === 'favorites' ? 'bg-brand-moss/25 font-bold' : ''}`}>
          <Heart {...ICON} /> <span className="flex-1">{BUILT_IN.FAVORITES.title}</span>
        </button>
        {data.custom.map((p) => (
          <button key={p.id} type="button" onClick={() => setSelected(p.id)}
            className={`${ROW} ${selected === p.id ? 'bg-brand-moss/25 font-bold' : ''}`}>
            <ListMusic {...ICON} /> <span className="flex-1">{p.title}</span>
            <span className="text-sm opacity-70">{p.courses.toLocaleString('fa')}</span>
          </button>
        ))}
        <form onSubmit={create} className="mt-2 flex items-center gap-1 px-1">
          <input className={INPUT + ' !rounded-full'} value={title} onChange={(e) => setTitle(e.target.value)} maxLength={100}
            placeholder="پلی‌لیست جدید" aria-label="پلی‌لیست جدید" />
          <button type="submit" aria-label="ساختن پلی‌لیست" disabled={busy || !title.trim()}
            className="rounded-full bg-action p-2 text-white disabled:opacity-50"><Plus size={18} aria-hidden /></button>
        </form>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <div className="mt-3 flex flex-col gap-1 border-t border-brand-moss/20 pt-3">
          <button type="button" onClick={() => setSelected('purchased')}
            className={`${ROW} ${selected === 'purchased' ? 'bg-brand-moss/25 font-bold' : ''}`}>
            <GraduationCap {...ICON} /> {BUILT_IN.PURCHASED.title}
          </button>
          <button type="button" onClick={() => setSelected('uploaded')}
            className={`${ROW} ${selected === 'uploaded' ? 'bg-brand-moss/25 font-bold' : ''}`}>
            <Presentation {...ICON} /> {BUILT_IN.UPLOADED.title}
          </button>
        </div>
      </div>

      <div className="flex min-w-0 flex-col gap-3">
        {builtInPanel ? (
          <div className="flex flex-col gap-3">
            <h3 className="text-lg font-bold">{BUILT_IN[builtInPanel.kind].title}</h3>
            <p className="text-sm opacity-80">
              {builtInPanel.kind === 'PURCHASED'
                ? 'دوره‌هایی که خریده‌اید. اگر روشن کنید، در پروفایل عمومی‌تان دیده می‌شوند.'
                : 'دوره‌هایی که خودتان بارگذاری کرده‌اید. اگر روشن کنید، در پروفایل عمومی‌تان دیده می‌شوند.'}
            </p>
            <PublicSwitch name={BUILT_IN[builtInPanel.kind].title} visibility={builtInPanel.visibility} busy={busy}
              onChange={(visibility) => run('PUT', `/api/my-playlists/visibility/${builtInPanel.kind}`, { visibility })} />
            <Link className="link self-start" to={BUILT_IN[builtInPanel.kind].path}>دیدن دوره‌ها</Link>
          </div>
        ) : (
          <Owned key={selected} id={selected} onChanged={reload}
            onDeleted={() => { setSelected('favorites'); reload() }} />
        )}
        {selected === 'favorites' && favorites && (
          <PublicSwitch name={BUILT_IN.FAVORITES.title} visibility={favorites.visibility} busy={busy}
            onChange={(visibility) => run('PUT', '/api/my-playlists/visibility/FAVORITES', { visibility })} />
        )}
        {current && (
          <PublicSwitch name={current.title} visibility={current.visibility} busy={busy}
            onChange={(visibility) => run('PUT', `/api/my-playlists/${current.id}`, { title: current.title, visibility })} />
        )}
      </div>
    </section>
  )
}
