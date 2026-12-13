import { useEffect, useState } from 'react'
import { subscribeToasts, type ToastMessage } from './toast'

export function ToastHost() {
  const [toast, setToast] = useState<ToastMessage | null>(null)

  useEffect(() => subscribeToasts(setToast), [])

  useEffect(() => {
    if (!toast) return
    const timeout = window.setTimeout(() => setToast(null), 4500)
    return () => window.clearTimeout(timeout)
  }, [toast])

  if (!toast) return null

  return (
    <div className="fixed inset-x-4 bottom-4 z-[100] mx-auto flex max-w-md items-center justify-between gap-3 rounded-xl bg-brand-moss px-4 py-3 text-white shadow-xl"
      role="status" aria-live="polite">
      <span>{toast.message}</span>
      <button type="button" className="shrink-0 rounded px-2 py-1 text-white/80 hover:text-white"
        aria-label="بستن اعلان" onClick={() => setToast(null)}>×</button>
    </div>
  )
}
