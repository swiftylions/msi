import { type FormEvent, useState } from 'react'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { Modal } from '../../shared/Modal'
import { showToast } from '../../shared/toast'

export type ReportKind = 'PROFILE' | 'COURSE' | 'RATING'

export const REASONS: [string, string][] = [
  ['SPAM', tr('هرزنامه یا تبلیغ', 'Spam or advertising')],
  ['ABUSIVE', tr('توهین یا آزار', 'Abuse or harassment')],
  ['INAPPROPRIATE', tr('محتوای نامناسب', 'Inappropriate content')],
  ['COPYRIGHT', tr('نقض حق نشر', 'Copyright')],
  ['OTHER', tr('سایر', 'Other')],
]

/** «گزارش»: a small form in a dialog. `target` is the username for a profile, the id for a course or a rating. */
export function ReportButton({ kind, target }: { kind: ReportKind; target: string }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('SPAM')
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    try {
      const status = (await send('POST', '/api/reports', { kind, target, reason, note: note.trim() })).status
      if (status === 204) {
        showToast(tr('گزارش ثبت شد؛ ممنون', 'Report sent, thank you'))
        setOpen(false)
        setNote('')
      } else if (status === 422) {
        showToast(tr('گزارش مورد خودتان ممکن نیست', 'You cannot report your own'))
      } else if (status === 401) {
        showToast(tr('ابتدا وارد حساب شوید', 'Sign in first'))
      } else {
        showToast(tr('ثبت نشد', 'Could not send it'))
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <button type="button" className="link text-sm opacity-80" onClick={() => setOpen(true)}>
        {tr('گزارش', 'Report')}
      </button>
      {open && (
        <Modal title={tr('گزارش تخلف', 'Report a problem')} onClose={() => setOpen(false)}>
          <form onSubmit={submit} className="flex flex-col gap-3">
            <label>
              {tr('دلیل', 'Reason')}
              <select className="w-full rounded-xl border border-brand-moss/30 p-2" value={reason}
                onChange={(e) => setReason(e.target.value)}>
                {REASONS.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
              </select>
            </label>
            <label>
              {tr('توضیح (اختیاری)', 'Details (optional)')}
              <textarea className="w-full rounded-xl border border-brand-moss/30 p-2" rows={3} maxLength={500}
                value={note} onChange={(e) => setNote(e.target.value)} />
            </label>
            <button type="submit" disabled={busy} className="rounded-2xl bg-brand-moss p-2 text-white disabled:opacity-50">
              {tr('ارسال گزارش', 'Send report')}
            </button>
          </form>
        </Modal>
      )}
    </>
  )
}
