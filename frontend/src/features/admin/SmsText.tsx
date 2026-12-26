import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

type Current = { body: string; sample: string; autofill: boolean; domain: string; maxLength: number; provider: string; templateId: number }

const URL = '/api/admin/sms-text'

/** The text of the verification SMS. {code} and {domain} stay as they are; the server refuses a text without {code}. */
export function SmsText() {
  const { data, status, reload } = useLoad<Current>(URL)
  const [text, setText] = useState<string>()
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const area = useRef<HTMLTextAreaElement>(null)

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
      {data.provider === 'smsir' && (
        <p className="rounded-2xl border border-brand-moss/30 p-3">
          {tr('ارسال واقعی با قالب تأییدشده در پنل SMS.ir انجام می‌شود؛ متن و متغیرهای قالب را باید همان‌جا مدیریت کنید. این ویرایشگر در حالت SMS.ir روی پیام ارسالی اثری ندارد. شناسه قالب تنظیم‌شده: ', 'Live messages use the approved template in the SMS.ir panel. Manage its text and variables there. This editor does not affect SMS.ir messages. Configured template ID: ')}
          <bdi dir="ltr">{data.templateId || tr('تنظیم نشده', 'not configured')}</bdi>
        </p>
      )}
      {data.provider === 'smsir' && (
        <p className="rounded-2xl border border-brand-moss/30 p-3">
          {tr('ارسال واقعی با قالب تأییدشده در پنل SMS.ir انجام می‌شود؛ متن و متغیرهای قالب را باید همان‌جا مدیریت کنید. این ویرایشگر در حالت SMS.ir روی پیام ارسالی اثری ندارد. شناسه قالب تنظیم‌شده: ', 'Live messages use the approved template in the SMS.ir panel. Manage its text and variables there. This editor does not affect SMS.ir messages. Configured template ID: ')}
          <bdi dir="ltr">{data.templateId || tr('تنظیم نشده', 'not configured')}</bdi>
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
          maxLength={data.maxLength} readOnly={data.provider === 'smsir'} onChange={(e) => setText(e.target.value)} />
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
      {data.provider !== 'smsir' && (
        <button type="button" className={BUTTON} disabled={busy || !hasCode || unknown.length > 0} onClick={() => void save()}>
          {tr('ذخیره', 'Save')}
        </button>
      )}
      <Link className="link" to="/admin">{tr('بازگشت به پنل مدیریت', 'Back to admin panel')}</Link>
    </section>
  )
}
