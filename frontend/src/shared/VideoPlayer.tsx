import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { tr } from './i18n'

type Quality = { height: number; url: string }
type Info = { mp4: string | null; qualities?: Quality[] } | null

/**
 * Plays one of our video endpoints. When the host offers several MP4 files, the viewer can pick a quality
 * (the best one starts); if that cannot work it plays the single file the endpoint redirects to.
 * The browser's own right-click menu (save frame, copy frame) is switched off.
 */
export function VideoPlayer({ src, className, ...video }: { src: string } & Omit<ComponentProps<'video'>, 'src'>) {
  const ref = useRef<HTMLVideoElement>(null)
  const [qualities, setQualities] = useState<Quality[]>([])
  const [current, setCurrent] = useState(0)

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

  function choose(index: number) {
    const element = ref.current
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

  return (
    <div className="relative h-full w-full">
      <video ref={ref} className={className} {...video} controlsList="nodownload" disablePictureInPicture
        onContextMenu={(event) => event.preventDefault()} />
      {qualities.length > 1 && (
        <label className="absolute end-2 top-2 rounded-full bg-black/60 px-3 py-1 text-xs text-white">
          {tr('کیفیت', 'Quality')}{' '}
          <select value={current} className="bg-transparent" onChange={(e) => choose(Number(e.target.value))}>
            {qualities.map((q, i) => <option key={q.height} value={i}>{q.height}p</option>)}
          </select>
        </label>
      )}
    </div>
  )
}
