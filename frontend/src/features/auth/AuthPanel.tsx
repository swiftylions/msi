import { type FormEvent, useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { safeNext } from '../../shared/safeNext'
import { fetchMe, type Me, post } from './api'
import { tr } from '../../shared/i18n'

const ERRORS: Record<number, string> = {
  get 400() { return tr('شماره تلفن یا رمز معتبر نیست. رمز حداقل ۸ نویسه باشد.', 'The phone number or password is not valid. The password needs at least 8 characters.') },
  get 401() { return tr('شماره تلفن یا رمز اشتباه است.', 'Wrong phone number or password.') },
  get 409() { return tr('این شماره قبلاً ثبت‌نام کرده است.', 'This number is already registered.') },
  get 429() { return tr('تلاش‌های زیادی انجام شد. ۱۵ دقیقه بعد دوباره امتحان کنید.', 'Too many attempts. Try again in 15 minutes.') },
}
const genericError = () => tr('خطایی رخ داد. دوباره امتحان کنید.', 'Something went wrong. Please try again.')
const INPUT = 'w-full rounded-xl border border-brand-moss/30 p-2'
const BUTTON = 'w-full rounded-full bg-action px-5 py-2 font-bold text-white shadow-m transition hover:brightness-110 active:scale-95 disabled:opacity-50'

export function AuthPanel() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [me, setMe] = useState<Me | null>()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    fetchMe()
      .then(setMe)
      .catch(() => setMe(null))
  }, [])

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError('')
    try {
      await action()
    } catch {
      setError(genericError())
    } finally {
      setBusy(false)
    }
  }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    return run(async () => {
      const credentials = { phone, password }
      if (mode === 'register') {
        const status = await post('register', credentials)
        if (status !== 201) return setError(ERRORS[status] ?? genericError())
      }
      const status = await post('login', credentials)
      if (status !== 204) return setError(ERRORS[status] ?? genericError())
      setPassword('')
      setMe(await fetchMe())
      const next = safeNext(params.get('next'))
      if (next) navigate(next, { replace: true })
    })
  }

  if (me === undefined) return <p>…</p>

  if (me) {
    return (
      <section className="flex w-full max-w-md flex-col gap-1 rounded-2xl border border-brand-moss/20 p-4 text-start shadow-s">
        <h2 className="text-lg font-bold">{tr('حساب من', 'My account')}</h2>
        <p>
          {tr('وارد شدید:', 'Signed in:')} <bdi dir="ltr">{me.phone}</bdi>
        </p>
        <p className="text-sm opacity-70">{tr('برای آپلود دوره، نام کاربری و نام نمایشی را در پروفایل تعیین کنید.', 'To upload courses, set your username and display name in your profile.')}</p>
        <Link className="link mt-2 self-start" to="/account/profile">{tr('ویرایش پروفایل', 'Edit profile')}</Link>
      </section>
    )
  }

  return (
    <form onSubmit={submit} className="flex w-full max-w-xs flex-col gap-3 text-start">
      <label>
        {tr('شماره تلفن', 'Phone number')}
        <input className={INPUT} dir="ltr" type="tel" autoComplete="tel" required
          value={phone} onChange={(e) => setPhone(e.target.value)} />
      </label>
      <label>
        {tr('رمز عبور', 'Password')}
        <input className={INPUT} dir="ltr" type="password" required
          minLength={mode === 'register' ? 8 : undefined}
          autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
          value={password} onChange={(e) => setPassword(e.target.value)} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="submit" className={BUTTON} disabled={busy}>
        {mode === 'login' ? tr('ورود', 'Sign in') : tr('ثبت‌نام', 'Register')}
      </button>
      <button type="button" className="text-sm link"
        onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}>
        {mode === 'login' ? tr('حساب ندارم، ثبت‌نام', 'No account? Register') : tr('حساب دارم، ورود', 'Have an account? Sign in')}
      </button>
    </form>
  )
}
