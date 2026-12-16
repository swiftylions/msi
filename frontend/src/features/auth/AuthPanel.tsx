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
const INPUT = 'w-full rounded-lg border border-brand-moss/30 p-2'
const BUTTON = 'w-full rounded-lg bg-brand-moss p-2 text-white disabled:opacity-50'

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

  const logout = () =>
    run(async () => {
      const status = await post('logout')
      if (status !== 204) return setError(genericError())
      setMe(null)
    })

  if (me === undefined) return <p>…</p>

  if (me) {
    const staff = me.role === 'ADMIN' || me.role === 'OWNER'
    const groups: { title: string; links: [string, string][] }[] = [
      { title: tr('یادگیری', 'Learning'), links: [['/account/courses/purchased', tr('دوره‌های خریداری‌شده', 'Purchased courses')], ['/account/playlists', tr('پلی‌لیست‌های من', 'My playlists')]] },
      { title: tr('تدریس', 'Teaching'), links: [['/account/courses/uploaded', tr('دوره‌های من', 'My courses')], ['/account/courses/trash', tr('سطل زباله‌ی من', 'My trash')]] },
      { title: tr('مالی', 'Money'), links: [['/account/wallet', tr('کیف پول', 'Wallet')]] },
      { title: tr('حساب', 'Account'), links: [['/account/profile', tr('پروفایل من', 'My profile')]] },
    ]
    if (staff) {
      groups.push({
        title: tr('مدیریت', 'Administration'),
        links: [
          ['/admin/reviews', tr('بررسی دوره‌ها', 'Course reviews')], ['/admin/courses', tr('مدیریت دوره‌ها', 'Manage courses')], ['/admin/access', tr('دسترسی دوره‌ها', 'Course access')],
          ['/admin/suspensions', tr('دوره‌های توقیف‌شده', 'Suspended courses')], ['/admin/users', tr('مدیریت کاربران', 'Manage users')],
          ['/admin/accounting', tr('حسابداری', 'Accounting')], ...(me.role === 'OWNER' ? [['/admin/finance', tr('امور مالی', 'Finance')] as [string, string], ['/admin/video', tr('تنظیمات ویدیو', 'Video settings')] as [string, string]] : []),
        ],
      })
    }
    return (
      <section className="flex w-full max-w-3xl flex-col gap-4 text-start">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p>
            {tr('وارد شدید:', 'Signed in:')} <bdi dir="ltr">{me.phone}</bdi>
          </p>
          <button type="button" className={BUTTON} disabled={busy} onClick={logout}>
            {tr('خروج', 'Sign out')}
          </button>
        </div>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
        <div className="grid gap-3 sm:grid-cols-2">
          {groups.map((group) => (
            <nav key={group.title} aria-label={group.title} className="flex flex-col gap-2 rounded-lg bg-brand-sky/15 p-3">
              <h2 className="font-bold">{group.title}</h2>
              {group.links.map(([to, label]) => (
                <Link key={to} className="underline" to={to}>
                  {label}
                </Link>
              ))}
            </nav>
          ))}
        </div>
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
      <button type="button" className="text-sm underline"
        onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}>
        {mode === 'login' ? tr('حساب ندارم، ثبت‌نام', 'No account? Register') : tr('حساب دارم، ورود', 'Have an account? Sign in')}
      </button>
    </form>
  )
}
