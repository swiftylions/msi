import { useEffect, useState } from 'react'

type State = 'loading' | 'up' | 'down'

const VIEW: Record<State, { text: string; className: string }> = {
  loading: { text: 'در حال بررسی سرور…', className: 'bg-brand-sky/20' },
  up: { text: 'سرور و دیتابیس وصل‌اند', className: 'bg-brand-green/30' },
  down: { text: 'ارتباط با سرور برقرار نیست', className: 'bg-brand-red/15' },
}

export function HealthStatus() {
  const [state, setState] = useState<State>('loading')

  useEffect(() => {
    const controller = new AbortController()
    fetch('/actuator/health', { signal: controller.signal })
      .then(async (res) => {
        const body = await res.json()
        setState(res.ok && body.status === 'UP' ? 'up' : 'down')
      })
      .catch(() => {
        if (!controller.signal.aborted) setState('down')
      })
    return () => controller.abort()
  }, [])

  return (
    <p role="status" className={`rounded-full px-4 py-2 ${VIEW[state].className}`}>
      {VIEW[state].text}
    </p>
  )
}
