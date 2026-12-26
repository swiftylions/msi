import { type FormEvent, useEffect, useState } from 'react'
import { Link } from 'react-router'
import { csrfHeader, send } from '../../shared/api'
import { EMPTY_PROFILE, imageUrl, jalaliYear, LINK_KINDS, type Profile } from './types'

const ERRORS: Record<number, string> = {
  400: 'نام کاربری معتبر نیست: ۳ تا ۳۰ حرف انگلیسی، عدد یا _ و با حرف شروع شود. بعضی نام‌ها هم رزرو شده‌اند.',
  401: 'ابتدا وارد حساب شوید.',
  409: 'این نام کاربری قبلاً گرفته شده است.',
  422: 'نام کاربری قابل تغییر نیست.',
}
const IMAGE_ERRORS: Record<number, string> = {
  409: 'ابتدا پروفایل را با یک نام کاربری ذخیره کنید.',
  413: 'حجم عکس زیاد است (حداکثر ۵ مگابایت).',
  415: 'فقط عکس JPEG یا PNG پذیرفته می‌شود.',
  422: 'اندازه‌ی عکس مناسب نیست؛ عکس بزرگ‌تر یا با نسبت درست انتخاب کنید.',
}
const GENERIC_ERROR = 'خطایی رخ داد. دوباره امتحان کنید.'
const INPUT = 'w-full rounded-xl border border-brand-moss/30 p-2 read-only:bg-brand-moss/10'

