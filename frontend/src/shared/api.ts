const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1]

/** For requests that cannot use `send`, such as uploads with progress. */
export async function csrfHeader(): Promise<Record<string, string>> {
  if (!csrfToken()) await fetch('/api/auth/me')
  return { 'X-XSRF-TOKEN': decodeURIComponent(csrfToken() ?? '') }
}

/** Every state-changing request goes through here so it carries the CSRF token. */
export async function send(method: 'POST' | 'PUT' | 'DELETE', url: string, body?: object) {
  // Any GET issues a fresh token, e.g. after login rotated the old one.
  if (!csrfToken()) await fetch('/api/auth/me')
  return fetch(url, {
    method,
    headers: {
      'Content-Type': 'application/json',
      'X-XSRF-TOKEN': decodeURIComponent(csrfToken() ?? ''),
    },
    body: body && JSON.stringify(body),
  })
}
