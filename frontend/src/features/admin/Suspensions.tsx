import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON, INPUT } from '../../shared/styles'
import { showToast } from '../../shared/toast'
import { useLoad } from '../../shared/useLoad'
import { fetchMe, type Me } from '../auth/api'

type Suspension = {
  id: string
  title: string
  ownerAccountId: string
  suspendedAt: string
  internalReport: string | null
  ownerMessage: string | null
  everPublished: boolean
}

export function Suspensions() {
  const { data, status, reload } = useLoad<Suspension[]>('/api/admin/suspensions')
  const [me, setMe] = useState<Me | null>()

  useEffect(() => {
    let current = true
    fetchMe().then((account) => { if (current) setMe(account) }).catch(() => { if (current) setMe(null) })
    return () => { current = false }
  }, [])

  if (!data || me === undefined) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-start">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">دوره‌های توقیف‌شده</h2>
        <Link className="link" to="/admin/courses">بازگشت به مدیریت دوره‌ها</Link>
      </div>
      <p className="text-sm opacity-75">توقیف مهلت ندارد و چیزی خودکار پاک نمی‌شود.</p>
      {data.length === 0 ? <p>دوره‌ی توقیف‌شده‌ای نیست.</p> : (
        <ul className="flex flex-col gap-3">
          {data.map((item) => <Item key={item.id} item={item} siteOwner={me?.role === 'OWNER'} done={reload} />)}
        </ul>
      )}
    </section>
  )
}

function Item({ item, siteOwner, done }: { item: Suspension; siteOwner: boolean; done: () => void }) {
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function act(method: 'POST' | 'DELETE', path: string, success: string, body?: object) {
    setBusy(true)
    setError('')
    try {
      const response = await send(method, `/api/admin/suspensions/${item.id}${path}`, body)
      if (response.status === 204) {
        showToast(success)
        done()
      } else {
        setError(response.status === 403 ? 'اجازه‌ی این کار را ندارید.' : 'انجام نشد.')
      }
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusy(false)
    }
  }

  function deleteForever() {
    const warning = item.everPublished
      ? ' پول همه‌ی خریداران از درآمد استاد کسر و به کیف آن‌ها برمی‌گردد و دسترسی‌شان قطع می‌شود.'
      : ''
    if (!window.confirm(`دوره «${item.title}» از دیتابیس و آروان برای همیشه حذف شود؟ این کار قابل بازگشت نیست.${warning}`)) return
    void act('DELETE', '', 'به طور کامل حذف شد')
  }

  return (
    <li className="flex flex-col gap-2 rounded-xl border border-brand-moss/20 p-4 break-words">
      <h3 className="font-bold">{item.title}</h3>
      <Link className="self-start link" to={`/courses/${item.id}`}>تماشا</Link>
      <p className="text-sm opacity-75">صاحب دوره: <bdi dir="ltr">{item.ownerAccountId}</bdi></p>
      <p className="text-sm">تاریخ توقیف: {new Date(item.suspendedAt).toLocaleString('fa-IR')}</p>
      {item.internalReport && (
        <p className="whitespace-pre-line rounded-2xl bg-brand-sky/15 p-3 text-sm">
          <strong>گزارش داخلی: </strong>{item.internalReport}
        </p>
      )}
      {item.ownerMessage && (
        <p className="whitespace-pre-line text-sm"><strong>پیام صاحب دوره: </strong>{item.ownerMessage}</p>
      )}
      <label className="text-sm">
        توضیح برای اصلاح
        <input className={INPUT} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <div className="flex flex-wrap gap-2">
        <button type="button" className={BUTTON} disabled={busy}
          onClick={() => act('POST', '/lift', 'توقیف برداشته شد')}>رفع توقیف</button>
        <button type="button" className={BUTTON} disabled={busy || !note.trim()}
          onClick={() => act('POST', '/request-changes', 'برای اصلاح برگشت', { note: note.trim() })}>
          برگشت برای اصلاح
        </button>
        {siteOwner && (
          <button type="button" className={BUTTON + ' bg-brand-red'} disabled={busy} onClick={deleteForever}>
            حذف دائمی
          </button>
        )}
      </div>
    </li>
  )
}
