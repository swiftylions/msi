import { useEffect, useState } from 'react'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { Collaborators } from './Collaborators'
import { type CoursePricing, parseDigits, type Quote, toman } from './price'

/** The publisher's price. The server works out what the buyer pays; nothing is calculated here. */
export function PriceStep({ courseId, locked }: { courseId: string; locked: boolean }) {
  const { data, status } = useLoad<CoursePricing>(`/api/courses/${courseId}/price`)
  if (!data) return <LoadState status={status} />
  return <Price courseId={courseId} locked={locked} initial={data} />
}

function Price({ courseId, locked, initial }: { courseId: string; locked: boolean; initial: CoursePricing }) {
  const inToman = initial.basePriceRial === null ? '' : String(initial.basePriceRial / 10)
  const [text, setText] = useState(inToman)
  const [saved, setSaved] = useState(inToman)
  const [quote, setQuote] = useState<Quote | 'unset' | null>(initial.quote)
  const [message, setMessage] = useState('')
  const amount = parseDigits(text)

  useEffect(() => {
    if (!amount) return setQuote(null)
    let current = true
    const wait = setTimeout(async () => {
      try {
        const res = await fetch(`/api/pricing/quote?basePriceRial=${amount * 10}`)
        const next = res.ok ? ((await res.json()) as Quote) : res.status === 409 ? 'unset' : null
        if (current) setQuote(next)
      } catch {
        if (current) setQuote(null)
      }
    }, 300)
    return () => {
      current = false
      clearTimeout(wait)
    }
  }, [amount])

  async function save() {
    if (locked || text === saved) return
    if (!amount) return setMessage(text ? 'قیمت را به تومان و فقط با عدد بنویسید.' : '')
    setMessage('')
    try {
      const res = await send('PUT', `/api/courses/${courseId}/price`, { basePriceRial: amount * 10 })
      if (res.status !== 204) return setMessage('قیمت ذخیره نشد.')
      setSaved(text)
      setMessage('قیمت ذخیره شد.')
    } catch {
      setMessage('ارتباط با سرور برقرار نشد.')
    }
  }

  return (
    <div className="flex flex-col gap-3">
      <label>
        قیمت شما (تومان)
        <input className={INPUT} inputMode="numeric" dir="ltr" value={text} disabled={locked} maxLength={16}
          onChange={(e) => setText(e.target.value)} onBlur={save} />
      </label>
      {quote === 'unset' && <p className="text-sm">قیمت نهایی پس از تعیین درصدهای سایت نشان داده می‌شود.</p>}
      {quote && quote !== 'unset' && (
        <dl className="flex flex-col gap-1 rounded-2xl bg-brand-sky/20 p-3">
          <div>قیمت نهایی برای خریدار: <strong>{toman(quote.finalPriceRial)}</strong></div>
          <div className="text-sm">سهم شما: {toman(quote.sellerShareRial)}</div>
          <div className="text-sm">کمیسیون سایت: {toman(quote.platformShareRial)}</div>
        </dl>
      )}
      {message && <p role="status">{message}</p>}
      <Collaborators courseId={courseId} sellerShareRial={quote && quote !== 'unset' ? quote.sellerShareRial : null} />
    </div>
  )
}
