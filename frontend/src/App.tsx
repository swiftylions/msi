import { lazy, Suspense } from 'react'
import { BrowserRouter, Link, Navigate, Route, Routes, useParams } from 'react-router'
import { Catalog } from './features/catalog/Catalog'
import { CoursePage, LegacyCoursePage } from './features/catalog/CoursePage'
import { PublicProfile } from './features/profile/PublicProfile'
import { tr, useLang } from './shared/i18n'
import { PageErrors, ScrollToTop } from './shared/RouteEffects'
import { LangToggle, ThemeToggle } from './shared/theme'
import { AppShell } from './shared/AppShell'
import { ToastHost } from './shared/ToastHost'
import { InstallPrompt } from './shared/InstallPrompt'

// Visitors do not download the signed-in pages.
const AccountHome = lazy(() => import('./features/auth/AccountHome'))
const ProfileForm = lazy(() => import('./features/profile/ProfileForm').then((m) => ({ default: m.ProfileForm })))
const MyCourses = lazy(() => import('./features/courses/MyCourses').then((m) => ({ default: m.MyCourses })))
const CourseEditor = lazy(() => import('./features/courses/CourseEditor').then((m) => ({ default: m.CourseEditor })))
const StaffCourseEditor = lazy(() => import('./features/courses/CourseEditor').then((m) => ({ default: m.StaffCourseEditor })))
const Accounting = lazy(() => import('./features/pricing/Accounting').then((m) => ({ default: m.Accounting })))
const ReviewQueue = lazy(() => import('./features/review/ReviewQueue').then((m) => ({ default: m.ReviewQueue })))
const AdminCourses = lazy(() => import('./features/admin/Courses').then((m) => ({ default: m.Courses })))
const AdminUsers = lazy(() => import('./features/admin/Users').then((m) => ({ default: m.Users })))
const MyPlaylists = lazy(() => import('./features/playlists/MyPlaylists').then((m) => ({ default: m.MyPlaylists })))
const MyPlaylist = lazy(() => import('./features/playlists/PlaylistPage').then((m) => ({ default: m.MyPlaylist })))
const SharedPlaylist = lazy(() => import('./features/playlists/PlaylistPage').then((m) => ({ default: m.SharedPlaylist })))
const Purchased = lazy(() => import('./features/learn/Purchased').then((m) => ({ default: m.Purchased })))
const Invitations = lazy(() => import('./features/collaboration/Invitations').then((m) => ({ default: m.Invitations })))
const AdminReports = lazy(() => import('./features/admin/Reports').then((m) => ({ default: m.AdminReports })))
const AdminRatings = lazy(() => import('./features/admin/Ratings').then((m) => ({ default: m.AdminRatings })))
const Notifications = lazy(() => import('./features/notifications/Notifications').then((m) => ({ default: m.Notifications })))
const AdminCategories = lazy(() => import('./features/admin/Categories').then((m) => ({ default: m.AdminCategories })))
const Access = lazy(() => import('./features/admin/Access').then((m) => ({ default: m.Access })))
const OrderPage = lazy(() => import('./features/checkout/OrderPage').then((m) => ({ default: m.OrderPage })))
const WalletPage = lazy(() => import('./features/wallet/WalletPage').then((m) => ({ default: m.WalletPage })))
const FinanceReports = lazy(() => import('./features/finance/FinanceReports').then((m) => ({ default: m.FinanceReports })))
const FinanceDesk = lazy(() => import('./features/wallet/FinanceDesk').then((m) => ({ default: m.FinanceDesk })))
const AdminHome = lazy(() => import('./features/admin/AdminHome').then((m) => ({ default: m.AdminHome })))
const SmsText = lazy(() => import('./features/admin/SmsText').then((m) => ({ default: m.SmsText })))
const VideoSettings = lazy(() => import('./features/admin/VideoSettings').then((m) => ({ default: m.VideoSettings })))
const Suspensions = lazy(() => import('./features/admin/Suspensions').then((m) => ({ default: m.Suspensions })))
const PersonalTrash = lazy(() => import('./features/courses/PersonalTrash').then((m) => ({ default: m.PersonalTrash })))

/** The old watch page is gone: the course page plays the course. Old bookmarks land there. */
function OldLearnLink() {
  const { id = '' } = useParams()
  return <Navigate to={`/courses/${id}`} replace />
}

export function App() {
  const { lang, setLang } = useLang()
  return (
    <BrowserRouter>
      <ScrollToTop />
      <ToastHost />
      <InstallPrompt />
      <AppShell lang={lang} setLang={setLang}>
        <PageErrors><Suspense fallback={<p>…</p>}>
          <Routes>
            <Route path="/" element={<Catalog />} />
            <Route path="/courses/:id" element={<LegacyCoursePage />} />
            <Route path="/:username/courses/:number" element={<CoursePage />} />
            <Route path="/account" element={<AccountHome />} />
            <Route path="/account/notifications" element={<Notifications />} />
            <Route path="/account/profile" element={<ProfileForm />} />
            <Route path="/account/courses/uploaded" element={<MyCourses />} />
            <Route path="/account/collaborations" element={<Invitations />} />
            <Route path="/account/playlists" element={<MyPlaylists />} />
            <Route path="/account/playlists/:id" element={<MyPlaylist />} />
            <Route path="/playlists/:id" element={<SharedPlaylist />} />
            <Route path="/learn/:id" element={<OldLearnLink />} />
            <Route path="/account/courses/purchased" element={<Purchased />} />
            <Route path="/admin" element={<AdminHome />} />
            <Route path="/admin/access" element={<Access />} />
            <Route path="/admin/ratings" element={<AdminRatings />} />
            <Route path="/admin/reports" element={<AdminReports />} />
            <Route path="/account/courses/trash" element={<PersonalTrash />} />
            <Route path="/account/courses/uploaded/:id" element={<CourseEditor />} />
            <Route path="/admin/reviews" element={<ReviewQueue />} />
            <Route path="/admin/courses" element={<AdminCourses />} />
            <Route path="/admin/courses/:id/edit" element={<StaffCourseEditor />} />
            <Route path="/admin/users" element={<AdminUsers />} />
            <Route path="/admin/suspensions" element={<Suspensions />} />
            <Route path="/admin/accounting" element={<Accounting />} />
            <Route path="/checkout/orders/:id" element={<OrderPage />} />
            <Route path="/account/wallet" element={<WalletPage />} />
            <Route path="/admin/finance" element={<FinanceDesk />} />
            <Route path="/admin/finance/reports" element={<FinanceReports />} />
            <Route path="/admin/sms" element={<SmsText />} />
            <Route path="/admin/video" element={<VideoSettings />} />
            <Route path="/admin/categories" element={<AdminCategories />} />
            <Route path="/:username" element={<PublicProfile />} />
            <Route path="*" element={<NotFound />} />
          </Routes>
        </Suspense></PageErrors>
      </AppShell>
    </BrowserRouter>
  )
}

function NotFound() {
  return <p>{tr('چنین صفحه‌ای پیدا نشد.', 'Page not found.')} <Link className="link" to="/">{tr('صفحه‌ی اصلی', 'Home')}</Link></p>
}
