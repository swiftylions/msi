import { type FormEvent, useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { safeNext } from '../../shared/safeNext'
import { fetchMe, type Me, post } from './api'

const ERRORS: Record<number, string> = {
  400: 'شماره تلفن یا رمز معتبر نیست. رمز حداقل ۸ نویسه باشد.',
  401: 'شماره تلفن یا رمز اشتباه است.',
  409: 'این شماره قبلاً ثبت‌نام کرده است.',
  429: 'تلاش‌های زیادی انجام شد. ۱۵ دقیقه بعد دوباره امتحان کنید.',
}
const GENERIC_ERROR = 'خطایی رخ داد. دوباره امتحان کنید.'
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
      setError(GENERIC_ERROR)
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
        if (status !== 201) return setError(ERRORS[status] ?? GENERIC_ERROR)
      }
      const status = await post('login', credentials)
      if (status !== 204) return setError(ERRORS[status] ?? GENERIC_ERROR)
      setPassword('')
      setMe(await fetchMe())
      const next = safeNext(params.get('next'))
      if (next) navigate(next, { replace: true })
    })
  }

  const logout = () =>
    run(async () => {
      const status = await post('logout')
      if (status !== 204) return setError(GENERIC_ERROR)
      setMe(null)
    })

  if (me === undefined) return <p>…</p>

  if (me) {
    const staff = me.role === 'ADMIN' || me.role === 'OWNER'
    const groups: { title: string; links: [string, string][] }[] = [
      { title: 'یادگیری', links: [['/account/courses/purchased', 'دوره‌های خریداری‌شده'], ['/account/playlists', 'پلی‌لیست‌های من']] },
      { title: 'تدریس', links: [['/account/courses/uploaded', 'دوره‌های من'], ['/account/courses/trash', 'سطل زباله‌ی من']] },
      { title: 'مالی', links: [['/account/wallet', 'کیف پول']] },
      { title: 'حساب', links: [['/account/profile', 'پروفایل من']] },
    ]
    if (staff) {
      groups.push({
        title: 'مدیریت',
        links: [
          ['/admin/reviews', 'بررسی دوره‌ها'], ['/admin/courses', 'مدیریت دوره‌ها'], ['/admin/access', 'دسترسی دوره‌ها'],
          ['/admin/suspensions', 'دوره‌های توقیف‌شده'], ['/admin/users', 'مدیریت کاربران'],
          ['/admin/accounting', 'حسابداری'], ...(me.role === 'OWNER' ? [['/admin/finance', 'امور مالی'] as [string, string]] : []),
        ],
      })
    }
    return (
      <section className="flex w-full max-w-3xl flex-col gap-4 text-right">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p>
            وارد شدید: <bdi dir="ltr">{me.phone}</bdi>
          </p>
          <button type="button" className={BUTTON} disabled={busy} onClick={logout}>
            خروج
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
    <form onSubmit={submit} className="flex w-full max-w-xs flex-col gap-3 text-right">
      <label>
        شماره تلفن
        <input className={INPUT} dir="ltr" type="tel" autoComplete="tel" required
          value={phone} onChange={(e) => setPhone(e.target.value)} />
      </label>
      <label>
        رمز عبور
        <input className={INPUT} dir="ltr" type="password" required
          minLength={mode === 'register' ? 8 : undefined}
          autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
          value={password} onChange={(e) => setPassword(e.target.value)} />
      </label>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="submit" className={BUTTON} disabled={busy}>
        {mode === 'login' ? 'ورود' : 'ثبت‌نام'}
      </button>
      <button type="button" className="text-sm underline"
        onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}>
        {mode === 'login' ? 'حساب ندارم، ثبت‌نام' : 'حساب دارم، ورود'}
      </button>
    </form>
  )
}
