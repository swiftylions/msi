import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { toman } from '../pricing/price'

type Outcome = { redirectUrl: string; callback: Record<string, string> }

/** The bank returns the buyer with a form POST, so the pretend bank does the same. */
function postBack({ redirectUrl, callback }: Outcome) {
  const form = document.createElement('form')
  form.method = 'post'
  form.action = redirectUrl
  for (const [name, value] of Object.entries(callback)) {
    const field = document.createElement('input')
    field.type = 'hidden'
    field.name = name
    field.value = value
    form.append(field)
  }
  document.body.append(form)
  form.submit()
}

/** Stands in for Saman's page until the real gateway is connected. The backend serves it only in mock mode. */
export function MockBank() {
  const [params] = useSearchParams()
  const url = `/api/mock-gateway/${encodeURIComponent(params.get('token') ?? '')}`
  const { data, status } = useLoad<{ amountRial: number }>(url)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  useTitle('درگاه آزمایشی')

  async function answer(choice: 'pay' | 'cancel') {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `${url}/${choice}`)
      if (response.ok) {
        postBack((await response.json()) as Outcome)
        return
      }
      setError('این پرداخت دیگر معتبر نیست.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setBusy(false)
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-sm flex-col gap-3 rounded-2xl border-2 border-dashed border-brand-red p-4 text-center">
      <h2 className="text-xl font-bold">درگاه پرداخت آزمایشی</h2>
      <p>هیچ پولی جابه‌جا نمی‌شود.</p>
      <p className="text-lg font-bold">{toman(data.amountRial)}</p>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="button" className={BUTTON} disabled={busy} onClick={() => answer('pay')}>پرداخت موفق</button>
      <button type="button" className="rounded-full border border-brand-red px-4 py-2 text-brand-red disabled:opacity-50"
        disabled={busy} onClick={() => answer('cancel')}>انصراف</button>
    </section>
  )
}
