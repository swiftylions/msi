import { useEffect, useState } from 'react'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { parseDigits, toman } from './price'

type Member = { accountId: string; username: string; displayName: string; shareBp: number; status: 'PENDING' | 'ACCEPTED' }
type Overview = { ownerShareBp: number; members: Member[]; editable: boolean }
type Found = { username: string; displayName: string; stageName: string }
type Row = { username: string; displayName: string; percent: string; status?: Member['status'] }

const MAX = 4

/** Up to four people share the seller's part of the price; the owner keeps what is left. Locked once sent for review. */
export function Collaborators({ courseId, sellerShareRial }: { courseId: string; sellerShareRial: number | null }) {
  const { data, status, reload } = useLoad<Overview>(`/api/courses/${courseId}/collaborators`)
  if (!data) return <LoadState status={status} />
  const overview: Overview = { ...data, members: Array.isArray(data.members) ? data.members : [] }
  return <Editor key={JSON.stringify(overview)} courseId={courseId} initial={overview} sellerShareRial={sellerShareRial} reload={reload} />
}

function Editor({ courseId, initial, sellerShareRial, reload }: {
  courseId: string; initial: Overview; sellerShareRial: number | null; reload: () => void
}) {
  const locked = !initial.editable
  const [rows, setRows] = useState<Row[]>(initial.members.map((m) => ({
    username: m.username, displayName: m.displayName, percent: String(m.shareBp / 100), status: m.status,
  })))
  const [text, setText] = useState('')
  const [found, setFound] = useState<Found[]>([])
  const [message, setMessage] = useState('')

  useEffect(() => {
    if (locked || text.trim().length < 2) return setFound([])
    let current = true
    const wait = setTimeout(async () => {
      try {
        const res = await fetch(`/api/collaborators/search?q=${encodeURIComponent(text.trim())}`)
        if (current && res.ok) setFound((await res.json()) as Found[])
      } catch {
        if (current) setFound([])
      }
    }, 300)
    return () => {
      current = false
      clearTimeout(wait)
    }
  }, [text, locked])

  const parts = rows.map((r) => parseDigits(r.percent))
  const given = parts.reduce<number>((sum, p) => sum + (p ?? 0), 0)
  const ownerPercent = 100 - given
  const valid = parts.every((p) => p !== null && p >= 1 && p <= 99) && ownerPercent >= 1
  const amount = (percent: number) => sellerShareRial === null ? null : Math.floor(sellerShareRial * percent / 100)
  const ownerAmount = sellerShareRial === null ? null : sellerShareRial - rows.reduce((s, _, i) => s + (amount(parts[i] ?? 0) ?? 0), 0)

  function add(person: Found) {
    if (rows.length >= MAX || rows.some((r) => r.username === person.username)) return
    setRows([...rows, { username: person.username, displayName: person.displayName, percent: '' }])
    setText('')
    setFound([])
  }

  async function save() {
    setMessage('')
    const body = { collaborators: rows.map((r, i) => ({ username: r.username, shareBp: (parts[i] ?? 0) * 100 })) }
    const res = await send('PUT', `/api/courses/${courseId}/collaborators`, body)
    if (res.status === 204) return reload()
    setMessage(res.status === 409 ? 'تقسیم درآمد قفل شده است.' : 'ذخیره نشد؛ درصدها و افراد را بررسی کنید.')
  }

  const changed = JSON.stringify(rows.map((r) => [r.username, r.percent])) !==
    JSON.stringify(initial.members.map((m) => [m.username, String(m.shareBp / 100)]))

  return (
    <section className="flex flex-col gap-3" aria-label="تقسیم درآمد">
      <h3 className="font-bold">تقسیم درآمد با همکاران</h3>
      <p className="text-sm">
        درصدها از سهم شما از قیمت (همان «سهم شما») حساب می‌شوند و جمع همه‌ی سهم‌ها همیشه ۱۰۰٪ است. کمیسیون سایت جدا و روی قیمت اضافه می‌شود.
        {locked ? ' با ارسال دوره برای بررسی، تقسیم درآمد قفل شده و دیگر قابل ویرایش نیست.' : ' حداکثر ۴ همکار؛ هر کدام باید سهم خود را بپذیرد تا بتوانید دوره را برای بررسی بفرستید.'}
      </p>
      <ul className="flex flex-col gap-2">
        <li className="flex flex-wrap items-center gap-2 rounded-2xl bg-brand-sky/20 p-2">
          <span className="font-bold">شما (صاحب دوره)</span>
          <span className="ms-auto">{ownerPercent.toLocaleString('fa-IR')}٪</span>
          {ownerAmount !== null && <span className="text-sm">{toman(ownerAmount)}</span>}
        </li>
        {rows.map((row, i) => (
          <li key={row.username} className="flex flex-wrap items-center gap-2 rounded-2xl border border-brand-moss/20 p-2">
            <span className="font-bold">{row.displayName}</span>
            <bdi dir="ltr" className="text-sm">@{row.username}</bdi>
            {row.status && <span className="text-sm">{row.status === 'ACCEPTED' ? 'پذیرفته' : 'منتظر پذیرش'}</span>}
            <span className="ms-auto flex items-center gap-1">
              <input aria-label={`درصد ${row.displayName}`} className={`${INPUT} w-16`} dir="ltr" inputMode="numeric" maxLength={2} value={row.percent} disabled={locked}
                onChange={(e) => setRows(rows.map((r, j) => (j === i ? { ...r, percent: e.target.value, status: undefined } : r)))} />٪
            </span>
            {parts[i] !== null && ownerAmount !== null && <span className="text-sm">{toman(amount(parts[i]!)!)}</span>}
            {!locked && (
              <button type="button" className="text-brand-red link" onClick={() => setRows(rows.filter((_, j) => j !== i))}>
                حذف
              </button>
            )}
          </li>
        ))}
      </ul>
      {!locked && rows.length < MAX && (
        <div className="flex flex-col gap-1">
          <label>
            افزودن همکار (با شناسه یا نام کامل)
            <input className={INPUT} value={text} maxLength={60} onChange={(e) => setText(e.target.value)} />
          </label>
          {found.length > 0 && (
            <ul className="flex flex-col gap-1">
              {found.filter((f) => !rows.some((r) => r.username === f.username)).map((f) => (
                <li key={f.username}>
                  <button type="button" className="w-full rounded-xl border border-brand-moss/30 p-2 text-start"
                    onClick={() => add(f)}>
                    {f.displayName} <bdi dir="ltr">@{f.username}</bdi>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
      {!locked && rows.length > 0 && !valid && (
        <p role="alert" className="text-brand-red">هر سهم باید عددی بین ۱ تا ۹۹ باشد و سهم شما نباید صفر شود.</p>
      )}
      {!locked && (
        <button type="button" disabled={!valid || !changed} onClick={() => void save()}
          className="w-fit rounded-2xl bg-brand-moss px-4 py-2 text-white disabled:opacity-50">
          ذخیره‌ی تقسیم درآمد
        </button>
      )}
      {message && <p role="status">{message}</p>}
    </section>
  )
}
