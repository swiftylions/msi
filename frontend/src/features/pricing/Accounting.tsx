import { type FormEvent, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'

type Settings = { commissionBps: number; adjustmentBps: number }

/** Percentages travel as basis points: 12.5% is 1250. */
const toBps = (value: FormDataEntryValue | null) => Math.round(Number(value) * 100)

export function Accounting() {
  useTitle('حسابداری')
  const { data, status, reload } = useLoad<{ settings: Settings | null }>('/api/admin/pricing')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  if (!data) return <LoadState status={status} />
  const current = data.settings

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    if (!window.confirm('قیمت همه‌ی دوره‌ها از همین لحظه تغییر می‌کند. ثبت شود؟')) return
    setBusy(true)
    setError('')
    try {
      const res = await send('PUT', '/api/admin/pricing', {
        commissionBps: toBps(form.get('commission')),
        adjustmentBps: toBps(form.get('adjustment')),
      })
      if (res.status === 204) {
        showToast('درصدها ثبت شد')
        reload()
      } else {
        setError(res.status === 403 ? 'فقط صاحب سایت می‌تواند درصدها را تغییر دهد.' : 'ثبت نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="flex w-full max-w-md flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">حسابداری</h2>
      {!current && <p>هنوز درصدی ثبت نشده؛ تا آن زمان هیچ دوره‌ای قیمت ندارد.</p>}
      <form onSubmit={save} className="flex flex-col gap-3">
        <label>
          کمیسیون سایت (درصد)
          <input name="commission" type="number" required min={0} max={100} step={0.01} dir="ltr" className={INPUT}
            defaultValue={current ? current.commissionBps / 100 : ''} />
        </label>
        <label>
          تعدیل سراسری قیمت (درصد؛ برای کاهش، منفی)
          <input name="adjustment" type="number" required min={-99.99} max={1000} step={0.01} dir="ltr"
            className={INPUT} defaultValue={current ? current.adjustmentBps / 100 : ''} />
        </label>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <button type="submit" className={BUTTON} disabled={busy}>ثبت</button>
      </form>
      <Link className="underline" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}
