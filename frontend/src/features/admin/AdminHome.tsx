import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { tr } from '../../shared/i18n'
import { LoadState } from '../../shared/LoadState'
import { useTitle } from '../../shared/useTitle'
import { fetchMe, type Me } from '../auth/api'
import { adminGroups } from './adminMenu'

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
      {adminGroups()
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
