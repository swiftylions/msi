import { type ReactNode, useEffect, useState } from 'react'
import {
  Bell, ChevronDown, GraduationCap, House, ListMusic, LogIn, LogOut, Menu, Presentation, ShieldCheck, User, UserRound, Wallet,
  type LucideIcon,
} from 'lucide-react'
import { Link, NavLink, useLocation, useNavigate } from 'react-router'
import { adminGroups } from '../features/admin/adminMenu'
import { AUTH_CHANGED, fetchMe, type Me, post } from '../features/auth/api'
import { UnreadBadge } from '../features/notifications/UnreadBadge'
import { tr } from './i18n'
import { ModeBanner } from './ModeBanner'
import { LangToggle, ThemeToggle } from './theme'

type Leaf = { to: string; label: string; icon?: LucideIcon; end?: boolean; unread?: boolean }
/** A group only opens and closes; it is never a link. Its children are links or further groups. */
type Group = { id: string; label: string; icon?: LucideIcon; children: (Leaf | Group)[] }
type Node = Leaf | Group

const isGroup = (node: Node): node is Group => 'children' in node

/** The menu for this visitor. The server still decides what each page lets them do. */
function menu(me: Me | null | undefined): Node[] {
  const nodes: Node[] = [{ to: '/', label: tr('دوره‌ها', 'Courses'), icon: House, end: true }]
  if (!me) return [...nodes, { to: '/account', label: tr('ورود / ثبت‌نام', 'Sign in / Register'), icon: LogIn }]
  nodes.push(
    {
      id: 'learning', label: tr('یادگیری', 'Learning'), icon: GraduationCap,
      children: [
        { to: '/account/courses/purchased', label: tr('دوره‌های خریداری‌شده', 'Purchased courses') },
        { to: '/account/playlists', label: tr('پلی‌لیست‌های من', 'My playlists') },
      ],
    },
    {
      id: 'teaching', label: tr('تدریس', 'Teaching'), icon: Presentation,
      children: [
        { to: '/account/courses/uploaded', label: tr('دوره‌های من', 'My courses') },
        { to: '/account/collaborations', label: tr('دعوت‌های همکاری', 'Collaboration invitations') },
        { to: '/account/courses/trash', label: tr('سطل زباله', 'Trash') },
      ],
    },
    { to: '/account/notifications', label: tr('اعلان‌ها', 'Notifications'), icon: Bell, unread: true },
    { to: '/account/wallet', label: tr('کیف پول', 'Wallet'), icon: Wallet },
  )
  if (me.role === 'ADMIN' || me.role === 'OWNER') {
    const owner = me.role === 'OWNER'
    nodes.push({
      id: 'admin', label: tr('پنل مدیریت', 'Admin panel'), icon: ShieldCheck,
      children: adminGroups()
        .map((g): Group => ({
          id: `admin:${g.title}`, label: g.title,
          children: g.entries.filter((e) => owner || !e.ownerOnly).map((e) => ({ to: e.to, label: e.label })),
        }))
        .filter((g) => g.children.length > 0),
    })
  }
  nodes.push(
    { to: '/account/profile', label: tr('پروفایل من', 'My profile'), icon: UserRound },
    { to: '/account', label: tr('حساب من', 'My account'), icon: User, end: true },
  )
  return nodes
}

const ROW = 'flex w-full items-center gap-3 rounded-full px-4 py-2 text-start transition hover:bg-brand-moss/15'
const ICON = { size: 18, strokeWidth: 1.75, 'aria-hidden': true } as const

const contains = (node: Node, path: string): boolean =>
  isGroup(node) ? node.children.some((c) => contains(c, path)) : path === node.to || path.startsWith(`${node.to}/`)

function Entry({ node, path, depth }: { node: Node; path: string; depth: number }) {
  const [open, setOpen] = useState(() => isGroup(node) && (contains(node, path) || (depth === 0 && node.id !== 'admin')))
  // Opening follows the page: arriving at a page inside a closed group opens it.
  useEffect(() => { if (isGroup(node) && contains(node, path)) setOpen(true) }, [path])  // eslint-disable-line react-hooks/exhaustive-deps
  const indent = depth > 0 ? { paddingInlineStart: `${0.75 + depth * 0.75}rem` } : undefined

  if (!isGroup(node)) {
    const Icon = node.icon
    return (
      <NavLink to={node.to} end={node.end} style={indent}
        className={({ isActive }) => `${ROW} ${isActive ? 'bg-brand-moss/25 font-bold shadow-s' : ''}`}>
        {Icon ? <Icon {...ICON} className="opacity-80" /> : depth === 0 ? null : <span className="w-[18px]" />}
        <span className="flex-1">{node.label}</span>
        {node.unread && <UnreadBadge path={path} />}
      </NavLink>
    )
  }
  const Icon = node.icon
  return (
    <div className="flex flex-col gap-1">
      <button type="button" aria-expanded={open} onClick={() => setOpen(!open)} style={indent} className={ROW}>
        {Icon ? <Icon {...ICON} className="opacity-80" /> : <span className="w-[18px]" />}
        <span className="flex-1 font-bold">{node.label}</span>
        <ChevronDown {...ICON} size={16} className={`transition-transform ${open ? 'rotate-180' : ''}`} />
      </button>
      {open && node.children.map((child, i) => <Entry key={isGroup(child) ? child.id : child.to + i} node={child} path={path} depth={depth + 1} />)}
    </div>
  )
}

