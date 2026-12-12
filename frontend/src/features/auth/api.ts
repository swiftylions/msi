export type Me = { phone: string; role: string }

const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]

export async function fetchMe(): Promise<Me | null> {
  const res = await fetch('/api/auth/me')
  if (res.status === 401) return null
  if (!res.ok) throw new Error(`me: ${res.status}`)
  return res.json()
}

/** Returns the HTTP status. Sends the CSRF token Spring puts in a cookie. */
export async function post(path: 'register' | 'login' | 'logout', body?: object): Promise<number> {
  // Any GET issues a fresh token, e.g. after login rotated the old one.
  if (!csrfToken()) await fetch('/api/auth/me')
  const res = await fetch(`/api/auth/${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'X-XSRF-TOKEN': decodeURIComponent(csrfToken() ?? ''),
    },
    body: body && JSON.stringify(body),
  })
  return res.status
}