export function ProfileForm() {
  const [state, setState] = useState<'loading' | 'ready' | 'signedOut' | 'failed'>('loading')
  const [form, setForm] = useState<Profile>(EMPTY_PROFILE)
  const [savedUsername, setSavedUsername] = useState('')
  const [message, setMessage] = useState<{ ok: boolean; text: string }>()
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    fetch('/api/profile')
      .then(async (res) => {
        if (res.status === 401) return setState('signedOut')
        if (res.status !== 404) {
          if (!res.ok) return setState('failed')
          const profile: Profile = await res.json()
          setForm({ ...EMPTY_PROFILE, ...profile, links: profile.links ?? {} })
          setSavedUsername(profile.username)
        }
        setState('ready')
      })
      .catch(() => setState('failed'))
  }, [])

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setMessage(undefined)
    try {
      const { hasAvatar, hasHeader, version, followers, ...rest } = form
      void hasAvatar; void hasHeader; void version; void followers
      const links = Object.fromEntries(LINK_KINDS.map(([k]) => [k, form.links[k] ?? '']))
      const res = await send('PUT', '/api/profile', { ...rest, links })
      if (res.status === 204) {
        const username = form.username.trim().toLowerCase()
        setForm({ ...form, username })
        setSavedUsername(username)
        setMessage({ ok: true, text: 'ذخیره شد.' })
      } else {
        setMessage({ ok: false, text: ERRORS[res.status] ?? GENERIC_ERROR })
      }
    } catch {
      setMessage({ ok: false, text: GENERIC_ERROR })
    } finally {
      setBusy(false)
    }
  }

  async function upload(kind: 'avatar' | 'header', file: File | undefined) {
    if (!file) return
    setMessage(undefined)
    const res = await fetch(`/api/profile/${kind}`, {
      method: 'PUT',
      headers: { 'Content-Type': file.type, ...(await csrfHeader()) },
      body: file,
    })
    if (res.status === 204) {
      setForm((f) => ({ ...f, [kind === 'avatar' ? 'hasAvatar' : 'hasHeader']: true, version: Date.now() }))
    } else {
      setMessage({ ok: false, text: IMAGE_ERRORS[res.status] ?? GENERIC_ERROR })
    }
  }

  async function removeImage(kind: 'avatar' | 'header') {
    const res = await send('DELETE', `/api/profile/${kind}`)
    if (res.status === 204) setForm((f) => ({ ...f, [kind === 'avatar' ? 'hasAvatar' : 'hasHeader']: false }))
  }

  const text = (name: 'username' | 'displayName' | 'stageName' | 'bio' | 'activity') => ({
    value: form[name],
    onChange: (e: { target: { value: string } }) => setForm({ ...form, [name]: e.target.value }),
  })

  if (state === 'loading') return <p>…</p>
  if (state === 'failed') return <p role="alert">{GENERIC_ERROR}</p>
  if (state === 'signedOut') return <Link className="link" to="/account">برای ویرایش پروفایل وارد شوید</Link>

  return (
    <form onSubmit={submit} className="flex w-full max-w-sm flex-col gap-3 text-start">
      <label>
        نام کاربری
        <input className={INPUT} dir="ltr" required minLength={3} maxLength={30}
          readOnly={savedUsername !== ''} {...text('username')} />
      </label>
      <p className="text-sm">
        {savedUsername ? 'نام کاربری قابل تغییر نیست.' : 'با دقت انتخاب کنید؛ بعداً قابل تغییر نیست.'}
      </p>
      <label>
        نام کامل
        <input className={INPUT} required maxLength={60} autoComplete="name" {...text('displayName')} />
      </label>
      <label>
        نام هنری (اختیاری)
        <input className={INPUT} maxLength={60} {...text('stageName')} />
      </label>
      <label>
        زمینه‌ی فعالیت (اختیاری)
        <input className={INPUT} maxLength={60} {...text('activity')} />
      </label>
      <label>
        معرفی
        <textarea className={INPUT} rows={4} maxLength={500} {...text('bio')} />
      </label>
      <label>
        سال تولد شمسی (اختیاری)
        <input className={INPUT} dir="ltr" type="number" min={1300} max={jalaliYear()}
          value={form.birthYear ?? ''}
          onChange={(e) => {
            const year = e.target.value === '' ? null : Number(e.target.value)
            setForm({ ...form, birthYear: year, showAge: year === null ? false : form.showAge })
          }} />
      </label>
      <label className="flex items-center gap-2">
        <input type="checkbox" checked={form.showAge} disabled={form.birthYear === null}
          onChange={(e) => setForm({ ...form, showAge: e.target.checked })} />
        نمایش سن در صفحه‌ی عمومی
      </label>
      <fieldset className="flex flex-col gap-2">
        <legend>پیوندها (اختیاری)</legend>
        {LINK_KINDS.map(([kind, label]) => (
          <label key={kind}>
            {label}
            <input className={INPUT} dir="ltr" maxLength={200} value={form.links[kind] ?? ''}
              onChange={(e) => setForm({ ...form, links: { ...form.links, [kind]: e.target.value } })} />
          </label>
        ))}
      </fieldset>
      {savedUsername && (
        <fieldset className="flex flex-col gap-3">
          <legend>عکس‌ها</legend>
          {(['avatar', 'header'] as const).map((kind) => {
            const has = kind === 'avatar' ? form.hasAvatar : form.hasHeader
            return (
              <div key={kind} className="flex flex-col gap-2">
                <span>{kind === 'avatar' ? 'عکس پروفایل' : 'عکس سربرگ'}</span>
                {has && (
                  <img alt="" className={kind === 'avatar' ? 'h-24 w-24 rounded-full object-cover' : 'h-24 w-full rounded-xl object-cover'}
                    src={imageUrl(savedUsername, kind, form.version)} />
                )}
                <input type="file" accept="image/jpeg,image/png" aria-label={kind === 'avatar' ? 'انتخاب عکس پروفایل' : 'انتخاب عکس سربرگ'}
                  onChange={(e) => { void upload(kind, e.target.files?.[0]); e.target.value = '' }} />
                {has && (
                  <button type="button" className="w-fit text-brand-red underline" onClick={() => void removeImage(kind)}>
                    حذف عکس
                  </button>
                )}
              </div>
            )
          })}
        </fieldset>
      )}
      {message && (
        <p role={message.ok ? 'status' : 'alert'} className={message.ok ? '' : 'text-brand-red'}>
          {message.text}
        </p>
      )}
      <button type="submit" disabled={busy}
        className="rounded-2xl bg-brand-moss p-2 text-white disabled:opacity-50">
        ذخیره
      </button>
      {savedUsername && <Link className="link" to={`/${savedUsername}`}>دیدن صفحه‌ی عمومی</Link>}
      <Link className="link" to="/account/playlists">پلی‌لیست‌های من</Link>
      <Link className="link" to="/">صفحه‌ی اصلی</Link>
    </form>
  )
}
