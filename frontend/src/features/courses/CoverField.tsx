import { useState } from 'react'
import { INPUT } from '../../shared/styles'
import { coverUrl, uploadCover } from './cover'

type Props = { courseId: string; cover: string | null; editable: boolean; reload: () => void }

export function CoverField({ courseId, cover, editable, reload }: Props) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function pick(input: HTMLInputElement) {
    const file = input.files?.[0]
    if (!file) return
    setBusy(true)
    setError('')
    const failure = await uploadCover(courseId, file)
    // Cleared, so picking the same file again is noticed.
    input.value = ''
    setBusy(false)
    if (failure) setError(failure)
    else reload()
  }

  return (
    <div className="flex flex-col gap-2">
      {cover && (
        <img className="aspect-video w-full rounded-2xl object-cover" src={coverUrl(courseId, cover)} alt="کاور دوره" />
      )}
      {editable && (
        <label>
          تصویر کاور (دست‌کم ۱۲۸۰×۷۲۰؛ به نسبت ۱۶:۹ از وسط بریده می‌شود)
          <input className={INPUT} type="file" accept="image/jpeg,image/png,image/webp" disabled={busy}
            onChange={(e) => pick(e.target)} />
        </label>
      )}
      {busy && <p role="status">در حال آپلود…</p>}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </div>
  )
}
