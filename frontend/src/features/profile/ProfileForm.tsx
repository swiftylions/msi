import { type FormEvent, useEffect, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import type { Profile } from './types'

const ERRORS: Record<number, string> = {
  400: 'نام کاربری معتبر نیست: ۳ تا ۳۰ حرف انگلیسی، عدد یا _ و با حرف شروع شود. بعضی نام‌ها هم رزرو شده‌اند.',
  401: 'ابتدا وارد حساب شوید.',
  409: 'این نام کاربری قبلاً گرفته شده است.',
  422: 'نام کاربری قابل تغییر نیست.',
}
const GENERIC_ERROR = 'خطایی رخ داد. دوباره امتحان کنید.'
const INPUT = 'w-full rounded-lg border border-brand-moss/30 p-2 read-only:bg-brand-moss/10'

export function ProfileForm() {
  const [state, setState] = useState<'loading' | 'ready' | 'signedOut' | 'failed'>('loading')
  const [form, setForm] = useState<Profile>({ username: '', displayName: '', stageName: '', bio: '' })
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
          setForm(profile)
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
      const res = await send('PUT', '/api/profile', form)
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

  const field = (name: keyof Profile) => ({
    value: form[name],
    onChange: (e: { target: { value: string } }) => setForm({ ...form, [name]: e.target.value }),
  })

  if (state === 'loading') return <p>…</p>
  if (state === 'failed') return <p role="alert">{GENERIC_ERROR}</p>
  if (state === 'signedOut') return <Link className="underline" to="/account">برای ویرایش پروفایل وارد شوید</Link>

  return (
    <form onSubmit={submit} className="flex w-full max-w-sm flex-col gap-3 text-right">
      <label>
        نام کاربری
        <input className={INPUT} dir="ltr" required minLength={3} maxLength={30}
          readOnly={savedUsername !== ''} {...field('username')} />
      </label>
      <p className="text-sm">
        {savedUsername ? 'نام کاربری قابل تغییر نیست.' : 'با دقت انتخاب کنید؛ بعداً قابل تغییر نیست.'}
      </p>
      <label>
        نام کامل
        <input className={INPUT} required maxLength={60} autoComplete="name" {...field('displayName')} />
      </label>
      <label>
        نام هنری (اختیاری)
        <input className={INPUT} maxLength={60} {...field('stageName')} />
      </label>
      <label>
        معرفی
        <textarea className={INPUT} rows={4} maxLength={500} {...field('bio')} />
      </label>
      {message && (
        <p role={message.ok ? 'status' : 'alert'} className={message.ok ? '' : 'text-brand-red'}>
          {message.text}
        </p>
      )}
      <button type="submit" disabled={busy}
        className="rounded-lg bg-brand-moss p-2 text-white disabled:opacity-50">
        ذخیره
      </button>
      {savedUsername && <Link className="underline" to={`/${savedUsername}`}>دیدن صفحه‌ی عمومی</Link>}
      <Link className="underline" to="/account/playlists">پلی‌لیست‌های من</Link>
      <Link className="underline" to="/">صفحه‌ی اصلی</Link>
    </form>
  )
}
