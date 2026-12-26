import { useEffect, useSyncExternalStore } from 'react'
import { send } from '../../shared/api'

/**
 * Which courses the signed-in reader has hearted, fetched once and shared by every card on the page.
 * `anonymous` means the request was refused (not signed in), so cards show no heart.
 */
type State = { status: 'unknown' | 'loading' | 'ready' | 'anonymous'; ids: ReadonlySet<string> }

let state: State = { status: 'unknown', ids: new Set() }
const listeners = new Set<() => void>()

function set(next: State) {
  state = next
  listeners.forEach((l) => l())
}

async function load() {
  if (state.status !== 'unknown') return
  set({ status: 'loading', ids: state.ids })
  try {
    const response = await fetch('/api/my-playlists/favorites/ids')
    set(response.ok
      ? { status: 'ready', ids: new Set((await response.json()) as string[]) }
      : { status: 'anonymous', ids: new Set() })
  } catch {
    set({ status: 'anonymous', ids: new Set() })
  }
}

/** For tests and for after sign-in or sign-out. */
export function resetFavorites() {
  set({ status: 'unknown', ids: new Set() })
}

export function useFavorites() {
  const current = useSyncExternalStore((l) => {
    listeners.add(l)
    return () => listeners.delete(l)
  }, () => state)
  useEffect(() => {
    void load()
  }, [])

  async function toggle(courseId: string): Promise<boolean> {
    const on = !state.ids.has(courseId)
    try {
      const response = await send(on ? 'PUT' : 'DELETE', `/api/my-playlists/favorites/courses/${courseId}`)
      if (!response.ok) return false
    } catch {
      return false
    }
    const ids = new Set(state.ids)
    if (on) ids.add(courseId)
    else ids.delete(courseId)
    set({ status: 'ready', ids })
    return true
  }

  return { signedIn: current.status === 'ready', has: (id: string) => current.ids.has(id), toggle }
}
