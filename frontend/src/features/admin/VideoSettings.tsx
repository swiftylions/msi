import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { showToast } from '../../shared/toast'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

type Settings = { storage: string; ipLock: boolean; linkMinutes: number }

const URL = '/api/admin/video-settings'

export function VideoSettings() {
  const { data, status, reload } = useLoad<Settings>(URL)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  if (!data) return <LoadState status={status} />

  async function change(ipLock: boolean) {
    setBusy(true)
    setError('')
    try {
      const response = await send('PUT', URL, { ipLock })
      if (response.status === 204) {
        showToast(tr('ذخیره شد', 'Saved'))
      } else if (response.status === 502) {
        setError(tr('روی بعضی کانال‌های آروان اعمال نشد. دوباره امتحان کن.', 'Some Arvan channels were not changed. Try again.'))
      } else {
        setError(tr('انجام نشد.', 'Could not save.'))
      }
    } catch {
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    } finally {
      setBusy(false)
      reload()
    }
  }

  async function renameChannels() {
    setBusy(true)
    setError('')
    try {
      const response = await send('POST', `${URL}/channel-names`, {})
      if (response.status === 200) {
        const { renamed } = await response.json() as { renamed: number }
        showToast(tr(`${renamed} کانال تغییر نام یافت`, `${renamed} channels renamed`))
      } else {
        setError(tr('روی بعضی کانال‌ها اعمال نشد. دوباره امتحان کن.', 'Some channels were not renamed. Try again.'))
      }
    } catch {
      setError(tr('ارتباط با سرور برقرار نشد.', 'Could not reach the server.'))
    } finally {
      setBusy(false)
    }
  }

  const hosted = data.storage !== 'local'
  return (
    <section className="flex w-full max-w-xl flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">{tr('تنظیمات ویدیو', 'Video settings')}</h2>
      <p>
        {tr('محل نگهداری ویدیوها: ', 'Where new videos are kept: ')}
        <bdi dir="ltr">{data.storage}</bdi>
        {' · '}
        {tr(`عمر لینک پخش: ${data.linkMinutes} دقیقه`, `Play link lifetime: ${data.linkMinutes} min`)}
      </p>
      <label className="flex items-start gap-2 rounded-2xl border border-brand-moss/20 p-3">
        <input type="checkbox" className="mt-1" checked={data.ipLock} disabled={busy || !hosted}
          onChange={(event) => void change(event.target.checked)} />
        <span>
          <strong>{tr('قفل IP برای لینک ویدیو', 'Lock video links to the viewer’s IP')}</strong>
          <br />
          {tr(
            'روشن: لینک فقط برای همان IP که درخواست داده کار می‌کند و لینک لورفته به کار کسی نمی‌آید. ولی اگر IP بیننده وسط پخش عوض شود (موبایل، IPv4/IPv6)، ویدیو قطع می‌شود. خاموش (پیش‌فرض): لینک فقط با انقضا محافظت می‌شود.',
            'On: a link only plays for the IP that asked for it, so a leaked link is useless. But if the viewer’s IP changes mid-video (mobile, IPv4/IPv6) playback stops. Off (default): a link is protected by its expiry only.',
          )}
        </span>
      </label>
      <div className="rounded-2xl border border-brand-moss/20 p-3">
        <p>{tr('نام هر کانال آروان باید msi-نام‌کاربری صاحبش باشد. با هر آپلود خودکار درست می‌شود؛ این دکمه کانال‌های قدیمی را یک‌جا اصلاح می‌کند.',
          'Each Arvan channel should be named msi-username of its owner. Every upload fixes it; this button fixes old channels at once.')}</p>
        <button type="button" className={BUTTON + ' mt-2'} disabled={busy || !hosted} onClick={() => void renameChannels()}>
          {tr('اصلاح نام کانال‌ها', 'Fix channel names')}
        </button>
      </div>
      {!hosted && (
        <p>{tr('این گزینه فقط وقتی ویدیوها روی آروان‌اند اثر دارد (MSI_VIDEO_STORAGE).', 'This only matters when videos are on Arvan (MSI_VIDEO_STORAGE).')}</p>
      )}
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      <Link className="link" to="/admin">{tr('بازگشت به پنل مدیریت', 'Back to admin panel')}</Link>
    </section>
  )
}