/** Sidebar on wide screens; a drawer behind a menu button on phones. */
export function AppShell({ lang, setLang, children }: { lang: 'fa' | 'en'; setLang: (lang: 'fa' | 'en') => void; children: ReactNode }) {
  const location = useLocation()
  const navigate = useNavigate()
  const [me, setMe] = useState<Me | null>()
  const [open, setOpen] = useState(false)

  // Ask again after each page change and after signing in or out, so the menu is never out of date.
  const [authVersion, setAuthVersion] = useState(0)
  useEffect(() => {
    const changed = () => setAuthVersion((v) => v + 1)
    window.addEventListener(AUTH_CHANGED, changed)
    return () => window.removeEventListener(AUTH_CHANGED, changed)
  }, [])
  useEffect(() => {
    let current = true
    fetchMe().then((account) => { if (current) setMe(account) }).catch(() => { if (current) setMe(null) })
    return () => { current = false }
  }, [location.pathname, authVersion])

  useEffect(() => setOpen(false), [location.pathname])

  async function logout() {
    if ((await post('logout')) === 204) {
      navigate('/', { replace: true })
    }
  }

  const brand = tr('مدرسه موسیقی ایران', 'Iran Music School')
  return (
    <div className="min-h-screen lg:flex">
      <a href="#content" className="sr-only focus:not-sr-only">{tr('پرش به محتوا', 'Skip to content')}</a>

      <div className="sticky top-0 z-30 flex items-center justify-between border-b border-brand-moss/20 bg-paper p-3 lg:hidden">
        <button type="button" className="rounded-full border border-brand-moss/30 p-2" aria-expanded={open}
          aria-controls="menu" onClick={() => setOpen(!open)}>
          <Menu {...ICON} /><span className="sr-only">{tr('منو', 'Menu')}</span>
        </button>
        <Link to="/" className="text-lg font-bold text-brand-moss">{brand}</Link>
        <div className="flex items-center gap-2">
          {me && (
            <Link to="/account/notifications" className="flex items-center gap-1 rounded-full border border-brand-moss/30 p-2">
              <Bell {...ICON} /><span className="sr-only">{tr('اعلان‌ها', 'Notifications')}</span><UnreadBadge path={location.pathname} />
            </Link>
          )}
          <ThemeToggle />
        </div>
      </div>

      {open && <div className="fixed inset-0 z-30 bg-black/40 lg:hidden" onClick={() => setOpen(false)} aria-hidden />}

      <aside id="menu" key={lang}
        className={`${open ? 'fixed inset-y-0 start-0 z-40 flex shadow-xl' : 'hidden'} w-72 flex-col gap-4 overflow-y-auto border-e border-brand-moss/20 bg-paper p-4 lg:sticky lg:top-0 lg:flex lg:h-screen lg:shrink-0 lg:shadow-none`}>
        <Link to="/" className="hidden text-xl font-bold text-brand-moss lg:block">{brand}</Link>
        <nav aria-label={tr('اصلی', 'Main')} className="flex flex-1 flex-col gap-1">
          {menu(me).map((node, i) => <Entry key={isGroup(node) ? node.id : node.to + i} node={node} path={location.pathname} depth={0} />)}
        </nav>
        <div className="flex flex-col gap-3 border-t border-brand-moss/20 pt-3">
          {me && (
            <button type="button" className={ROW} onClick={logout}>
              <LogOut {...ICON} className="opacity-80" />
              <span className="flex-1">{tr('خروج', 'Sign out')}</span>
              <bdi dir="ltr" className="text-xs opacity-70">{me.phone}</bdi>
            </button>
          )}
          <div className="flex items-center gap-2">
            <span className="hidden lg:block"><ThemeToggle /></span>
            <LangToggle lang={lang} onChange={setLang} />
          </div>
        </div>
      </aside>

      <div className="min-w-0 flex-1">
        <ModeBanner />
        <main id="content" className="flex flex-col items-center gap-4 p-4">{children}</main>
      </div>
    </div>
  )
}
