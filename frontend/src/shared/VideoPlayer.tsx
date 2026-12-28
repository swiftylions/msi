import { Check, Settings } from 'lucide-react'
import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { tr } from './i18n'

type Quality = { height: number; url: string }
type Info = { mp4: string | null; qualities?: Quality[]; hls?: string | null } | null
/** The adaptive stream's renditions; `level` is hls.js's index, -1 is automatic. */
type Level = { height: number; level: number }
type HlsPlayer = import('hls.js').default

const ICON = { size: 20, strokeWidth: 1.75, 'aria-hidden': true } as const

/**
 * Plays one of our video endpoints. The first choice is the adaptive HLS stream (hls.js, or the browser's own player
 * where it has one): the page never holds a ready-made MP4 link, so a download manager has no single file to offer.
 * If HLS cannot play even with fresh links, the viewer gets a «try again» button: no MP4 file is offered instead. When the host offers several MP4 files, a gear menu lets the viewer pick a
 * quality (the best one starts, and a file that fails to play makes the next lower one start). Full screen is the
 * browser's own button; the gear is hidden while the video itself is full screen, so change quality before it.
 * The browser's own right-click menu (save frame, copy frame) is off. This only hides the obvious ways to save the video; whoever
 * has the signed link can still fetch the file, which is why links are short-lived and can be IP-locked.
 */
export function VideoPlayer({ src, className, ...video }: { src: string } & Omit<ComponentProps<'video'>, 'src'>) {
  const ref = useRef<HTMLVideoElement>(null)
  const [qualities, setQualities] = useState<Quality[]>([])
  const [current, setCurrent] = useState(0)
  const [menu, setMenu] = useState(false)
  const [levels, setLevels] = useState<Level[]>([])
  const [level, setLevel] = useState(-1)
  const [broken, setBroken] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const hlsRef = useRef<HlsPlayer | null>(null)

  useEffect(() => {
    const element = ref.current
    if (!element) return
    let alive = true
    setBroken(false)
    setLevels([])
    const ask = (as: string) => fetch(`${src}${src.includes('?') ? '&' : '?'}as=${as}`)
      .then((res) => (res.ok ? (res.json() as Promise<Info>) : null))
    const plain = () => {
      setQualities([])
      if (alive) element.src = src
    }
    const mp4 = (info: Info) => {
      if (!alive) return
      const list = [...(info?.qualities ?? [])].sort((a, b) => a.height - b.height)
      if (list.length === 0) return plain()
      setQualities(list)
      setCurrent(list.length - 1)
      element.src = list[list.length - 1].url
    }
    /** HLS could not be played even with fresh links. No MP4 file is offered instead: the viewer can try again. */
    const fallBack = () => {
      hlsRef.current?.destroy()
      hlsRef.current = null
      setLevels([])
      if (alive) setBroken(true)
    }
    const hls = async (playlist: string) => {
      // hls.js first, even where the browser plays HLS itself (new Chrome does): it feeds the player through a blob,
      // so the page never shows a file address, and it retries a bad segment instead of giving up.
      const { default: Hls } = await import('hls.js')
      if (!alive) return
      if (!Hls.isSupported()) {
        if (element.canPlayType('application/vnd.apple.mpegurl')) { // iPhone: no MediaSource, but the system player does HLS
          element.addEventListener('error', fallBack, { once: true })
          element.src = playlist
          return
        }
        return fallBack()
      }
      const player = new Hls()
      hlsRef.current = player
      let refreshes = 0
      let recoveries = 0
      player.on(Hls.Events.MANIFEST_PARSED, () => {
        setLevels(player.levels.map((l, level) => ({ height: l.height, level }))
          .filter((l) => l.height > 0).sort((a, b) => b.height - a.height))
        setLevel(-1)
      })
      player.on(Hls.Events.ERROR, (_event, data) => {
        if (!data.fatal) return
        if (data.type === Hls.ErrorTypes.MEDIA_ERROR && recoveries++ < 3) return player.recoverMediaError()
        if (data.type === Hls.ErrorTypes.NETWORK_ERROR && refreshes++ < 2) {
          // The host refused a request (an expired or rejected link): ask for a fresh signed link and go on from here.
          const at = element.currentTime
          ask('json').then((info) => {
            if (!alive) return
            if (!info?.hls) return fallBack()
            player.loadSource(info.hls)
            player.startLoad(at)
          }).catch(fallBack)
          return
        }
        fallBack()
      })
      player.loadSource(playlist)
      player.attachMedia(element)
    }
    ask('json')
      .then((info) => {
        if (!alive) return
        if (info?.hls) return hls(info.hls)
        mp4(info)
      })
      .catch(plain)
    return () => {
      alive = false
      hlsRef.current?.destroy()
      hlsRef.current = null
    }
  }, [src, attempt])

  function chooseLevel(next: number) {
    setMenu(false)
    setLevel(next)
    if (hlsRef.current) hlsRef.current.currentLevel = next
  }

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

  const choices = levels.length > 1
    ? [{ key: 'auto', label: tr('خودکار', 'Auto'), active: level === -1, pick: () => chooseLevel(-1) },
      ...levels.map((l) => ({ key: String(l.level), label: `${l.height}p`, active: level === l.level, pick: () => chooseLevel(l.level) }))]
    : [...qualities].reverse().map((q) => {
      const index = qualities.indexOf(q)
      return { key: String(q.height), label: `${q.height}p`, active: index === current, pick: () => choose(index) }
    })
  const button = 'rounded-full bg-black/60 p-2 text-white transition hover:bg-black/80 focus-visible:opacity-100'
  return (
    <div className="group relative h-full w-full bg-black">
      <video ref={ref} className={`${className ?? ''} h-full w-full`} {...video} controlsList="nodownload"
        disablePictureInPicture onContextMenu={(event) => event.preventDefault()} onError={failed} />
      {broken && (
        <div role="alert" className="absolute inset-0 flex flex-col items-center justify-center gap-3 bg-black/80 p-4 text-center text-white">
          <p>{tr('پخش ویدیو با مشکل روبه‌رو شد.', 'The video could not be played.')}</p>
          <button type="button" className="rounded-full bg-white px-4 py-1.5 text-black" onClick={() => setAttempt(attempt + 1)}>
            {tr('تلاش دوباره', 'Try again')}
          </button>
        </div>
      )}
      <div className="absolute end-2 top-2 flex items-start gap-2 opacity-0 transition-opacity focus-within:opacity-100 group-hover:opacity-100">
        {(qualities.length > 1 || levels.length > 1) && (
          <div className="relative">
            <button type="button" className={button} aria-label={tr('کیفیت', 'Quality')} aria-expanded={menu}
              onClick={() => setMenu(!menu)}><Settings {...ICON} /></button>
            {menu && (
              <ul role="menu" className="absolute end-0 mt-1 min-w-24 rounded-2xl bg-black/85 p-1 text-white shadow-xl">
                {choices.map((c) => (
                  <li key={c.key} role="none">
                    <button type="button" role="menuitemradio" aria-checked={c.active}
                      className="flex w-full items-center justify-between gap-3 rounded-xl px-3 py-1.5 hover:bg-white/15"
                      onClick={c.pick}>
                      {c.label} {c.active && <Check size={16} aria-hidden />}
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
