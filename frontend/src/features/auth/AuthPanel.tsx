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
    return (
      <section className="flex w-full max-w-xs flex-col gap-3">
        <p>
          وارد شدید: <bdi dir="ltr">{me.phone}</bdi>
        </p>
        <Link className="underline" to="/account/profile">
          پروفایل من
        </Link>
        <Link className="underline" to="/account/playlists">
          پلی‌لیست‌های من
        </Link>
        <Link className="underline" to="/account/wallet">
          کیف پول
        </Link>
        {me.role === 'OWNER' && (
          <Link className="underline" to="/admin/finance">
            امور مالی
          </Link>
        )}
        <Link className="underline" to="/account/courses/purchased">
          دوره‌های خریداری‌شده
        </Link>
        <Link className="underline" to="/account/courses/uploaded">
          دوره‌های من
        </Link>
        <Link className="underline" to="/account/courses/trash">
          سطل زباله‌ی من
        </Link>
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/reviews">
            بررسی دوره‌ها
          </Link>
        )}
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/accounting">
            حسابداری
          </Link>
        )}
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/courses">
            مدیریت دوره‌ها
          </Link>
        )}
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/access">
            دسترسی دوره‌ها
          </Link>
        )}
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/users">
            مدیریت کاربران
          </Link>
        )}
        {(me.role === 'ADMIN' || me.role === 'OWNER') && (
          <Link className="underline" to="/admin/suspensions">
            دوره‌های توقیف‌شده
          </Link>
        )}
        <button type="button" className={BUTTON} disabled={busy} onClick={logout}>
          خروج
        </button>
        {error && <p role="alert" className="text-brand-red">{error}</p>}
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
