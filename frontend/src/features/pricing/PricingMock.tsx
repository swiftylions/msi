import { useState } from 'react'
import { Link } from 'react-router'
import { INPUT } from '../../shared/styles'
import { useTitle } from '../../shared/useTitle'
import { quote, rangeLabel, SAMPLE_RANGES, type ShareMode, toman } from './mock'

export function PricingMock() {
  useTitle('ماکت قیمت')
  const [rangeId, setRangeId] = useState(SAMPLE_RANGES[0].id)
  const [price, setPrice] = useState(SAMPLE_RANGES[0].min)
  const [share, setShare] = useState(30)
  const [mode, setMode] = useState<ShareMode>('add')
  const [global, setGlobal] = useState(0)
  const range = SAMPLE_RANGES.find((r) => r.id === rangeId)!
  const inRange = price >= range.min && price <= range.max
  const result = quote(price, share, mode, global)

  return (
    <section className="flex w-full max-w-md flex-col gap-3 text-right">
      <h2 className="text-xl font-bold">ماکت قیمت و سهم سایت</h2>
      <p className="rounded-lg bg-brand-sky/20 p-3">عددها نمونه‌اند و چیزی ذخیره نمی‌شود.</p>
      <label>
        محدوده‌ی پیشنهادی مدرس
        <select className={INPUT} value={rangeId}
          onChange={(e) => {
            setRangeId(e.target.value)
            setPrice(SAMPLE_RANGES.find((r) => r.id === e.target.value)!.min)
          }}>
          {SAMPLE_RANGES.map((r) => <option key={r.id} value={r.id}>{rangeLabel(r)}</option>)}
        </select>
      </label>
      <label>
        قیمت دقیق (تعیین ادمین)
        <input className={INPUT} type="number" dir="ltr" step={1000} min={range.min} max={range.max}
          value={price} onChange={(e) => setPrice(Number(e.target.value))} />
      </label>
      {!inRange && <p role="alert" className="text-brand-red">قیمت بیرون از محدوده‌ی انتخابی مدرس است.</p>}
      <label>
        سهم سایت (درصد)
        <input className={INPUT} type="number" dir="ltr" min={0} max={90} value={share}
          onChange={(e) => setShare(Math.min(90, Math.max(0, Number(e.target.value))))} />
      </label>
      <label>
        روش محاسبه
        <select className={INPUT} value={mode} onChange={(e) => setMode(e.target.value as ShareMode)}>
          <option value="add">به قیمت دوره اضافه شود</option>
          <option value="deduct">از قیمت دوره کسر شود</option>
        </select>
      </label>
      <label>
        ضریب سراسری همه‌ی دوره‌ها (درصد؛ منفی یعنی تخفیف)
        <input className={INPUT} type="number" dir="ltr" min={-90} max={500} value={global}
          onChange={(e) => setGlobal(Math.min(500, Math.max(-90, Number(e.target.value))))} />
      </label>
      {inRange && (
        <dl className="grid grid-cols-2 gap-2 rounded-lg border border-brand-moss/30 p-4">
          <dt>قیمت نهایی خریدار</dt><dd className="font-bold">{toman(result.buyer)}</dd>
          <dt>سهم مدرس</dt><dd>{toman(result.teacher)}</dd>
          <dt>سهم سایت</dt><dd>{toman(result.site)}</dd>
        </dl>
      )}
      <Link className="underline" to="/account">بازگشت</Link>
    </section>
  )
}
