import { send } from '../../shared/api'

export type Me = { phone: string; role: string }

export async function fetchMe(): Promise<Me | null> {
  const res = await fetch('/api/auth/me')
  if (res.status === 401) return null
  if (!res.ok) throw new Error(`me: ${res.status}`)
  return res.json()
}

/** Tells the rest of the page (the menu) that who is signed in has changed. */
export const AUTH_CHANGED = 'msi:auth-changed'

/** Returns the HTTP status. */
export async function post(path: 'register' | 'login' | 'logout', body?: object): Promise<number> {
  const status = (await send('POST', `/api/auth/${path}`, body)).status
  if (status < 300) window.dispatchEvent(new Event(AUTH_CHANGED))
  return status
}
