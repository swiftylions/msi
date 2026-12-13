import { useState } from 'react'
import { Link } from 'react-router'
import { send } from '../../shared/api'
import { LoadState } from '../../shared/LoadState'
import { BUTTON } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'

type UserRow = {
  id: string
  phone: string
  accountType: string
  staffRole: string | null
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

  async function softDelete(user: UserRow) {
    if (!window.confirm(`حساب ${user.phone} به‌صورت نرم حذف شود؟`)) return
    setBusyId(user.id)
    setError('')
    try {
      const response = await send('DELETE', `/api/admin/users/${user.id}`)
      if (response.status === 204) reload()
      else if (response.status === 403) setError('اجازه حذف این حساب را ندارید.')
      else if (response.status === 409) setError('نمی‌توانید حساب جاری خودتان را حذف کنید.')
      else setError('حذف حساب انجام نشد.')
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
    } finally {
      setBusyId(undefined)
    }
  }

  if (!data) return <LoadState status={status} />

  return (
    <section className="w-full max-w-5xl space-y-4 text-right">
      <h2 className="text-xl font-bold">مدیریت کاربران</h2>
      {error && <p role="alert" className="text-brand-red">{error}</p>}
      {data.length === 0 ? <p>کاربری برای نمایش وجود ندارد.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-right">
                <th className="p-2">شماره تلفن</th>
                <th className="p-2">نوع حساب</th>
                <th className="p-2">نقش</th>
                <th className="p-2">تاریخ ثبت‌نام</th>
                <th className="p-2">عملیات</th>
              </tr>
            </thead>
            <tbody>
              {data.map((user) => (
                <tr key={user.id} className="border-b border-brand-moss/15">
                  <td className="p-2"><bdi dir="ltr">{user.phone}</bdi></td>
                  <td className="p-2">{user.accountType}</td>
                  <td className="p-2">{ROLE_LABEL[user.staffRole ?? 'USER'] ?? user.staffRole}</td>
                  <td className="p-2"><bdi dir="ltr">{new Date(user.createdAt).toLocaleDateString('fa-IR')}</bdi></td>
                  <td className="p-2">
                    <button type="button" className={BUTTON}
                      disabled={busyId === user.id || user.staffRole === 'OWNER'}
                      onClick={() => softDelete(user)}>حذف نرم</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Link className="underline" to="/account">بازگشت به حساب</Link>
    </section>
  )
}
