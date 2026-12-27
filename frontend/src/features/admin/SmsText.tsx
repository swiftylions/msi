import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

type Current = {
  body: string; sample: string; autofill: boolean; domain: string; maxLength: number
  /** sms.ir sends a template kept in its own panel, so this text is not what people receive. */
  templateBased: boolean
}

const URL = '/api/admin/sms-text'

/** The text of the verification SMS. {code} and {domain} stay as they are; the server refuses a text without {code}. */
export function SmsText() {
  const { data, status, reload } = useLoad<Current>(URL)
  const [text, setText] = useState<string>()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const area = useRef<HTMLTextAreaElement>(null)
  const [testPhone, setTestPhone] = useState('')
  const [testResult, setTestResult] = useState('')

  async function sendTest() {
    setBusy(true)
    setTestResult('')
    try {
      const response = await send('POST', `${URL}/test`, { phone: testPhone })
      if (response.status === 200) {
        const answer = await response.json() as { sent: boolean; detail?: string }
        setTestResult(answer.sent
          ? tr('ارسال شد. پیامک را در گوشی ببینید.', 'Sent. Check the phone.')
          : tr('sms.ir نپذیرفت: ', 'sms.ir refused: ') + (answer.detail ?? ''))
      } else {
        setTestResult(tr('شماره درست نیست یا سرور جواب نداد.', 'The number is wrong or the server did not answer.'))
      }
    } catch {
      setTestResult(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    } finally {
      setBusy(false)
    }
  }

  useEffect(() => { if (data && text === undefined) setText(data.body) }, [data, text])

  if (!data || text === undefined) return <LoadState status={status} />

  const preview = text.replaceAll('{code}', '12345').replaceAll('{domain}', data.domain)
  const hasCode = text.includes('{code}')
  const autofill = /^@\{domain\} #\{code\}\s*$/m.test(text)
  const unknown = [...text.matchAll(/\{[^{}]*}/g)].map((m) => m[0]).filter((t) => t !== '{code}' && t !== '{domain}')

  function insert(token: string) {
    const el = area.current
    const start = el?.selectionStart ?? text!.length
    const end = el?.selectionEnd ?? text!.length
    setText(text!.slice(0, start) + token + text!.slice(end))
    requestAnimationFrame(() => { el?.focus(); el?.setSelectionRange(start + token.length, start + token.length) })
  }

  async function save() {
    setBusy(true)
    setError('')
    try {
      const response = await send('PUT', URL, { body: text })
      if (response.status === 204) {
        showToast(tr('ذخیره شد', 'Saved'))
        reload()
      } else if (response.status === 422) {
        setError(tr('متن باید {code} داشته باشد، بیشتر از حد مجاز نباشد و فقط {code} و {domain} را به کار ببرد.', 'The text needs {code}, must fit the limit and may only use {code} and {domain}.'))
      } else {
        setError(tr('انجام نشد.', 'Could not save.'))
      }
    } catch {
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">{tr('متن پیامک تأیید', 'Verification SMS text')}</h2>
      {data.templateBased && (
        <p role="note" className="rounded-2xl border border-brand-moss/30 p-3">
          {tr('درگاه sms.ir با قالبِ تأییدشده در پنل خودش پیامک می‌فرستد، پس متنی که اینجا می‌نویسید فعلاً برای کاربر ارسال نمی‌شود. متن واقعی را در پنل sms.ir عوض کنید و فقط کد در آن جایگزین می‌شود.',
            'sms.ir sends the template approved in its own panel, so the text edited here is not what people get for now. Change the real text in the sms.ir panel; only the code is filled in.')}
        </p>
      )}
      <p>
        {tr('متغیرها را دست نزن: ', 'Keep the variables as they are: ')}
        <bdi dir="ltr">{'{code}'}</bdi>{tr(' کد ۵ رقمی، ', ' the 5-digit code, ')}
        <bdi dir="ltr">{'{domain}'}</bdi>{tr(' نشانی سایت. ', ' the site address. ')}
      </p>
      <div className="flex gap-2">
        <button type="button" className={BUTTON} onClick={() => insert('{code}')}>{'{code}'}</button>
        <button type="button" className={BUTTON} onClick={() => insert('{domain}')}>{'{domain}'}</button>
      </div>
      <label>
        {tr('متن', 'Text')}
        <textarea ref={area} className="h-40 w-full rounded-xl border border-brand-moss/30 p-2" value={text}
          maxLength={data.maxLength} onChange={(e) => setText(e.target.value)} />
        <span className="text-sm opacity-70">{text.length} / {data.maxLength}</span>
      </label>
      {!hasCode && <p role="alert" className="text-brand-red">{tr('بدون {code} ذخیره نمی‌شود.', 'It cannot be saved without {code}.')}</p>}
      {unknown.length > 0 && <p role="alert" className="text-brand-red">{tr('متغیر ناشناخته: ', 'Unknown variable: ')}<bdi dir="ltr">{unknown.join(' ')}</bdi></p>}
      {!autofill && (
        <p className="rounded-2xl border border-brand-moss/30 p-3">
          {tr('خط آخر پیامک باید دقیقاً این باشد تا گوشی کد را خودکار تشخیص دهد (Chrome اندروید): ',
            'For the phone to read the code by itself (Chrome on Android) the last line must be exactly: ')}
          <bdi dir="ltr">{'@{domain} #{code}'}</bdi>
        </p>
      )}
      <div>
        <strong>{tr('پیش‌نمایش', 'Preview')}</strong>
        <pre className="whitespace-pre-wrap rounded-2xl border border-brand-moss/20 p-3 font-sans">{preview}</pre>
      </div>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <button type="button" className={BUTTON} disabled={busy || !hasCode || unknown.length > 0} onClick={() => void save()}>
        {tr('ذخیره', 'Save')}
      </button>
      <div className="flex flex-col gap-2 rounded-2xl border border-brand-moss/30 p-3">
        <strong>{tr('پیامک آزمایشی', 'Test SMS')}</strong>
        <p className="text-sm opacity-70">{tr('یک کد واقعی به این شماره می‌فرستد و اگر sms.ir نپذیرد دلیلش را نشان می‌دهد.', 'Sends a real code to this number and shows sms.ir\'s reason if it refuses.')}</p>
        <input className="rounded-xl border border-brand-moss/30 p-2" dir="ltr" type="tel" aria-label={tr('شماره آزمایش', 'Test number')}
          value={testPhone} onChange={(e) => setTestPhone(e.target.value)} />
        <button type="button" className={BUTTON} disabled={busy || testPhone.trim() === ''} onClick={() => void sendTest()}>
          {tr('ارسال پیامک آزمایشی', 'Send test SMS')}
        </button>
        {testResult && <p role="status" dir="auto">{testResult}</p>}
      </div>
      <Link className="link" to="/admin">{tr('بازگشت به پنل مدیریت', 'Back to admin panel')}</Link>
    </section>
  )
}
