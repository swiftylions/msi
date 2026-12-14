import { useState } from 'react'
import { send } from '../../shared/api'
import { BUTTON } from '../../shared/styles'

const PROBLEMS: Record<number, string> = {
  401: 'ابتدا وارد حساب شوید.',
  403: 'این حساب اجازه‌ی خرید ندارد.',
  409: 'این دوره را دارید، فروشی نیست، یا پرداخت قبلی هنوز در حال بررسی است.',
  502: 'درگاه پرداخت پاسخ نداد. دوباره امتحان کنید.',
  503: 'پرداخت هنوز فعال نشده است.',
}

/** Creates the order and sends the buyer to the bank. */
export function BuyButton({ courseId }: { courseId: string }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function buy() {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/courses/${courseId}/orders`)
      if (response.status === 201) {
        const { paymentUrl } = (await response.json()) as { paymentUrl: string }
        window.location.assign(paymentUrl)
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
      <button type="button" className={BUTTON} disabled={busy} onClick={buy}>خرید دوره</button>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </>
  )
}
