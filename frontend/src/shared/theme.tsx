import { useEffect, useState } from 'react'
import { tr } from './i18n'

export type Theme = 'light' | 'dark'

const KEY = 'msi-theme'

/** What the person chose, else what their device prefers. */
export function initialTheme(): Theme {
  try {
    const saved = localStorage.getItem(KEY)
    if (saved === 'light' || saved === 'dark') return saved
  } catch {
    // No storage: follow the device.
  }
  return typeof matchMedia === 'function' && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

export function applyTheme(theme: Theme) {
  document.documentElement.classList.toggle('dark', theme === 'dark')
}

export function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(initialTheme)
  useEffect(() => applyTheme(theme), [theme])
  const next = theme === 'dark' ? 'light' : 'dark'
  return (
    <button type="button" className="rounded-full border border-brand-moss/30 px-3 py-1.5 shadow-s transition hover:bg-brand-moss/10" aria-pressed={theme === 'dark'}
      title={tr('حالت تاریک', 'Dark mode')}
      onClick={() => {
        try {
          localStorage.setItem(KEY, next)
        } catch {
          // Lasts until the page is closed.
        }
        setTheme(next)
      }}>
      {theme === 'dark' ? '☀' : '☾'}
      <span className="sr-only">{tr('حالت تاریک', 'Dark mode')}</span>
    </button>
  )
}

export function LangToggle({ lang, onChange }: { lang: 'fa' | 'en'; onChange: (lang: 'fa' | 'en') => void }) {
  return (
    <button type="button" className="rounded-full border border-brand-moss/30 px-3 py-1.5 shadow-s transition hover:bg-brand-moss/10" lang={lang === 'fa' ? 'en' : 'fa'}
      onClick={() => onChange(lang === 'fa' ? 'en' : 'fa')}>
      {lang === 'fa' ? 'English' : 'فارسی'}
    </button>
  )
}
