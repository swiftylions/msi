import { useState } from 'react'
import { useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { toman } from '../pricing/price'
import { tr } from '../../shared/i18n'

const PROBLEMS: Record<number, string> = {
  get 401() { return tr('ابتدا وارد حساب شوید.', 'Please sign in first.') },
  get 403() { return tr('این حساب اجازه‌ی خرید ندارد.', 'This account cannot buy.') },
  get 409() { return tr('این دوره را دارید، فروشی نیست، موجودی کافی نیست، یا پرداخت قبلی هنوز در حال بررسی است.', 'You already own this course, it is not for sale, the balance is not enough, or an earlier payment is still being checked.') },
  get 502() { return tr('درگاه پرداخت پاسخ نداد. دوباره امتحان کنید.', 'The payment gateway did not answer. Please try again.') },
  get 503() { return tr('پرداخت هنوز فعال نشده است.', 'Payment is not active yet.') },
}

/** Buy at the bank, or from the deposit wallet when it covers the whole price. */
export function BuyButton({ courseId, priceRial }: { courseId: string; priceRial: number }) {
  const { data: wallet } = useLoad<{ depositRial: number }>('/api/wallet')
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function buy(path: 'orders' | 'wallet-purchase') {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/courses/${courseId}/${path}`)
      if (response.status === 201) {
        if (path === 'orders') {
          const { paymentUrl } = (await response.json()) as { paymentUrl: string }
          window.location.assign(paymentUrl)
        } else {
          const { id } = (await response.json()) as { id: string }
          navigate(`/checkout/orders/${id}`)
        }
        return
      }
      setError(PROBLEMS[response.status] ?? tr('خرید انجام نشد.', 'The purchase failed.'))
    } catch {
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    }
    setBusy(false)
  }

  return (
    <>
      <button type="button" className={BUTTON} disabled={busy} onClick={() => buy('orders')}>{tr('خرید دوره', 'Buy course')}</button>
      {!!wallet && wallet.depositRial >= priceRial && (
        <button type="button" className="rounded-full border border-brand-moss px-4 py-2 disabled:opacity-50" disabled={busy}
          onClick={() => window.confirm(tr(`${toman(priceRial)} از کیف واریزی پرداخت شود؟`, `Pay ${toman(priceRial)} from the deposit wallet?`)) && buy('wallet-purchase')}>
          {tr('خرید از کیف واریزی', 'Buy from deposit wallet')}
        </button>
      )}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </>
  )
}
