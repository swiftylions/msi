import { useState } from 'react'
import { send } from '../../shared/api'

/** Runs one change at a time and says if it failed. */
export function useAction(done: () => void) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function run(method: 'POST' | 'PUT' | 'DELETE', url: string, body?: object) {
    setBusy(true)
    setError('')
    try {
      const response = await send(method, url, body)
      if (!response.ok) {
        setError(response.status === 409 ? 'به سقف مجاز رسیده‌اید.' : 'انجام نشد. دوباره امتحان کنید.')
        return false
      }
      done()
      return true
    } catch {
      setError('ارتباط با سرور برقرار نشد.')
      return false
    } finally {
      setBusy(false)
    }
  }

  return { run, busy, error }
}
