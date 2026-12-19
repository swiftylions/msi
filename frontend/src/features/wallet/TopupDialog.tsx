import { type FormEvent, useState } from 'react'
import { send } from '../../shared/api'
import { Modal } from '../../shared/Modal'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { parseDigits, toman } from '../pricing/price'

// Shortcuts, in Toman. The server has its own ceiling; these only fill the input.
const AMOUNTS = [500_000, 1_500_000, 3_000_000, 5_000_000, 10_000_000]

/**
 * Charges the deposit wallet in a dialog. With the mock bank the money arrives at once; with a real bank the
 * browser goes to the bank's page.
 * @param needRial what is missing for a purchase, so the field starts with it
 */
export function TopupDialog({ max, needRial, onClose, onDone }: {
  max: number
  needRial?: number
  onClose: () => void
  onDone: () => void
}) {
  const [amount, setAmount] = useState(needRial ? String(Math.ceil(needRial / 10)) : '')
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
        const { paymentUrl, credited } = (await res.json()) as { paymentUrl: string | null; credited: boolean }
        if (credited || !paymentUrl) {
          showToast('کیف واریزی شارژ شد')
          onDone()
          return
        }
        window.location.assign(paymentUrl)
        return
      }
      setError(res.status === 503 ? 'پرداخت هنوز فعال نشده است.' : 'شارژ انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    }
    setBusy(false)
  }

  return (
    <Modal title="شارژ کیف واریزی" onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-3">
        {needRial ? <p>برای این خرید {toman(needRial)} کم دارید.</p> : null}
        <label className="flex flex-col gap-1">
          مبلغ شارژ (تومان)
          <input className={INPUT} inputMode="numeric" dir="ltr" required autoFocus value={amount}
            onChange={(e) => setAmount(e.target.value)} />
        </label>
        <div className="flex flex-wrap gap-2">
          {AMOUNTS.map((value) => (
            <button key={value} type="button" className="rounded-full border border-brand-moss/30 px-3 py-1 text-sm transition hover:bg-brand-moss/15"
              onClick={() => setAmount(String(value))}>
              {toman(value * 10)}
            </button>
          ))}
        </div>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <button type="submit" className={BUTTON} disabled={busy}>شارژ کیف واریزی</button>
      </form>
    </Modal>
  )
}
