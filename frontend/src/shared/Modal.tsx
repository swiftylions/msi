import { X } from 'lucide-react'
import { type ReactNode, useEffect } from 'react'
import { tr } from './i18n'

/** A small dialog over the page, so a quick task never takes the user away from where they are. */
export function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => { if (event.key === 'Escape') onClose() }
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/60 p-4"
      onMouseDown={(event) => { if (event.target === event.currentTarget) onClose() }}>
      <section role="dialog" aria-modal="true" aria-label={title}
        className="flex max-h-[90vh] w-full max-w-md flex-col gap-4 overflow-y-auto rounded-3xl bg-paper p-5 text-start shadow-xl">
        <div className="flex items-center justify-between gap-2">
          <h2 className="text-lg font-bold">{title}</h2>
          <button type="button" onClick={onClose} aria-label={tr('بستن', 'Close')}
            className="rounded-full p-1.5 transition hover:bg-brand-moss/20"><X size={20} strokeWidth={1.75} aria-hidden /></button>
        </div>
        {children}
      </section>
    </div>
  )
}
