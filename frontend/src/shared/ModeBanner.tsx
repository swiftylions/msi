import { useEffect, useState } from 'react'
import { tr } from './i18n'

type Mode = { payment: string; video: string; videoReady: boolean }

/** Tells everyone when payment is pretend or off, and when videos cannot be uploaded (no Arvan key). */
export function ModeBanner() {
  const [mode, setMode] = useState<Mode | null>(null)

  useEffect(() => {
    let current = true
    fetch('/api/site-mode')
      .then((res) => (res.ok ? res.json() : null))
      .then((data: Mode | null) => { if (current) setMode(data) })
      .catch(() => {})
    return () => { current = false }
  }, [])

  if (!mode) return null
  const notes: string[] = []
  if (mode.payment === 'mock') notes.push(tr('حالت آزمایشی: درگاه پرداخت ساختگی است و هیچ پولی جابه‌جا نمی‌شود.', 'Test mode: the payment gateway is pretend and no money moves.'))
  if (mode.payment === 'none') notes.push(tr('پرداخت غیرفعال است.', 'Payment is switched off.'))
  if (!mode.videoReady) notes.push(tr('آپلود ویدیو غیرفعال است: کلید آروان تنظیم نشده.', 'Video upload is off: the Arvan key is not set.'))
  if (notes.length === 0) return null
  return (
    <div role="status" className="bg-brand-red/15 px-4 py-2 text-center text-sm">
      {notes.join(' · ')}
    </div>
  )
}
