import { useEffect } from 'react'

const SITE = 'مدرسه موسیقی ایران'

export function useTitle(page?: string) {
  useEffect(() => {
    document.title = page ? `${page} | ${SITE}` : SITE
  }, [page])
}
