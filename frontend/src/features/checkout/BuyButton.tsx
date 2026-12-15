import { useState } from 'react'
import { useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { toman } from '../pricing/price'

const PROBLEMS: Record<number, string> = {
  401: 'ابتدا وارد حساب شوید.',
  403: 'این حساب اجازه‌ی خرید ندارد.',
  409: 'این دوره را دارید، فروشی نیست، موجودی کافی نیست، یا پرداخت قبلی هنوز در حال بررسی است.',
  502: 'درگاه پرداخت پاسخ نداد. دوباره امتحان کنید.',
  503: 'پرداخت هنوز فعال نشده است.',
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
      setError(PROBLEMS[response.status] ?? 'خرید انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setBusy(false)
  }

  return (
    <>
      <button type="button" className={BUTTON} disabled={busy} onClick={() => buy('orders')}>خرید دوره</button>
      {!!wallet && wallet.depositRial >= priceRial && (
        <button type="button" className="rounded-lg border border-brand-moss px-4 py-2 disabled:opacity-50" disabled={busy}
          onClick={() => window.confirm(`${toman(priceRial)} از کیف واریزی پرداخت شود؟`) && buy('wallet-purchase')}>
          خرید از کیف واریزی
        </button>
      )}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </>
  )
}
