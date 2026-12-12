import { AuthPanel } from './features/auth/AuthPanel'
import { HealthStatus } from './features/health/HealthStatus'

export function App() {
  return (
    <main className="flex min-h-screen flex-col items-center justify-center gap-4 p-4 text-center">
      <h1 className="text-3xl font-bold text-brand-moss">مدرسه موسیقی ایران</h1>
      <AuthPanel />
      <HealthStatus />
    </main>
  )
}
