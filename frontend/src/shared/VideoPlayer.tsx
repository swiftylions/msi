import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { tr } from './i18n'

type Info = { mp4: string | null; hls: string | null } | null

/**
 * Plays one of our video endpoints. When the host offers an adaptive playlist (Arvan's HLS), the viewer can pick a
 * quality; if that cannot work in this browser or fails, it plays the single MP4 the endpoint redirects to.
 */
export function VideoPlayer({ src, className, ...video }: { src: string } & Omit<ComponentProps<'video'>, 'src'>) {
  const ref = useRef<HTMLVideoElement>(null)
  const hlsRef = useRef<{ currentLevel: number } | null>(null)
  const [heights, setHeights] = useState<number[]>([])
  const [level, setLevel] = useState(-1)

  useEffect(() => {
    const element = ref.current
    if (!element) return
    let alive = true
    let player: { destroy: () => void } | null = null
    const plain = () => {
      hlsRef.current = null
      setHeights([])
      if (alive) element.src = src
    }
    fetch(`${src}${src.includes('?') ? '&' : '?'}as=json`)
      .then((res) => (res.ok ? (res.json() as Promise<Info>) : null))
      .then(async (info) => {
        if (!alive) return
        if (!info?.hls) return plain()
        if (element.canPlayType('application/vnd.apple.mpegurl')) {
          element.src = info.hls // Safari plays HLS itself, with its own quality handling
          return
        }
        const { default: Hls } = await import('hls.js')
        if (!alive) return
        if (!Hls.isSupported()) return plain()
        const hls = new Hls()
        player = hls
        hlsRef.current = hls
        hls.on(Hls.Events.MANIFEST_PARSED, () => setHeights(hls.levels.map((l) => l.height)))
        hls.on(Hls.Events.ERROR, (_event, data) => {
          if (data.fatal) {
            console.warn('HLS failed, playing the single MP4 instead:', data.details) // often CORS on the video host
            hls.destroy()
            plain()
          }
        })
        hls.loadSource(info.hls)
        hls.attachMedia(element)
      })
      .catch(plain)
    return () => {
      alive = false
      player?.destroy()
      hlsRef.current = null
    }
  }, [src])

  return (
    <div className="relative h-full w-full">
      <video ref={ref} className={className} {...video} />
      {heights.length > 1 && (
        <label className="absolute end-2 top-2 rounded bg-black/60 px-2 py-1 text-xs text-white">
          {tr('کیفیت', 'Quality')}{' '}
          <select value={level} className="bg-transparent"
            onChange={(e) => {
              const next = Number(e.target.value)
              setLevel(next)
              if (hlsRef.current) hlsRef.current.currentLevel = next
            }}>
            <option value={-1}>{tr('خودکار', 'Auto')}</option>
            {heights.map((h, i) => <option key={i} value={i}>{h}p</option>).reverse()}
          </select>
        </label>
      )}
    </div>
  )
}
