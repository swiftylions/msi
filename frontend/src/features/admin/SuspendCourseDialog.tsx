import { useState, type FormEvent } from 'react'
import { BUTTON, INPUT } from '../../shared/styles'

export type SuspendDetails = { internalReport: string; ownerMessage: string }

/** Staff must record an internal audit report and a separate message for the course owner. */
export function SuspendCourseDialog({ courseTitle, busy, onCancel, onConfirm }: {
  courseTitle: string
  busy: boolean
  onCancel: () => void
  onConfirm: (details: SuspendDetails) => void
}) {
  const [internalReport, setInternalReport] = useState('')
  const [ownerMessage, setOwnerMessage] = useState('')

  function submit(event: FormEvent) {
    event.preventDefault()
    if (!internalReport.trim() || !ownerMessage.trim()) return
    onConfirm({ internalReport: internalReport.trim(), ownerMessage: ownerMessage.trim() })
  }

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/60 p-4" onMouseDown={(event) => {
      if (event.target === event.currentTarget && !busy) onCancel()
    }}>
      <section role="dialog" aria-modal="true" aria-labelledby="suspend-title"
        className="max-h-[90vh] w-full max-w-xl overflow-y-auto rounded-xl bg-paper p-5 text-start text-brand-moss shadow-xl">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div>
            <h2 id="suspend-title" className="text-lg font-bold">توقیف دوره</h2>
            <p className="mt-1 text-sm opacity-75">{courseTitle}</p>
          </div>
          <label className="flex flex-col gap-1">
            <span className="font-bold">گزارش داخلی (فقط برای Staff)</span>
            <textarea className={INPUT} required rows={3} maxLength={2000}
              placeholder="دلیل و مستندات تصمیم مدیریتی را ثبت کنید…"
              value={internalReport} onChange={(event) => setInternalReport(event.target.value)} />
          </label>
          <label className="flex flex-col gap-1">
            <span className="font-bold">پیام برای صاحب دوره</span>
            <textarea className={INPUT} required rows={3} maxLength={1000}
              placeholder="توضیحی که صاحب دوره در حساب خودش می‌بیند…"
              value={ownerMessage} onChange={(event) => setOwnerMessage(event.target.value)} />
          </label>
          <p className="text-sm">دوره تا رفع توقیف دیده نمی‌شود و صاحبش نمی‌تواند تغییرش دهد. چیزی پاک نمی‌شود.</p>
          <div className="flex flex-wrap justify-end gap-2">
            <button type="button" className="rounded-full border border-brand-moss/30 px-4 py-2"
              disabled={busy} onClick={onCancel}>انصراف</button>
            <button type="submit" className={BUTTON + ' bg-brand-red'}
              disabled={busy || !internalReport.trim() || !ownerMessage.trim()}>
              {busy ? 'در حال توقیف…' : 'توقیف'}
            </button>
          </div>
        </form>
      </section>
    </div>
  )
}
