import { useTitle } from '../../shared/useTitle'
import { HealthStatus } from '../health/HealthStatus'
import { AuthPanel } from './AuthPanel'

export default function AccountHome() {
  useTitle('حساب من')
  return (
    <>
      <AuthPanel />
      <HealthStatus />
    </>
  )
}
