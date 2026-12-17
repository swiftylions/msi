import { Check, Maximize, Minimize, Settings } from 'lucide-react'
import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { tr } from './i18n'

type Quality = { height: number; url: string }
type Info = { mp4: string | null; qualities?: Quality[] } | null

const ICON = { size: 20, strokeWidth: 1.75, 'aria-hidden': true } as const

/**
 * Plays one of our video endpoints. When the host offers several MP4 files, a gear menu lets the viewer pick a
 * quality (the best one starts, and a file that fails to play makes the next lower one start). The menu and the
 * full-screen button live in our own wrapper, so they stay visible in full screen. The browser's own
 * right-click menu (save frame, copy frame) is off. This only hides the obvious ways to save the video; whoever
 * has the signed link can still fetch the file, which is why links are short-lived and can be IP-locked.
 */
export function VideoPlayer({ src, className, ...video }: { src: string } & Omit<ComponentProps<'video'>, 'src'>) {
  const frame = useRef<HTMLDivElement>(null)
  const ref = useRef<HTMLVideoElement>(null)
  const [qualities, setQualities] = useState<Quality[]>([])
  const [current, setCurrent] = useState(0)
  const [menu, setMenu] = useState(false)
  const [full, setFull] = useState(false)

  useEffect(() => {
    const element = ref.current
    if (!element) return
    let alive = true
    const plain = () => {
      setQualities([])
      if (alive) element.src = src
    }
    fetch(`${src}${src.includes('?') ? '&' : '?'}as=json`)
      .then((res) => (res.ok ? (res.json() as Promise<Info>) : null))
      .then((info) => {
        if (!alive) return
        const list = [...(info?.qualities ?? [])].sort((a, b) => a.height - b.height)
        if (list.length === 0) return plain()
        setQualities(list)
        setCurrent(list.length - 1)
        element.src = list[list.length - 1].url
      })
      .catch(plain)
    return () => { alive = false }
  }, [src])

  useEffect(() => {
    const changed = () => setFull(document.fullscreenElement === frame.current)
    document.addEventListener('fullscreenchange', changed)
    return () => document.removeEventListener('fullscreenchange', changed)
  }, [])

  function choose(index: number) {
    const element = ref.current
    setMenu(false)
    if (!element || index === current) return
    const time = element.currentTime
    const wasPlaying = !element.paused
    setCurrent(index)
    element.src = qualities[index].url
    element.addEventListener('loadedmetadata', () => {
      element.currentTime = time
      if (wasPlaying) void element.play().catch(() => {})
    }, { once: true })
  }

  /** A file that cannot play (still converting, say): try the next lower quality instead of a dead player. */
  function failed() {
    if (qualities.length > 0 && current > 0) choose(current - 1)
  }

  function toggleFull() {
    if (document.fullscreenElement) void document.exitFullscreen()
    else void frame.current?.requestFullscreen?.()
  }

  const button = 'rounded-full bg-black/60 p-2 text-white transition hover:bg-black/80 focus-visible:opacity-100'
  return (
    <div ref={frame} className="group relative h-full w-full bg-black">
      <video ref={ref} className={`${className ?? ''} h-full w-full`} {...video} controlsList="nodownload nofullscreen"
        disablePictureInPicture onContextMenu={(event) => event.preventDefault()} onError={failed} />
      <div className="absolute end-2 top-2 flex items-start gap-2 opacity-0 transition-opacity focus-within:opacity-100 group-hover:opacity-100">
        {qualities.length > 1 && (
          <div className="relative">
            <button type="button" className={button} aria-label={tr('کیفیت', 'Quality')} aria-expanded={menu}
              onClick={() => setMenu(!menu)}><Settings {...ICON} /></button>
            {menu && (
              <ul role="menu" className="absolute end-0 mt-1 min-w-24 rounded-2xl bg-black/85 p-1 text-white shadow-xl">
                {[...qualities].reverse().map((q) => {
                  const index = qualities.indexOf(q)
                  return (
                    <li key={q.height} role="none">
                      <button type="button" role="menuitemradio" aria-checked={index === current}
                        className="flex w-full items-center justify-between gap-3 rounded-xl px-3 py-1.5 hover:bg-white/15"
                        onClick={() => choose(index)}>
                        {q.height}p {index === current && <Check size={16} aria-hidden />}
                      </button>
                    </li>
                  )
                })}
              </ul>
            )}
          </div>
        )}
        <button type="button" className={button} aria-label={full ? tr('خروج از تمام‌صفحه', 'Exit full screen') : tr('تمام‌صفحه', 'Full screen')}
          onClick={toggleFull}>{full ? <Minimize {...ICON} /> : <Maximize {...ICON} />}</button>
      </div>
    </div>
  )
}
