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

/** Step one of registration. `wait` is how many seconds until another code may be asked for. */
export async function requestCode(phone: string): Promise<{ status: number; wait?: number; reason?: string }> {
  const response = await send('POST', '/api/auth/register/code', { phone })
  if (response.status === 200 || response.status === 429) {
    const body = await response.json() as { retryAfterSeconds?: number; reason?: string }
    return { status: response.status, wait: body.retryAfterSeconds, reason: body.reason }
  }
  return { status: response.status }
}
