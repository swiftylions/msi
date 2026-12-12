import { send } from '../../shared/api'

export type Me = { phone: string; role: string }

export async function fetchMe(): Promise<Me | null> {
  const res = await fetch('/api/auth/me')
  if (res.status === 401) return null
  if (!res.ok) throw new Error(`me: ${res.status}`)
  return res.json()
}

/** Returns the HTTP status. */
export async function post(path: 'register' | 'login' | 'logout', body?: object): Promise<number> {
  return (await send('POST', `/api/auth/${path}`, body)).status
}
