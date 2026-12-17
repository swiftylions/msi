import { type RefObject, useEffect } from 'react'

/**
 * Fades the children of `box` in one after another when `key` changes (a new page or a new search), using GSAP.
 * GSAP is loaded on demand so it never slows the first paint, and nothing moves for visitors who ask for less motion.
 */
export function useReveal(box: RefObject<HTMLElement | null>, key: string) {
  useEffect(() => {
    const element = box.current
    if (!element || !key || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
    let tween: { kill: () => void } | undefined
    let alive = true
    import('gsap').then(({ gsap }) => {
      if (!alive) return
      tween = gsap.fromTo(element.children, { opacity: 0, y: 18 },
        { opacity: 1, y: 0, duration: 0.45, ease: 'power2.out', stagger: 0.05, clearProps: 'opacity,transform' })
    }).catch(() => {})
    return () => { alive = false; tween?.kill() }
  }, [box, key])
}
