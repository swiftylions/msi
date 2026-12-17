import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { useTitle } from '../../shared/useTitle'
import { fetchMe, type Me } from '../auth/api'

type Entry = { to: string; label: string; hint: string; ownerOnly?: boolean }

/** What each staff role may open. The server enforces the same rules; this only keeps the screen tidy. */
function groups(): { title: string; entries: Entry[] }[] {
  return [
    {
      title: tr('محتوا و دوره‌ها', 'Content and courses'),
      entries: [
        { to: '/admin/reviews', label: tr('بررسی دوره‌ها', 'Course reviews'), hint: tr('دوره‌های منتظر تأیید', 'Courses waiting for approval') },
        { to: '/admin/courses', label: tr('مدیریت دوره‌ها', 'Manage courses'), hint: tr('همه‌ی دوره‌ها؛ توقیف و بایگانی', 'All courses; suspend and archive') },
        { to: '/admin/suspensions', label: tr('دوره‌های توقیف‌شده', 'Suspended courses'), hint: tr('گزارش توقیف و حذف نهایی', 'Suspension reports and final removal') },
      ],
    },
    {
      title: tr('کاربران و دسترسی', 'Users and access'),
      entries: [
        { to: '/admin/users', label: tr('مدیریت کاربران', 'Manage users'), hint: tr('تعلیق و نقش کاربران', 'Suspend users, staff roles') },
        { to: '/admin/access', label: tr('دسترسی دوره‌ها', 'Course access'), hint: tr('دادن یا لغو دسترسی یک کاربر به یک دوره', 'Give or take away one user’s access to a course') },
      ],
    },
    {
      title: tr('حسابداری و مالی', 'Accounting and finance'),
      entries: [
        { to: '/admin/accounting', label: tr('حسابداری', 'Accounting'), hint: tr('کمیسیون و تعدیل قیمت (ثبت تغییر فقط مالک)', 'Commission and price adjustment (only the owner can change)') },
        { to: '/admin/finance', label: tr('امور مالی', 'Finance'), hint: tr('فروش‌ها، دفتر، بازپرداخت و برداشت‌ها', 'Sales, ledger, refunds and withdrawals'), ownerOnly: true },
      ],
    },
    {
      title: tr('تنظیمات سایت', 'Site settings'),
      entries: [
        { to: '/admin/video', label: tr('تنظیمات ویدیو', 'Video settings'), hint: tr('قفل IP لینک ویدیو', 'Video link IP lock'), ownerOnly: true },
      ],
    },
  ]
}

export function AdminHome() {
  useTitle(tr('پنل مدیریت', 'Admin panel'))
  const [me, setMe] = useState<Me | null>()

  useEffect(() => {
    let current = true
    fetchMe().then((account) => { if (current) setMe(account) }).catch(() => { if (current) setMe(null) })
    return () => { current = false }
  }, [])

  if (me === undefined) return <p>…</p>
  if (me === null) return <LoadState status={401} />
  const owner = me.role === 'OWNER'
  if (!owner && me.role !== 'ADMIN') return <LoadState status={403} />

  return (
    <section className="flex w-full max-w-3xl flex-col gap-6 text-start">
      <h2 className="text-xl font-bold">{tr('پنل مدیریت', 'Admin panel')}</h2>
      {groups()
        .map((g) => ({ ...g, entries: g.entries.filter((e) => owner || !e.ownerOnly) }))
        .filter((g) => g.entries.length > 0)
        .map((g) => (
          <div key={g.title} className="flex flex-col gap-2">
            <h3 className="font-bold">{g.title}</h3>
            <ul className="grid gap-2 sm:grid-cols-2">
              {g.entries.map((e) => (
                <li key={e.to}>
                  <Link to={e.to} className="flex h-full flex-col gap-1 rounded-2xl border border-brand-moss/20 p-4 shadow-s transition hover:-translate-y-0.5 hover:bg-brand-moss/10">
                    <span className="font-bold">
                      {e.label}
                      {e.ownerOnly && <span className="ms-2 rounded bg-brand-moss/10 px-1.5 text-xs font-normal">{tr('فقط مالک', 'Owner only')}</span>}
                    </span>
                    <span className="text-sm">{e.hint}</span>
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        ))}
      <Link className="link" to="/account">{tr('بازگشت به حساب', 'Back to account')}</Link>
    </section>
  )
}
