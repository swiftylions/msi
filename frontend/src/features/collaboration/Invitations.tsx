import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'

type Invitation = {
  courseId: string; courseTitle: string; ownerName: string; shareBp: number; status: 'PENDING' | 'ACCEPTED'; locked: boolean
}

/** Courses whose income this person was asked to share. Answering is possible until the course is sent for review. */
export function Invitations() {
  const { data, status, reload } = useLoad<Invitation[]>('/api/collaborations')

  async function answer(row: Invitation, accept: boolean) {
    const res = accept
      ? await send('PUT', `/api/collaborations/${row.courseId}`, { accept: true })
      : await send('DELETE', `/api/collaborations/${row.courseId}`)
    if (res.status === 204) {
      showToast(accept ? 'سهم شما پذیرفته شد' : 'انجام شد')
      reload()
    } else {
      showToast(res.status === 409 ? 'دوره برای بررسی ارسال شده و دیگر قابل تغییر نیست' : 'انجام نشد')
    }
  }

  if (!data) return <LoadState status={status} />
  return (
    <section className="flex w-full max-w-2xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">دعوت‌های همکاری</h2>
      {data.length === 0 && <p>دعوتی ندارید.</p>}
      <ul className="flex flex-col gap-2">
        {data.map((row) => (
          <li key={row.courseId} className="flex flex-col gap-1 rounded-2xl border border-brand-moss/20 p-3 break-words">
            <p className="font-bold">{row.courseTitle}</p>
            <p className="text-sm">
              {row.ownerName} سهم {(row.shareBp / 100).toLocaleString('fa-IR')}٪ از درآمد دوره را به شما پیشنهاد داده است.
              {row.status === 'ACCEPTED' ? ' پذیرفته‌اید.' : ''}
            </p>
            {!row.locked && (
              <div className="flex gap-3">
                {row.status === 'PENDING' && <button type="button" className="link" onClick={() => void answer(row, true)}>پذیرفتن</button>}
                <button type="button" className="text-brand-red link" onClick={() => void answer(row, false)}>
                  {row.status === 'PENDING' ? 'نپذیرفتن' : 'انصراف از همکاری'}
                </button>
              </div>
            )}
            {row.locked && <p className="text-sm">تقسیم درآمد قفل شده است.</p>}
          </li>
        ))}
      </ul>
    </section>
  )
}
