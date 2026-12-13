import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'

type PersonalTrashItem = {
  courseId: string
  courseTitle: string
  deletedAt: string
  purgeAt: string
  daysRemaining: number
  message: string
  ownerEditAllowedAfterRestore: boolean
}

export function PersonalTrash() {
  const { data, status, reload } = useLoad<PersonalTrashItem[]>('/api/my-courses/trash')
  const [busyId, setBusyId] = useState<string>()
  const [error, setError] = useState('')

  async function restore(item: PersonalTrashItem) {
    setBusyId(item.courseId)
    setError('')
    try {
      const response = await send('POST', '/api/my-courses/trash/' + item.courseId + '/restore', {})
      if (response.status === 204) {
        showToast('دوره بازیابی شد')
        reload()
      } else if (response.status === 410) {
        setError('مهلت ۳۰ روزه تمام شده و دوره دیگر قابل بازیابی نیست.')
      } else {
        setError('بازیابی دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  async function permanentlyDelete(item: PersonalTrashItem) {
    if (!window.confirm('دوره «' + item.courseTitle + '» برای همیشه حذف شود؟ این کار قابل بازگشت نیست.')) return
    setBusyId(item.courseId)
    setError('')
    try {
      const response = await send('DELETE', '/api/my-courses/trash/' + item.courseId)
      if (response.status === 204) {
        showToast('به طور کامل حذف شد')
        reload()
      } else {
        setError('حذف دائمی دوره انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-3xl space-y-4 text-right">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">سطل زباله‌ی شخصی من</h2>
        <Link className="underline" to="/account/courses/uploaded">بازگشت به دوره‌های من</Link>
      </div>
      <p className="text-sm opacity-75">
        فقط دوره‌هایی که خودتان به سطل زباله منتقل کرده‌اید اینجا نمایش داده می‌شوند.
        هر دوره تا ۳۰ روز پس از انتقال قابل بازیابی است و بعد از آن به‌صورت خودکار حذف می‌شود.
      </p>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.length === 0 ? <p>سطل زباله‌ی شخصی شما خالی است.</p> : (
        <ul className="flex flex-col gap-3">
          {data.map((item) => (
            <li key={item.courseId} className="rounded-xl border border-brand-moss/20 p-4">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0 flex-1">
                  <h3 className="font-bold">{item.courseTitle}</h3>
                  <p className="mt-1 whitespace-pre-line text-sm">{item.message}</p>
                  <p className="mt-2 text-sm">تاریخ انتقال: {new Date(item.deletedAt).toLocaleString('fa-IR')}</p>
                  <p className="text-sm">حذف دائمی پس از: {new Date(item.purgeAt).toLocaleString('fa-IR')}</p>
                  <p className="text-sm text-brand-red">زمان باقی‌مانده: {item.daysRemaining.toLocaleString('fa')} روز</p>
                </div>
                <div className="flex flex-wrap gap-2">
                  <button type="button" className={BUTTON} disabled={busyId === item.courseId}
                    onClick={() => restore(item)}>بازیابی</button>
                  <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busyId === item.courseId}
                    onClick={() => permanentlyDelete(item)}>حذف دائمی</button>
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
