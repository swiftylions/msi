import { useState } from 'react'
import { INPUT } from '../../shared/styles'
import { rangeLabel, SAMPLE_RANGES } from './mock'

export function PriceRangeStep() {
  const [range, setRange] = useState('')
  return (
    <div className="flex flex-col gap-3">
      <p className="rounded-lg bg-brand-sky/20 p-3">ماکت آزمایشی: این انتخاب هنوز ذخیره نمی‌شود.</p>
      <label>
        ارزش دوره از نظر شما
        <select className={INPUT} value={range} onChange={(e) => setRange(e.target.value)}>
          <option value="">انتخاب محدوده…</option>
          {SAMPLE_RANGES.map((r) => <option key={r.id} value={r.id}>{rangeLabel(r)}</option>)}
        </select>
      </label>
      <p className="text-sm">قیمت دقیق را ادمین پس از بررسی در همین محدوده تعیین می‌کند.</p>
    </div>
  )
}
