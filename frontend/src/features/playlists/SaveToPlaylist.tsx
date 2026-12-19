import { ChevronDown, Heart, ListPlus, Plus } from 'lucide-react'
import { type FormEvent, useEffect, useRef, useState } from 'react'
import { send } from '../../shared/api'
import { useLoad } from '../../shared/useLoad'
import type { Mine } from './types'
import { useAction } from './useAction'

/** The heart and the playlist menu on a course page. Everything happens here; the user never leaves the course. */
export function SaveToPlaylist({ courseId }: { courseId: string }) {
  const containing = useLoad<{ favorite: boolean; playlistIds: string[] }>(`/api/my-playlists/containing/${courseId}`)
  const mine = useLoad<Mine>('/api/my-playlists')
  const { run, busy, error } = useAction(containing.reload)
  const [open, setOpen] = useState(false)
  const [title, setTitle] = useState('')
  const box = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const away = (event: MouseEvent) => { if (!box.current?.contains(event.target as Node)) setOpen(false) }
    document.addEventListener('mousedown', away)
    return () => document.removeEventListener('mousedown', away)
  }, [open])

  if (!containing.data?.playlistIds || !mine.data?.custom) return null
  const { favorite, playlistIds } = containing.data
  const toggle = (list: string, on: boolean) =>
    run(on ? 'PUT' : 'DELETE', `/api/my-playlists/${list}/courses/${courseId}`)

  async function create(event: FormEvent) {
    event.preventDefault()
    if (!title.trim()) return
    const response = await send('POST', '/api/my-playlists', { title: title.trim(), visibility: 'PRIVATE' })
    if (!response.ok) return
    const { id } = (await response.json()) as { id: string }
    setTitle('')
    await toggle(id, true)
    mine.reload()
  }

  return (
    <div className="flex items-center gap-1">
      {/* Only the heart: pale red on hover, solid red once the server has saved it. */}
      <button type="button" aria-pressed={favorite} aria-label="مورد علاقه" disabled={busy}
        onClick={() => toggle('favorites', !favorite)}
        className={`group rounded-full p-2 transition ${favorite ? 'text-brand-red' : 'hover:text-brand-red/70'}`}>
        <Heart size={24} strokeWidth={1.75} className={favorite ? 'fill-brand-red' : 'group-hover:fill-brand-red/20'} aria-hidden />
      </button>
      <div ref={box} className="relative">
        <button type="button" aria-expanded={open} onClick={() => setOpen(!open)}
          className="flex items-center gap-2 rounded-full px-3 py-2 transition hover:bg-brand-moss/15">
          <ListPlus size={20} strokeWidth={1.75} aria-hidden />
          افزودن به پلی‌لیست
          <ChevronDown size={16} strokeWidth={1.75} className={open ? 'rotate-180' : ''} aria-hidden />
        </button>
        {open && (
          <div className="absolute end-0 top-full z-20 mt-1 flex w-64 flex-col gap-1 rounded-2xl border border-brand-moss/20 bg-paper p-2 shadow-xl">
            {mine.data.custom.length === 0 && <p className="px-2 py-1 text-sm opacity-70">هنوز پلی‌لیستی ندارید.</p>}
            {mine.data.custom.map((p) => (
              <label key={p.id} className="flex cursor-pointer items-center gap-2 rounded-xl px-2 py-1.5 hover:bg-brand-moss/15">
                <input type="checkbox" disabled={busy} checked={playlistIds.includes(p.id)}
                  onChange={(e) => toggle(p.id, e.target.checked)} />
                {p.title}
              </label>
            ))}
            <form onSubmit={create} className="mt-1 flex items-center gap-1 border-t border-brand-moss/20 pt-2">
              <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={100} placeholder="پلی‌لیست جدید"
                aria-label="نام پلی‌لیست جدید" className="min-w-0 flex-1 rounded-full border border-brand-moss/30 px-3 py-1" />
              <button type="submit" aria-label="ساختن پلی‌لیست" disabled={busy || !title.trim()}
                className="rounded-full bg-action p-1.5 text-white disabled:opacity-50"><Plus size={18} aria-hidden /></button>
            </form>
          </div>
        )}
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </div>
  )
}
