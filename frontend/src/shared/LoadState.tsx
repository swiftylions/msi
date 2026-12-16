import { tr } from './i18n'

/** What to show while a resource is missing. */
export function LoadState({ status }: { status?: number }) {
  if (status === undefined) return <p>…</p>
  if (status === 401) {
    // After signing in, the person comes back to this page.
    const next = encodeURIComponent(window.location.pathname + window.location.search)
    return <p role="alert">{tr('ابتدا وارد حساب شوید.', 'Please sign in first.')} <a className="underline" href={`/account?next=${next}`}>{tr('ورود', 'Sign in')}</a></p>
  }
  const text =
    status === 403 ? tr('دسترسی ندارید.', 'You do not have access.')
    : status === 404 ? tr('پیدا نشد.', 'Not found.')
    : tr('خطایی رخ داد. دوباره امتحان کنید.', 'Something went wrong. Please try again.')
  return <p role="alert">{text}</p>
}
