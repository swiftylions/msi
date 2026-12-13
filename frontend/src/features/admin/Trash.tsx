import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { showToast } from '../../shared/toast'
import { fetchMe, type Me } from '../auth/api'

type TrashItem = {
  id: string
  title: string
  ownerAccountId: string
  deletedAt: string
  purgeAt: string
  daysRemaining: number
  internalReport: string | null
  ownerMessage: string | null
  ownerEditAllowedAfterRestore: boolean
}

export function Trash() {
  const { data, status, reload } = useLoad<TrashItem[]>('/api/admin/trash/courses')
  const [me, setMe] = useState<Me | null>()
  const [busyId, setBusyId] = useState<string>()
  const [error, setError] = useState('')

  useEffect(() => {
    let current = true
    fetchMe().then((account) => { if (current) setMe(account) }).catch(() => { if (current) setMe(null) })
    return () => { current = false }
  }, [])

  async function restore(item: TrashItem) {
    setBusyId(item.id)
    setError('')
    try {
      const response = await send('POST', '/api/admin/trash/courses/' + item.id + '/restore', {})
      if (response.status === 204) { reload(); showToast('دوره بازیابی شد') }
      else setError(response.status === 410
        ? 'مهلت ۳۰ روزه تمام شده و دوره دیگر قابل بازیابی نیست.'
        : 'بازیابی دوره انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  async function permanentlyDelete(item: TrashItem) {
    if (!window.confirm('دوره «' + item.title + '» برای همیشه حذف شود؟ این کار قابل بازگشت نیست.')) return
    setBusyId(item.id)
    setError('')
    try {
      const response = await send('DELETE', '/api/admin/trash/courses/' + item.id)
      if (response.status === 204) { reload(); showToast('به طور کامل حذف شد') }
      else setError('حذف دائمی دوره انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />
  if (!me) return <p>برای مشاهده‌ی سطل زباله باید وارد حساب Staff شوید.</p>

  return (
    <section className="w-full max-w-5xl space-y-4 text-right">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">سطل مدیریتی دوره‌ها</h2>
        <Link className="underline" to="/admin/courses">بازگشت به مدیریت دوره‌ها</Link>
      </div>
      <p className="text-sm opacity-75">دوره‌ها تا ۳۰ روز پس از حذف نگهداری می‌شوند و سپس به‌صورت خودکار پاک خواهند شد.</p>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.length === 0 ? <p>سطل مدیریتی خالی است.</p> : (
        <ul className="flex flex-col gap-3">
          {data.map((item) => (
            <li key={item.id} className="rounded-xl border border-brand-moss/20 p-4">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0 flex-1">
                  <h3 className="font-bold">{item.title}</h3>
                  <p className="text-sm opacity-75">صاحب دوره: <bdi dir="ltr">{item.ownerAccountId}</bdi></p>
                  <p className="text-sm">تاریخ انتقال: {new Date(item.deletedAt).toLocaleString('fa-IR')}</p>
                  <p className="text-sm">حذف دائمی پس از: {new Date(item.purgeAt).toLocaleString('fa-IR')}</p>
                  <p className="text-sm text-brand-red">زمان باقی‌مانده: {item.daysRemaining.toLocaleString('fa')} روز</p>
                </div>
                <div className="flex flex-wrap gap-2">
                  <button type="button" className={BUTTON} disabled={busyId === item.id}
                    onClick={() => restore(item)}>بازیابی</button>
                  {me.role === 'OWNER' && (
                    <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busyId === item.id}
                      onClick={() => permanentlyDelete(item)}>حذف دائمی</button>
                  )}
                </div>
              </div>
              {item.internalReport && (
                <p className="mt-3 whitespace-pre-line rounded-lg bg-brand-sky/15 p-3 text-sm">
                  <strong>گزارش داخلی: </strong>{item.internalReport}
                </p>
              )}
              {item.ownerMessage && (
                <p className="mt-2 whitespace-pre-line text-sm">
                  <strong>پیام صاحب دوره: </strong>{item.ownerMessage}
                </p>
              )}
              <p className="mt-2 text-xs opacity-60">
                {item.ownerEditAllowedAfterRestore
                  ? 'در صورت بازیابی، صاحب دوره می‌تواند اصلاح و دوباره ارسال کند.'
                  : 'در صورت بازیابی، دوره قفل و ردشده باقی می‌ماند.'}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
