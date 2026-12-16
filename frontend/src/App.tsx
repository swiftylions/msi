import { lazy, Suspense } from 'react'
import { BrowserRouter, Link, Route, Routes } from 'react-router'
import { Catalog } from './features/catalog/Catalog'
import { CoursePage } from './features/catalog/CoursePage'
import { PublicProfile } from './features/profile/PublicProfile'
import { tr, useLang } from './shared/i18n'
import { PageErrors, ScrollToTop } from './shared/RouteEffects'
import { LangToggle, ThemeToggle } from './shared/theme'
import { ModeBanner } from './shared/ModeBanner'
import { ToastHost } from './shared/ToastHost'

// Visitors do not download the signed-in pages.
const AccountHome = lazy(() => import('./features/auth/AccountHome'))
const ProfileForm = lazy(() => import('./features/profile/ProfileForm').then((m) => ({ default: m.ProfileForm })))
const MyCourses = lazy(() => import('./features/courses/MyCourses').then((m) => ({ default: m.MyCourses })))
const CourseEditor = lazy(() => import('./features/courses/CourseEditor').then((m) => ({ default: m.CourseEditor })))
const Accounting = lazy(() => import('./features/pricing/Accounting').then((m) => ({ default: m.Accounting })))
const ReviewQueue = lazy(() => import('./features/review/ReviewQueue').then((m) => ({ default: m.ReviewQueue })))
const AdminCourses = lazy(() => import('./features/admin/Courses').then((m) => ({ default: m.Courses })))
const AdminUsers = lazy(() => import('./features/admin/Users').then((m) => ({ default: m.Users })))
const LearnPage = lazy(() => import('./features/learn/LearnPage').then((m) => ({ default: m.LearnPage })))
const MyPlaylists = lazy(() => import('./features/playlists/MyPlaylists').then((m) => ({ default: m.MyPlaylists })))
const MyPlaylist = lazy(() => import('./features/playlists/PlaylistPage').then((m) => ({ default: m.MyPlaylist })))
const SharedPlaylist = lazy(() => import('./features/playlists/PlaylistPage').then((m) => ({ default: m.SharedPlaylist })))
const Purchased = lazy(() => import('./features/learn/Purchased').then((m) => ({ default: m.Purchased })))
const Access = lazy(() => import('./features/admin/Access').then((m) => ({ default: m.Access })))
const MockBank = lazy(() => import('./features/checkout/MockBank').then((m) => ({ default: m.MockBank })))
const OrderPage = lazy(() => import('./features/checkout/OrderPage').then((m) => ({ default: m.OrderPage })))
const WalletPage = lazy(() => import('./features/wallet/WalletPage').then((m) => ({ default: m.WalletPage })))
const FinanceDesk = lazy(() => import('./features/wallet/FinanceDesk').then((m) => ({ default: m.FinanceDesk })))
const AdminHome = lazy(() => import('./features/admin/AdminHome').then((m) => ({ default: m.AdminHome })))
const VideoSettings = lazy(() => import('./features/admin/VideoSettings').then((m) => ({ default: m.VideoSettings })))
const Suspensions = lazy(() => import('./features/admin/Suspensions').then((m) => ({ default: m.Suspensions })))
const PersonalTrash = lazy(() => import('./features/courses/PersonalTrash').then((m) => ({ default: m.PersonalTrash })))

export function App() {
  const { lang, setLang } = useLang()
  return (
    <BrowserRouter>
      <ScrollToTop />
      <ToastHost />
      <a href="#content" className="sr-only focus:not-sr-only">{tr('پرش به محتوا', 'Skip to content')}</a>
      <ModeBanner />
      <header className="flex flex-wrap items-center justify-between gap-2 p-4">
        <h1 className="text-2xl font-bold text-brand-moss">
          <Link to="/">{tr('مدرسه موسیقی ایران', 'Iran Music School')}</Link>
        </h1>
        <nav aria-label={tr('اصلی', 'Main')} className="flex items-center gap-4">
          <Link className="underline" to="/">{tr('دوره‌ها', 'Courses')}</Link>
          <Link className="underline" to="/account">{tr('حساب من', 'My account')}</Link>
          <ThemeToggle />
          <LangToggle lang={lang} onChange={setLang} />
        </nav>
      </header>
      <main id="content" className="flex flex-col items-center gap-4 p-4">
        <PageErrors><Suspense fallback={<p>…</p>}>
          <Routes>
            <Route path="/" element={<Catalog />} />
            <Route path="/courses/:id" element={<CoursePage />} />
            <Route path="/account" element={<AccountHome />} />
            <Route path="/account/profile" element={<ProfileForm />} />
            <Route path="/account/courses/uploaded" element={<MyCourses />} />
            <Route path="/account/playlists" element={<MyPlaylists />} />
            <Route path="/account/playlists/:id" element={<MyPlaylist />} />
            <Route path="/playlists/:id" element={<SharedPlaylist />} />
            <Route path="/learn/:id" element={<LearnPage />} />
            <Route path="/account/courses/purchased" element={<Purchased />} />
            <Route path="/admin" element={<AdminHome />} />
            <Route path="/admin/access" element={<Access />} />
            <Route path="/account/courses/trash" element={<PersonalTrash />} />
            <Route path="/account/courses/uploaded/:id" element={<CourseEditor />} />
            <Route path="/admin/reviews" element={<ReviewQueue />} />
            <Route path="/admin/courses" element={<AdminCourses />} />
            <Route path="/admin/users" element={<AdminUsers />} />
            <Route path="/admin/suspensions" element={<Suspensions />} />
            <Route path="/admin/accounting" element={<Accounting />} />
            <Route path="/checkout/mock-bank" element={<MockBank />} />
            <Route path="/checkout/orders/:id" element={<OrderPage />} />
            <Route path="/account/wallet" element={<WalletPage />} />
            <Route path="/admin/finance" element={<FinanceDesk />} />
            <Route path="/admin/video" element={<VideoSettings />} />
            <Route path="/:username" element={<PublicProfile />} />
            <Route path="*" element={<NotFound />} />
          </Routes>
        </Suspense></PageErrors>
      </main>
    </BrowserRouter>
  )
}

function NotFound() {
  return <p>{tr('چنین صفحه‌ای پیدا نشد.', 'Page not found.')} <Link className="underline" to="/">{tr('صفحه‌ی اصلی', 'Home')}</Link></p>
}
