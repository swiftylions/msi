import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { toman } from '../pricing/price'

type Order = {
  id: string
  courseId: string
  courseTitle: string
  amountRial: number
  payment: 'PENDING' | 'PAID' | 'FAILED' | 'UNKNOWN' | 'REVIEW' | 'REFUNDED'
}

const TEXT: Record<Order['payment'], string> = {
  PENDING: 'پرداخت هنوز کامل نشده است.',
  PAID: 'پرداخت موفق بود. دوره برای شما باز شد.',
  FAILED: 'پرداخت انجام نشد.',
  UNKNOWN: 'نتیجه‌ی پرداخت هنوز از بانک نرسیده است. دوباره پرداخت نکنید؛ کمی بعد بررسی کنید.',
  REFUNDED: 'مبلغ این سفارش به کیف واریزی شما برگشته است.',
  REVIEW: 'این پرداخت نیاز به بررسی پشتیبانی دارد. دوباره پرداخت نکنید.',
}

export function OrderPage() {
  const { id = '' } = useParams()
  const { data, status, reload } = useLoad<Order>(`/api/orders/${encodeURIComponent(id)}`)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  useTitle('نتیجه‌ی پرداخت')

  async function check() {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/orders/${encodeURIComponent(id)}/check`)
      if (response.ok) reload()
      else setError('بررسی انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setBusy(false)
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-md flex-col gap-3 text-center">
      <h2 className="text-xl font-bold">{data.courseTitle}</h2>
      <p>{toman(data.amountRial)}</p>
      <p role="status" className="font-bold">{TEXT[data.payment]}</p>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.payment === 'PAID' && (
        <Link className={BUTTON} to={`/learn/${data.courseId}`}>شروع یادگیری</Link>
      )}
      {data.payment === 'UNKNOWN' && (
        <button type="button" className={BUTTON} disabled={busy} onClick={check}>بررسی دوباره</button>
      )}
      <Link className="underline" to={`/courses/${data.courseId}`}>صفحه‌ی دوره</Link>
    </section>
  )
}
