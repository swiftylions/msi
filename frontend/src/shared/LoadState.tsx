/** What to show while a resource is missing. */
export function LoadState({ status }: { status?: number }) {
  if (status === undefined) return <p>…</p>
  const text =
    status === 401 ? 'ابتدا وارد حساب شوید.'
    : status === 403 ? 'دسترسی ندارید.'
    : status === 404 ? 'پیدا نشد.'
    : 'خطایی رخ داد. دوباره امتحان کنید.'
  return <p role="alert">{text}</p>
}
