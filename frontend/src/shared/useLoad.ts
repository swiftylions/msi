import { useCallback, useEffect, useState } from 'react'

/** `url` is the request the data answers, which can lag behind the one asked for. */
export type Load<T> = { data?: T; status?: number; url?: string }

/** GET a JSON resource. `status` is the HTTP status, or 0 if the request failed. */
export function useLoad<T>(url: string): Load<T> & { reload: () => void } {
  const [load, setLoad] = useState<Load<T>>({})
  const [round, setRound] = useState(0)

  useEffect(() => {
    let current = true
    fetch(url)
      .then(async (res) => {
        const data = res.ok ? ((await res.json()) as T) : undefined
        if (current) setLoad({ data, status: res.status, url })
      })
      .catch(() => {
        if (current) setLoad({ status: 0, url })
      })
    return () => {
      current = false
    }
  }, [url, round])

  const reload = useCallback(() => setRound((r) => r + 1), [])
  return { ...load, reload }
}
