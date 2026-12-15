/** What to show while a resource is missing. */
export function LoadState({ status }: { status?: number }) {
  if (status === undefined) return <p>…</p>
  if (status === 401) {
    // After signing in, the person comes back to this page.
    const next = encodeURIComponent(window.location.pathname + window.location.search)
    return <p role="alert">ابتدا وارد حساب شوید. <a className="underline" href={`/account?next=${next}`}>ورود</a></p>
  }
  const text =
    status === 403 ? 'دسترسی ندارید.'
    : status === 404 ? 'پیدا نشد.'
    : 'خطایی رخ داد. دوباره امتحان کنید.'
  return <p role="alert">{text}</p>
}
