import { type ReactNode, useEffect, useState } from 'react'
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome'
import {
  faBars, faChalkboardUser, faGear, faGraduationCap, faHouse, faListUl, faRightToBracket, faTrash, faUser,
  faUserCircle, faWallet, type IconDefinition,
} from '@fortawesome/free-solid-svg-icons'
import { Link, NavLink, useLocation } from 'react-router'
import { fetchMe, type Me } from '../features/auth/api'
import { tr } from './i18n'
import { ModeBanner } from './ModeBanner'
import { LangToggle, ThemeToggle } from './theme'

type Item = { to: string; label: string; icon: IconDefinition; end?: boolean }
type Section = { title?: string; items: Item[] }

/** The menu for this visitor. The server still decides what each page lets them do. */
function sections(me: Me | null | undefined): Section[] {
  const all: Section[] = [{ items: [{ to: '/', label: tr('دوره‌ها', 'Courses'), icon: faHouse, end: true }] }]
  if (me) {
    all.push(
      {
        title: tr('یادگیری', 'Learning'),
        items: [
          { to: '/account/courses/purchased', label: tr('دوره‌های خریداری‌شده', 'Purchased courses'), icon: faGraduationCap },
          { to: '/account/playlists', label: tr('پلی‌لیست‌های من', 'My playlists'), icon: faListUl },
        ],
      },
      {
        title: tr('تدریس', 'Teaching'),
        items: [
          { to: '/account/courses/uploaded', label: tr('دوره‌های من', 'My courses'), icon: faChalkboardUser },
          { to: '/account/courses/trash', label: tr('سطل زباله', 'Trash'), icon: faTrash },
        ],
      },
      { title: tr('مالی', 'Money'), items: [{ to: '/account/wallet', label: tr('کیف پول', 'Wallet'), icon: faWallet }] },
    )
    if (me.role === 'ADMIN' || me.role === 'OWNER') {
      all.push({ title: tr('مدیریت', 'Administration'), items: [{ to: '/admin', label: tr('پنل مدیریت', 'Admin panel'), icon: faGear }] })
    }
    all.push({
      title: tr('حساب', 'Account'),
      items: [
        { to: '/account', label: tr('حساب من', 'My account'), icon: faUserCircle, end: true },
        { to: '/account/profile', label: tr('پروفایل', 'Profile'), icon: faUser },
      ],
    })
  } else {
    all.push({ items: [{ to: '/account', label: tr('ورود / ثبت‌نام', 'Sign in / Register'), icon: faRightToBracket }] })
  }
  return all
}

const ITEM = 'flex items-center gap-3 rounded-full px-4 py-2 transition hover:bg-brand-moss/10'

/** Sidebar on wide screens; a drawer behind a menu button on phones. */
export function AppShell({ lang, setLang, children }: { lang: 'fa' | 'en'; setLang: (lang: 'fa' | 'en') => void; children: ReactNode }) {
  const location = useLocation()
  const [me, setMe] = useState<Me | null>()
  const [open, setOpen] = useState(false)

  // Ask again after each page change, so signing in or out shows in the menu at once.
  useEffect(() => {
    let current = true
    fetchMe().then((account) => { if (current) setMe(account) }).catch(() => { if (current) setMe(null) })
    return () => { current = false }
  }, [location.pathname])

  useEffect(() => setOpen(false), [location.pathname])

  const brand = tr('مدرسه موسیقی ایران', 'Iran Music School')
  return (
    <div className="min-h-screen lg:flex">
      <a href="#content" className="sr-only focus:not-sr-only">{tr('پرش به محتوا', 'Skip to content')}</a>

      <div className="sticky top-0 z-30 flex items-center justify-between border-b border-brand-moss/20 bg-paper p-3 lg:hidden">
        <button type="button" className="rounded-full border border-brand-moss/30 px-3 py-1 text-lg" aria-expanded={open}
          aria-controls="menu" onClick={() => setOpen(!open)}>
          <FontAwesomeIcon icon={faBars} /><span className="sr-only">{tr('منو', 'Menu')}</span>
        </button>
        <Link to="/" className="text-lg font-bold text-brand-moss">{brand}</Link>
        <ThemeToggle />
      </div>

      {open && <div className="fixed inset-0 z-30 bg-black/40 lg:hidden" onClick={() => setOpen(false)} aria-hidden />}

      <aside id="menu" key={lang}
        className={`${open ? 'fixed inset-y-0 start-0 z-40 flex shadow-xl' : 'hidden'} w-72 flex-col gap-4 overflow-y-auto border-e border-brand-moss/20 bg-paper p-4 lg:sticky lg:top-0 lg:flex lg:h-screen lg:shrink-0 lg:shadow-none`}>
        <Link to="/" className="hidden text-xl font-bold text-brand-moss lg:block">{brand}</Link>
        <nav aria-label={tr('اصلی', 'Main')} className="flex flex-1 flex-col gap-4">
          {sections(me).map((section, i) => (
            <div key={i} className="flex flex-col gap-1">
              {section.title && <h2 className="px-3 text-xs font-bold uppercase opacity-60">{section.title}</h2>}
              {section.items.map((item) => (
                <NavLink key={item.to} to={item.to} end={item.end}
                  className={({ isActive }) => `${ITEM} ${isActive ? 'bg-brand-moss/15 font-bold shadow-s' : ''}`}>
                  <FontAwesomeIcon icon={item.icon} className="w-4 opacity-70" fixedWidth />
                  {item.label}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>
        <div className="flex items-center gap-2 border-t border-brand-moss/20 pt-3">
          <span className="hidden lg:block"><ThemeToggle /></span>
          <LangToggle lang={lang} onChange={setLang} />
        </div>
      </aside>

      <div className="min-w-0 flex-1">
        <ModeBanner />
        <main id="content" className="flex flex-col items-center gap-4 p-4">{children}</main>
      </div>
    </div>
  )
}
