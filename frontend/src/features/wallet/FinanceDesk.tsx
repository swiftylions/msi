import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { parseDigits, toman } from '../pricing/price'

const BASE = '/api/admin/finance'

type Payout = { payout: { id: string; amountRial: number; iban: string; holderName: string }; phone: string }
type Sale = { orderId: string; courseTitle: string; buyerPhone: string; amountRial: number; refunded: boolean }
type Trail = { rows: { type: string; amountRial: number; createdAt: string }[]; consistent: boolean }

const ENTRY = {
  SALE_RECEIPT: 'دریافت فروش', PLATFORM_FEE: 'سهم سایت', SELLER_OBLIGATION: 'سهم عرضه‌کننده',
  RECEIPT_REVERSAL: 'برگشت دریافت', FEE_REVERSAL: 'برگشت سهم سایت', OBLIGATION_REVERSAL: 'برگشت سهم عرضه‌کننده',
  REFUND_REVERSAL: 'بازپرداخت (قدیمی)', PAYOUT: 'برداشت',
} as Record<string, string>
type Review = { attemptId: string; courseTitle: string; buyerPhone: string; amountRial: number; reason: string; returnable: boolean }
type Limits = { minRial: number | null; maxRial: number | null }

const REASON: Record<string, string> = {
  DUPLICATE: 'پرداخت تکراری',
  LATE_REVIEW: 'پرداخت دیرهنگام',
  UNDECIDED: 'مبلغ نامتطابق',
  UNRESOLVED: 'پاسخ بانک نرسیده',
}

/** The site owner's money desk: pay withdrawals, refund sales, sort out odd payments. */
export function FinanceDesk() {
  useTitle('امور مالی')
  const payouts = useLoad<Payout[]>(`${BASE}/payouts`)
  const sales = useLoad<Sale[]>(`${BASE}/sales`)
  const review = useLoad<Review[]>(`${BASE}/review`)
  const limits = useLoad<Limits>(`${BASE}/limits`)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  if (!payouts.data || !sales.data || !review.data || !limits.data) {
    return <LoadState status={[payouts, sales, review, limits].find((l) => !l.data)?.status} />
  }

  async function act(method: 'POST' | 'PUT', path: string, body?: object) {
    setBusy(true)
    setError('')
    try {
      const res = await send(method, BASE + path, body)
      if (res.ok) {
        showToast('ثبت شد')
        for (const list of [payouts, sales, review, limits]) list.reload()
      } else {
        setError('انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  function decide(id: string, outcome: 'paid' | 'reject') {
    const text = window.prompt(outcome === 'paid' ? 'شماره‌ی پیگیری واریز:' : 'دلیل رد:')?.trim()
    if (text) act('POST', `/payouts/${id}/${outcome}`, { text })
  }

  function saveLimits(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const rial = (name: string) => {
      const tomans = parseDigits(String(fields.get(name) ?? ''))
      return tomans ? tomans * 10 : null
    }
    act('PUT', '/limits', { minRial: rial('min'), maxRial: rial('max') })
  }

  const row = 'flex flex-col gap-1 rounded-lg border border-brand-moss/20 p-2 text-sm'

  return (
    <section className="flex w-full max-w-md flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">امور مالی</h2>
      {error && <p role="alert" className="text-brand-red">{error}</p>}

      <h3 className="font-bold">درخواست‌های برداشت</h3>
      {payouts.data.length === 0 && <p>درخواستی نیست.</p>}
      {payouts.data.map(({ payout, phone }) => (
        <div key={payout.id} className={row}>
          <span>{toman(payout.amountRial)} · {payout.holderName} · <span dir="ltr">{phone}</span></span>
          <span dir="ltr">{payout.iban}</span>
          <span className="flex gap-2">
            <button type="button" className={BUTTON} disabled={busy} onClick={() => decide(payout.id, 'paid')}>
              واریز شد
            </button>
            <button type="button" className="underline" disabled={busy} onClick={() => decide(payout.id, 'reject')}>
              رد
            </button>
          </span>
        </div>
      ))}

      <h3 className="font-bold">پرداخت‌های نیازمند بررسی</h3>
      {review.data.length === 0 && <p>موردی نیست.</p>}
      {review.data.map((r) => (
        <div key={r.attemptId} className={row}>
          <span>{r.courseTitle} · {toman(r.amountRial)} · <span dir="ltr">{r.buyerPhone}</span></span>
          <span>{REASON[r.reason] ?? r.reason}</span>
          {r.returnable && (
            <button type="button" className={BUTTON} disabled={busy}
              onClick={() => window.confirm('مبلغ به کیف واریزی خریدار برگردد؟') && act('POST', `/review/${r.attemptId}/return`)}>
              برگشت به کیف واریزی
            </button>
          )}
        </div>
      ))}

      <h3 className="font-bold">فروش‌ها</h3>
      {sales.data.map((s) => (
        <div key={s.orderId} className={row}>
          <span>{s.courseTitle} · {toman(s.amountRial)} · <span dir="ltr">{s.buyerPhone}</span></span>
          {s.refunded ? <span>بازپرداخت شده</span> : (
            <button type="button" className="rounded-lg bg-brand-red px-4 py-2 text-white disabled:opacity-50" disabled={busy}
              onClick={() => window.confirm('دسترسی لغو و کل مبلغ به کیف واریزی خریدار برگردد؟') && act('POST', `/sales/${s.orderId}/refund`)}>
              بازپرداخت
            </button>
          )}
          <LedgerTrail orderId={s.orderId} />
        </div>
      ))}

      <h3 className="font-bold">محدوده‌ی هر برداشت (تومان؛ خالی = بدون محدودیت)</h3>
      <form onSubmit={saveLimits} className="flex flex-col gap-2">
        <input name="min" className={INPUT} inputMode="numeric" dir="ltr" placeholder="حداقل"
          defaultValue={limits.data.minRial ? limits.data.minRial / 10 : ''} />
        <input name="max" className={INPUT} inputMode="numeric" dir="ltr" placeholder="حداکثر"
          defaultValue={limits.data.maxRial ? limits.data.maxRial / 10 : ''} />
        <button type="submit" className={BUTTON} disabled={busy}>ثبت محدوده</button>
      </form>
      <Link className="underline" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}

/** The books of one sale, opened on demand; says plainly when they do not add up. */
function LedgerTrail({ orderId }: { orderId: string }) {
  const [open, setOpen] = useState(false)
  return (
    <div className="w-full">
      <button type="button" className="underline" onClick={() => setOpen(!open)}>دفتر</button>
      {open && <TrailRows orderId={orderId} />}
    </div>
  )
}

function TrailRows({ orderId }: { orderId: string }) {
  const { data, status } = useLoad<Trail>(`${BASE}/sales/${orderId}/ledger`)
  if (!data) return <LoadState status={status} />
  return (
    <div className="text-sm">
      <p role={data.consistent ? undefined : 'alert'} className={data.consistent ? '' : 'text-brand-red'}>
        {data.consistent ? 'حساب‌ها یکی است.' : 'حساب‌ها با هم نمی‌خواند؛ باید بررسی شود.'}
      </p>
      <ul>
        {data.rows.map((r, i) => <li key={i}>{ENTRY[r.type] ?? r.type} · {toman(r.amountRial)}</li>)}
      </ul>
    </div>
  )
}
