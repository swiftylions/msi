import { useLoad } from '../../shared/useLoad'

/** How many notifications are unread; nothing while there are none. Asks again every minute and on each page change. */
export function UnreadBadge({ path }: { path: string }) {
  const { data } = useLoad<{ unread: number }>(`/api/notifications/unread-count?p=${encodeURIComponent(path)}`, 60_000)
  if (!data?.unread) return null
  return (
    <span className="min-w-5 rounded-full bg-brand-red px-1.5 text-center text-xs font-bold text-white">
      <span className="sr-only">{data.unread} unread</span>
      <span aria-hidden>{data.unread > 99 ? '99+' : data.unread.toLocaleString('fa')}</span>
    </span>
  )
}
