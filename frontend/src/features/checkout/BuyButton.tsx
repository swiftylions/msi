import { useState } from 'react'
import { useNavigate } from 'react-router'
import { send } from '../../shared/api'
import { Modal } from '../../shared/Modal'
import { BUTTON } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { TopupDialog } from '../wallet/TopupDialog'
import { toman } from '../pricing/price'
import { tr } from '../../shared/i18n'

const PROBLEMS: Record<number, string> = {
  get 401() { return tr('ابتدا وارد حساب شوید.', 'Please sign in first.') },
  get 403() { return tr('این حساب اجازه‌ی خرید ندارد.', 'This account cannot buy.') },
  get 409() { return tr('این دوره را دارید، فروشی نیست، یا موجودی کافی نیست.', 'You already own this course, it is not for sale, or the balance is not enough.') },
}

/** Courses are bought from the deposit wallet. Short of money, the buyer tops up in a dialog and carries on. */
export function BuyButton({ courseId, priceRial, onBought }: { courseId: string; priceRial: number; onBought?: () => void }) {
  const { data: wallet, reload } = useLoad<{ depositRial: number; topupMaxRial: number }>('/api/wallet')
  const navigate = useNavigate()
  const [dialog, setDialog] = useState<'confirm' | 'topup' | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const short = wallet ? Math.max(0, priceRial - wallet.depositRial) : 0

  async function buy() {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `/api/courses/${courseId}/wallet-purchase`)
      if (response.status === 201) {
        showToast(tr('دوره برای شما باز شد', 'The course is yours now'))
        setDialog(null)
        setBusy(false)
        // Usually we are on the course page already: ask it to look again, otherwise go there.
        if (onBought) onBought()
        else navigate(`/courses/${courseId}`)
        return
      }
      setDialog(null)
      setError(PROBLEMS[response.status] ?? tr('خرید انجام نشد.', 'The purchase failed.'))
    } catch {
      setDialog(null)
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    }
    setBusy(false)
  }

  return (
    <>
      <button type="button" className={BUTTON} disabled={!wallet} onClick={() => setDialog(short > 0 ? 'topup' : 'confirm')}>
        {tr('خرید دوره', 'Buy course')}
      </button>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {dialog === 'confirm' && (
        <Modal title={tr('خرید دوره', 'Buy course')} onClose={() => setDialog(null)}>
          <p>{tr(`${toman(priceRial)} از کیف واریزی شما کم می‌شود.`, `${toman(priceRial)} will be taken from your deposit wallet.`)}</p>
          <div className="flex justify-end gap-2">
            <button type="button" className="rounded-full border border-brand-moss/30 px-4 py-2" onClick={() => setDialog(null)}>{tr('انصراف', 'Cancel')}</button>
            <button type="button" className={BUTTON} disabled={busy} onClick={buy}>{tr('تأیید و خرید', 'Confirm')}</button>
          </div>
        </Modal>
      )}
      {dialog === 'topup' && wallet && (
        <TopupDialog max={wallet.topupMaxRial} needRial={short} onClose={() => setDialog(null)}
          onDone={() => { reload(); setDialog('confirm') }} />
      )}
    </>
  )
}
