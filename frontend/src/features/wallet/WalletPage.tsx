import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { parseDigits, toman } from '../pricing/price'

type Wallets = {
  depositRial: number
  availableRial: number
  heldRial: number
  minRial: number | null
  maxRial: number | null
  withdrawalsOn: boolean
  ibanLast4: string | null
  earnings: { orderId: string; amountRial: number; availableAt: string; state: 'HELD' | 'AVAILABLE' | 'REVERSED' }[]
  withdrawals: { id: string; amountRial: number; status: 'REQUESTED' | 'PAID' | 'REJECTED'; reference: string | null; createdAt: string }[]
  topupMaxRial: number
  deposits: { kind: 'REFUND' | 'RETURNED_PAYMENT' | 'PURCHASE' | 'TOPUP'; amountRial: number; createdAt: string }[]
}

const date = (iso: string) => new Date(iso).toLocaleString('fa-IR', { dateStyle: 'short', timeStyle: 'short' })
const STATE = { HELD: 'در انتظار', AVAILABLE: 'آزاد', REVERSED: 'برگشت‌خورده' }
const STATUS = { REQUESTED: 'در انتظار پرداخت', PAID: 'پرداخت‌شده', REJECTED: 'رد شده' }
const KIND = { REFUND: 'بازپرداخت', RETURNED_PAYMENT: 'برگشت پرداخت', PURCHASE: 'خرید دوره', TOPUP: 'شارژ' }

export function WalletPage() {
  useTitle('کیف پول')
  const { data, status, reload } = useLoad<Wallets>('/api/wallet')
  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-md flex-col gap-5 text-right">
      <h2 className="text-xl font-bold">کیف پول</h2>

      <div className="flex flex-col gap-2 rounded-lg bg-brand-sky/15 p-3">
        <h3 className="font-bold">کیف واریزی: {toman(data.depositRial)}</h3>
        <p className="text-sm">فقط برای خرید دوره؛ برداشت ندارد.</p>
        <Topup max={data.topupMaxRial} />
        <ul className="text-sm">
          {data.deposits.map((row, i) => (
            <li key={i}>{date(row.createdAt)} · {KIND[row.kind]} · {toman(Math.abs(row.amountRial))}</li>
          ))}
        </ul>
      </div>

      <div className="flex flex-col gap-2 rounded-lg bg-brand-sky/15 p-3">
        <h3 className="font-bold">کیف درآمد: {toman(data.availableRial)}</h3>
        {data.heldRial > 0 && <p className="text-sm">در انتظار آزادسازی: {toman(data.heldRial)}</p>}
        <Withdraw data={data} done={reload} />
        <ul className="text-sm">
          {data.withdrawals.map((w) => (
            <li key={w.id}>
              {date(w.createdAt)} · برداشت {toman(w.amountRial)} · {STATUS[w.status]}
              {w.reference && ` (${w.reference})`}
            </li>
          ))}
        </ul>
        {data.earnings.length > 0 && <h4 className="font-bold">فروش‌ها</h4>}
        <ul className="text-sm">
          {data.earnings.map((e) => (
            <li key={e.orderId}>
              {toman(e.amountRial)} · {STATE[e.state]}
              {e.state === 'HELD' && ` تا ${date(e.availableAt)}`}
            </li>
          ))}
        </ul>
      </div>
      <Link className="underline" to="/account">بازگشت به حساب</Link>
    </section>
  )
}

/** The server decides what may be withdrawn; this form only asks. */
function Withdraw({ data, done }: { data: Wallets; done: () => void }) {
  const [amount, setAmount] = useState('')
  // One id per intended withdrawal: sending it twice cannot withdraw twice.
  const [requestId, setRequestId] = useState(() => crypto.randomUUID())
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  if (!data.withdrawalsOn) return <p className="text-sm">برداشت هنوز فعال نشده است.</p>

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = new FormData(form)
    const tomans = parseDigits(amount)
    if (!tomans) {
      setError('مبلغ را به تومان و بدون اعشار بنویس.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = await send('POST', '/api/wallet/withdrawals', {
        requestId,
        amountRial: tomans * 10,
        iban: String(fields.get('iban') ?? ''),
        holderName: String(fields.get('holder') ?? ''),
      })
      if (res.status === 201) {
        showToast('درخواست برداشت ثبت شد')
        setAmount('')
        setRequestId(crypto.randomUUID())
        form.reset()
        done()
      } else {
        setError(res.status === 409 ? 'مبلغ از موجودی قابل برداشت بیشتر است.'
          : res.status === 400 ? 'مبلغ خارج از محدوده است یا شماره‌ی شبا / نام درست نیست.'
          : 'برداشت ثبت نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-2">
      <label>
        مبلغ برداشت (تومان)
        <input className={INPUT} inputMode="numeric" dir="ltr" required value={amount}
          onChange={(e) => {
            setAmount(e.target.value)
            setRequestId(crypto.randomUUID())
          }} />
      </label>
      {(data.minRial || data.maxRial) && (
        <p className="text-sm">
          {data.minRial && `حداقل ${toman(data.minRial)}`} {data.maxRial && `حداکثر ${toman(data.maxRial)}`}
        </p>
      )}
      <label>
        شماره‌ی شبا{data.ibanLast4 && ` (خالی = همان قبلی، منتهی به ${data.ibanLast4})`}
        <input name="iban" className={INPUT} dir="ltr" placeholder="IR…" required={!data.ibanLast4} />
      </label>
      <label>
        نام صاحب حساب
        <input name="holder" className={INPUT} required={!data.ibanLast4} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="submit" className={BUTTON} disabled={busy || data.availableRial <= 0}>درخواست برداشت</button>
    </form>
  )
}

// Shortcuts, in Toman. The server has its own ceiling; these only fill the input.
const AMOUNTS = [500_000, 1_500_000, 3_000_000, 5_000_000, 10_000_000]

function Topup({ max }: { max: number }) {
  const [amount, setAmount] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const tomans = parseDigits(amount)
    if (!tomans || tomans * 10 > max) {
      setError(`مبلغ را به تومان بنویس (حداکثر ${toman(max)}).`)
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = await send('POST', '/api/wallet/topups', { amountRial: tomans * 10 })
      if (res.status === 201) {
        const { paymentUrl } = (await res.json()) as { paymentUrl: string }
        window.location.assign(paymentUrl)
        return
      }
      setError(res.status === 503 ? 'پرداخت هنوز فعال نشده است.' : 'شارژ شروع نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setBusy(false)
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-2">
      <label>
        مبلغ شارژ (تومان)
        <input className={INPUT} inputMode="numeric" dir="ltr" required value={amount}
          onChange={(e) => setAmount(e.target.value)} />
      </label>
      <div className="flex flex-wrap gap-2">
        {AMOUNTS.map((value) => (
          <button key={value} type="button" className="rounded border px-2 py-1 text-sm"
            onClick={() => setAmount(String(value))}>
            {toman(value * 10)}
          </button>
        ))}
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="submit" className={BUTTON} disabled={busy}>شارژ کیف واریزی</button>
    </form>
  )
}
