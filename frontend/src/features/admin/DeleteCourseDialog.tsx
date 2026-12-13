import { useState, type FormEvent } from 'react'
import { BUTTON, INPUT } from '../../shared/styles'

export type DeleteCourseDetails = {
  internalReport: string
  ownerMessage: string
  allowOwnerEditAfterRestore: boolean
}

/** Staff must record an internal audit report and a separate message for the course owner. */
export function DeleteCourseDialog({ courseTitle, busy, onCancel, onConfirm }: {
  courseTitle: string
  busy: boolean
  onCancel: () => void
  onConfirm: (details: DeleteCourseDetails) => void
}) {
  const [internalReport, setInternalReport] = useState('')
  const [ownerMessage, setOwnerMessage] = useState('')
  const [allowOwnerEditAfterRestore, setAllowOwnerEditAfterRestore] = useState(false)

  function submit(event: FormEvent) {
    event.preventDefault()
    if (!internalReport.trim() || !ownerMessage.trim()) return
    onConfirm({ internalReport: internalReport.trim(), ownerMessage: ownerMessage.trim(), allowOwnerEditAfterRestore })
  }

  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/60 p-4" onMouseDown={(event) => {
      if (event.target === event.currentTarget && !busy) onCancel()
    }}>
      <section role="dialog" aria-modal="true" aria-labelledby="soft-delete-title"
        className="max-h-[90vh] w-full max-w-xl overflow-y-auto rounded-xl bg-white p-5 text-right text-brand-moss shadow-xl">
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div>
            <h2 id="soft-delete-title" className="text-lg font-bold">انتقال دوره به سطل زباله</h2>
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
          <label className="flex items-start gap-2 rounded-lg bg-brand-sky/15 p-3">
            <input type="checkbox" className="mt-1 size-4" checked={allowOwnerEditAfterRestore}
              onChange={(event) => setAllowOwnerEditAfterRestore(event.target.checked)} />
            <span>
              <span className="block font-bold">پس از بازیابی، اجازه‌ی ویرایش و ارسال مجدد برای صاحب دوره داده شود.</span>
              <span className="block text-sm opacity-75">
                در صورت غیرفعال بودن، دوره پس از بازیابی قفل می‌ماند و وضعیت آن «رد شده» خواهد بود.
              </span>
            </span>
          </label>
          <p className="text-sm text-brand-red">
            دوره تا ۳۰ روز در سطل زباله می‌ماند؛ سپس به‌صورت خودکار برای همیشه حذف می‌شود.
          </p>
          <div className="flex flex-wrap justify-end gap-2">
            <button type="button" className="rounded-lg border border-brand-moss/30 px-4 py-2"
              disabled={busy} onClick={onCancel}>انصراف</button>
            <button type="submit" className={BUTTON + ' bg-brand-red'}
              disabled={busy || !internalReport.trim() || !ownerMessage.trim()}>
              {busy ? 'در حال انتقال…' : 'انتقال به سطل زباله'}
            </button>
          </div>
        </form>
      </section>
    </div>
  )
}
