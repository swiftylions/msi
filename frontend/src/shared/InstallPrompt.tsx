import { Download, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { tr } from './i18n'

/** Chrome's own event; it is not in the standard DOM types. */
type InstallEvent = Event & { prompt: () => Promise<void>; userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }> }

const KEY = 'msi-install-dismissed'
const dismissed = () => { try { return localStorage.getItem(KEY) === '1' } catch { return false } }
const remember = () => { try { localStorage.setItem(KEY, '1') } catch { /* storage may be blocked */ } }
const standalone = () => matchMedia('(display-mode: standalone)').matches || (navigator as { standalone?: boolean }).standalone === true
const isIos = () => /iphone|ipad|ipod/i.test(navigator.userAgent)

/**
 * Offers to install the site as an app. Chrome and Edge give us an event to start the install; iOS has none, so
 * there we only explain the menu steps. It never shows once the app is installed or the user said no.
 */
export function InstallPrompt() {
  const [event, setEvent] = useState<InstallEvent | null>(null)
  const [hidden, setHidden] = useState(() => dismissed() || standalone())

  useEffect(() => {
    const onPrompt = (e: Event) => { e.preventDefault(); setEvent(e as InstallEvent) }
    const onInstalled = () => { setEvent(null); setHidden(true) }
    window.addEventListener('beforeinstallprompt', onPrompt)
    window.addEventListener('appinstalled', onInstalled)
    return () => {
      window.removeEventListener('beforeinstallprompt', onPrompt)
      window.removeEventListener('appinstalled', onInstalled)
    }
  }, [])

  if (hidden || (!event && !isIos())) return null

  async function install() {
    if (!event) return
    await event.prompt()
    const { outcome } = await event.userChoice
    setEvent(null)
    if (outcome === 'accepted') setHidden(true)
  }
  function close() { remember(); setHidden(true) }

  return (
    <div role="status" className="fixed inset-x-4 bottom-4 z-40 mx-auto flex max-w-md items-center gap-3 rounded-3xl border border-brand-moss/30 bg-paper p-3 shadow-xl">
      <Download size={22} strokeWidth={1.75} aria-hidden className="shrink-0" />
      <p className="flex-1 text-sm">
        {event
          ? tr('این سایت را مثل یک اپ روی دستگاهتان نصب کنید.', 'Install this site as an app on your device.')
          : tr('برای نصب، دکمه‌ی اشتراک‌گذاری مرورگر را بزنید و «Add to Home Screen» را انتخاب کنید.', 'To install, tap the browser Share button and choose “Add to Home Screen”.')}
      </p>
      {event && <button type="button" onClick={install} className="rounded-full bg-action px-4 py-1.5 text-white shadow-s">{tr('نصب', 'Install')}</button>}
      <button type="button" onClick={close} aria-label={tr('بستن', 'Close')} className="rounded-full p-1.5 hover:bg-brand-moss/20"><X size={18} aria-hidden /></button>
    </div>
  )
}
