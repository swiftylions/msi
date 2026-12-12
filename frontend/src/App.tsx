import { BrowserRouter, Route, Routes } from 'react-router'
import { AuthPanel } from './features/auth/AuthPanel'
import { CourseEditor } from './features/courses/CourseEditor'
import { MyCourses } from './features/courses/MyCourses'
import { HealthStatus } from './features/health/HealthStatus'
import { ProfileForm } from './features/profile/ProfileForm'
import { PublicProfile } from './features/profile/PublicProfile'
import { ReviewQueue } from './features/review/ReviewQueue'

export function App() {
  return (
    <BrowserRouter>
      <main className="flex min-h-screen flex-col items-center justify-center gap-4 p-4 text-center">
        <h1 className="text-3xl font-bold text-brand-moss">مدرسه موسیقی ایران</h1>
        <Routes>
          <Route path="/" element={<><AuthPanel /><HealthStatus /></>} />
          <Route path="/account/profile" element={<ProfileForm />} />
          <Route path="/account/courses/uploaded" element={<MyCourses />} />
          <Route path="/account/courses/uploaded/:id" element={<CourseEditor />} />
          <Route path="/admin/reviews" element={<ReviewQueue />} />
          <Route path="/:username" element={<PublicProfile />} />
          <Route path="*" element={<p>چنین صفحه‌ای پیدا نشد.</p>} />
        </Routes>
      </main>
    </BrowserRouter>
  )
}
