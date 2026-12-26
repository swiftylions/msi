import { type FormEvent, useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { safeNext } from '../../shared/safeNext'
import { fetchMe, type Me, post, requestCode } from './api'
import { OtpInput, useWebOtp } from './OtpInput'
import { tr } from '../../shared/i18n'

const ERRORS: Record<number, string> = {
  get 400() { return tr('شماره تلفن یا رمز معتبر نیست. رمز حداقل ۸ نویسه باشد.', 'The phone number or password is not valid. The password needs at least 8 characters.') },
  get 401() { return tr('شماره تلفن یا رمز اشتباه است.', 'Wrong phone number or password.') },
  get 409() { return tr('این شماره قبلاً ثبت‌نام کرده است.', 'This number is already registered.') },
  get 422() { return tr('کد اشتباه است یا منقضی شده. کد جدید بگیرید.', 'The code is wrong or has expired. Ask for a new one.') },
  get 503() { return tr('ارسال پیامک ممکن نشد. کمی بعد دوباره امتحان کنید.', 'The SMS could not be sent. Try again in a moment.') },
  get 429() { return tr('تلاش‌های زیادی انجام شد. ۱۵ دقیقه بعد دوباره امتحان کنید.', 'Too many attempts. Try again in 15 minutes.') },
}
const genericError = () => tr('خطایی رخ داد. دوباره امتحان کنید.', 'Something went wrong. Please try again.')
const INPUT = 'w-full rounded-xl border border-brand-moss/30 p-2'
const BUTTON = 'w-full rounded-full bg-action px-5 py-2 font-bold text-white shadow-m transition hover:brightness-110 active:scale-95 disabled:opacity-50'

/** 90 -> 1:30 ; an hour or more -> hours and minutes. */
function formatWait(seconds: number) {
  if (seconds >= 3600) {
    const hours = Math.floor(seconds / 3600)
    const minutes = Math.ceil((seconds % 3600) / 60)
    return minutes === 0 ? tr(`${hours} ساعت`, `${hours} h`)
      : tr(`${hours} ساعت و ${minutes} دقیقه`, `${hours} h ${minutes} min`)
  }
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, '0')}`
}

export function AuthPanel() {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [me, setMe] = useState<Me | null>()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  // Registration has two steps: phone and password, then the code we SMS to that phone.
  const [step, setStep] = useState<'details' | 'code'>('details')
  const [code, setCode] = useState('')
  const [wait, setWait] = useState(0)

  useEffect(() => {
    if (wait <= 0) return
    const timer = setTimeout(() => setWait((w) => w - 1), 1000)
    return () => clearTimeout(timer)
  }, [wait])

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

  /** Asks for a code. Returns true if the page can go on to the code step (or needs no code). */
  async function askForCode(): Promise<'sent' | 'none' | 'failed'> {
    const answer = await requestCode(phone)
    if (answer.status === 204) return 'none'
    if (answer.status === 200) {
      setWait(answer.wait ?? 120)
      setCode('')
      return 'sent'
    }
    if (answer.status === 429) {
      setWait(answer.wait ?? 0)
      // A code was sent a moment ago: go on to typing it.
      if (answer.reason === 'COOLDOWN') return 'sent'
      setError(answer.reason === 'LIMIT'
        ? tr(`تعداد درخواست کد بیش از حد مجاز است. ${formatWait(answer.wait ?? 0)} دیگر دوباره امتحان کنید.`,
          `Too many code requests. Try again in ${formatWait(answer.wait ?? 0)}.`)
        : tr('برای کد بعدی کمی صبر کنید.', 'Wait a little for the next code.'))
      return 'failed'
    }
    setError(ERRORS[answer.status] ?? genericError())
    return 'failed'
  }

  const resend = () => run(async () => {
    setError('')
    await askForCode()
  })

  async function finish(withCode?: string) {
    const credentials = { phone, password, code: withCode }
    const status = await post('register', credentials)
    if (status !== 201) {
      if (status === 422) setCode('')
      return setError(ERRORS[status] ?? genericError())
    }
    return login()
  }

  async function login() {
    const status = await post('login', { phone, password })
    if (status !== 204) return setError(ERRORS[status] ?? genericError())
    setPassword('')
    setCode('')
    setStep('details')
    setMe(await fetchMe())
    const next = safeNext(params.get('next'))
    if (next) navigate(next, { replace: true })
  }

  useWebOtp(mode === 'register' && step === 'code', (received) => setCode(received.replace(/\D/g, '').slice(0, 5)))

  const submit = (event: FormEvent) => {
    event.preventDefault()
    return run(async () => {
      if (mode === 'register') {
        if (step === 'details') {
          const result = await askForCode()
          if (result === 'sent') setStep('code')
          if (result === 'none') await finish()
          return
        }
        if (code.length !== 5) return
        return finish(code)
      }
      await login()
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

  const codeStep = mode === 'register' && step === 'code'
  return (
    <form onSubmit={submit} className="flex w-full max-w-xs flex-col gap-3 text-start">
      {codeStep ? (
        <>
          <p>
            {tr('کد ۵ رقمی که پیامک شد را وارد کنید:', 'Enter the 5-digit code we sent by SMS:')}
            {' '}<bdi dir="ltr">{phone}</bdi>
          </p>
          <OtpInput value={code} onChange={setCode} disabled={busy} label={tr('رقم کد', 'Code digit')}
            onComplete={(full) => void run(() => finish(full))} />
          <button type="submit" className={BUTTON} disabled={busy || code.length !== 5}>
            {tr('تأیید و ثبت‌نام', 'Verify and register')}
          </button>
          <button type="button" className="text-sm link" disabled={busy || wait > 0} onClick={() => void resend()}>
            {wait > 0
              ? tr(`ارسال دوباره‌ی کد تا ${formatWait(wait)} دیگر`, `Send the code again in ${formatWait(wait)}`)
              : tr('ارسال دوباره‌ی کد', 'Send the code again')}
          </button>
          <button type="button" className="text-sm link"
            onClick={() => { setStep('details'); setCode(''); setError('') }}>
            {tr('اصلاح شماره یا رمز', 'Change number or password')}
          </button>
        </>
      ) : (
        <>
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
          <button type="submit" className={BUTTON} disabled={busy}>
            {mode === 'login' ? tr('ورود', 'Sign in') : tr('ارسال کد تأیید', 'Send the code')}
          </button>
          <button type="button" className="text-sm link"
            onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}>
            {mode === 'login' ? tr('حساب ندارم، ثبت‌نام', 'No account? Register') : tr('حساب دارم، ورود', 'Have an account? Sign in')}
          </button>
        </>
      )}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
    </form>
  )
}
