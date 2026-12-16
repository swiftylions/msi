import { type ReactNode, createContext, Fragment, useContext, useEffect, useState } from 'react'

export type Lang = 'fa' | 'en'

const KEY = 'msi-lang'

function stored(): Lang {
  try {
    return localStorage.getItem(KEY) === 'en' ? 'en' : 'fa'
  } catch {
    return 'fa'
  }
}

/** The current language, as the page itself says it: usable anywhere, also outside components. */
export const currentLang = (): Lang =>
  typeof document !== 'undefined' && document.documentElement.lang === 'en' ? 'en' : 'fa'

/** Text in the language on screen: tr('فارسی', 'English'). */
export const tr = (fa: string, en: string) => (currentLang() === 'en' ? en : fa)

/** Locale for dates and numbers. */
export const locale = () => (currentLang() === 'en' ? 'en-GB' : 'fa-IR')

function apply(lang: Lang) {
  document.documentElement.lang = lang
  document.documentElement.dir = lang === 'en' ? 'ltr' : 'rtl'
}

const Context = createContext<{ lang: Lang; setLang: (lang: Lang) => void }>({ lang: 'fa', setLang: () => {} })

export const useLang = () => useContext(Context)

/** Switching remounts the screen below, so every text is drawn again in the new language. */
export function LangProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>(stored)
  apply(lang)
  useEffect(() => apply(lang), [lang])
  function setLang(next: Lang) {
    try {
      localStorage.setItem(KEY, next)
    } catch {
      // The choice then lasts until the page is closed.
    }
    apply(next)
    setLangState(next)
  }
  return (
    <Context.Provider value={{ lang, setLang }}>
      <Fragment key={lang}>{children}</Fragment>
    </Context.Provider>
  )
}
