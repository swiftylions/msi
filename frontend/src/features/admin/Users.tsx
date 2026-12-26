import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { fetchMe } from '../auth/api'

type UserRow = {
  id: string
  username: string | null
  displayName: string | null
  phone: string
  accountType: string
  staffRole: string | null
  status: 'ACTIVE' | 'SUSPENDED'
  createdAt: string
}

const ROLE_LABEL: Record<string, string> = {
  OWNER: 'مالک',
  ADMIN: 'ادمین',
  SUPPORT: 'پشتیبانی',
  ACCOUNTANT: 'حسابدار',
  USER: 'کاربر',
}

export function Users() {
  const { data, status, reload } = useLoad<UserRow[]>('/api/admin/users')
  const [busyId, setBusyId] = useState<string>()
  const [error, setError] = useState('')
  const [isOwner, setIsOwner] = useState(false)

  useEffect(() => {
    let current = true
    fetchMe().then((me) => { if (current) setIsOwner(me?.role === 'OWNER') }).catch(() => undefined)
    return () => { current = false }
  }, [])

  async function changeRole(user: UserRow, role: string) {
    setBusyId(user.id)
    setError('')
    try {
      const response = await send('PUT', `/api/admin/users/${user.id}/role`, { role: role === 'USER' ? null : role })
      if (response.status === 204) reload()
      else if (response.status === 403 || response.status === 409) setError('تغییر نقش این حساب مجاز نیست.')
      else setError('انجام نشد. صفحه را دوباره بارگذاری کنید.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  async function change(user: UserRow) {
    const suspended = user.status === 'SUSPENDED'
    let body: object | undefined
    if (suspended) {
      if (!window.confirm(`تعلیق حساب ${user.phone} برداشته شود؟`)) return
    } else {
      const reason = window.prompt(`دلیل تعلیق حساب ${user.phone}:`)?.trim()
      if (!reason) return
      body = { reason: reason.slice(0, 1000) }
    }
    setBusyId(user.id)
    setError('')
    try {
      const response = await send('POST', `/api/admin/users/${user.id}/${suspended ? 'reactivate' : 'suspend'}`, body)
      if (response.status === 204) reload()
      else if (response.status === 403) setError('اجازه‌ی تغییر این حساب را ندارید.')
      else setError('انجام نشد. صفحه را دوباره بارگذاری کنید.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-start">
      <h2 className="text-xl font-bold">مدیریت کاربران</h2>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.length === 0 ? <p>کاربری برای نمایش وجود ندارد.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-start">
                <th className="p-2">نام</th>
                <th className="p-2">نام کاربری</th>
                <th className="p-2">شناسه</th>
                <th className="p-2">شماره تلفن</th>
                <th className="p-2">نوع حساب</th>
                <th className="p-2">نقش</th>
                <th className="p-2">تاریخ ثبت‌نام</th>
                <th className="p-2">وضعیت</th>
                <th className="p-2">عملیات</th>
              </tr>
            </thead>
            <tbody>
              {data.map((user) => (
                <tr key={user.id} className="border-b border-brand-moss/15">
                  <td className="p-2">{user.displayName ?? '—'}</td>
                  <td className="p-2"><bdi dir="ltr">{user.username ?? '—'}</bdi></td>
                  <td className="p-2"><bdi className="select-all text-xs" dir="ltr">{user.id}</bdi></td>
                  <td className="p-2"><bdi dir="ltr">{user.phone}</bdi></td>
                  <td className="p-2">{user.accountType}</td>
                  <td className="p-2">
                    {isOwner && user.staffRole !== 'OWNER' ? (
                      <select aria-label={`نقش ${user.username ?? user.phone}`} className="rounded border p-1"
                        value={user.staffRole ?? 'USER'} disabled={busyId === user.id}
                        onChange={(e) => changeRole(user, e.target.value)}>
                        {['USER', 'ADMIN', 'SUPPORT', 'ACCOUNTANT'].map((r) => (
                          <option key={r} value={r}>{ROLE_LABEL[r]}</option>
                        ))}
                      </select>
                    ) : (ROLE_LABEL[user.staffRole ?? 'USER'] ?? user.staffRole)}
                  </td>
                  <td className="p-2"><bdi dir="ltr">{new Date(user.createdAt).toLocaleDateString('fa-IR')}</bdi></td>
                  <td className="p-2">{user.status === 'SUSPENDED' ? 'معلق' : 'فعال'}</td>
                  <td className="p-2">
                    <button type="button" className={BUTTON}
                      disabled={busyId === user.id || user.staffRole === 'OWNER'}
                      onClick={() => change(user)}>{user.status === 'SUSPENDED' ? 'رفع تعلیق' : 'تعلیق'}</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Link className="link" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}
