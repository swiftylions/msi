// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test } from 'vitest'
import { LangProvider, tr } from './i18n'
import { LangToggle, ThemeToggle } from './theme'
import { useLang } from './i18n'

beforeEach(() => {
  localStorage.clear()
  document.documentElement.lang = 'fa'
  document.documentElement.dir = 'rtl'
  document.documentElement.classList.remove('dark')
})
afterEach(cleanup)

function Probe() {
  const { lang, setLang } = useLang()
  return (
    <>
      <p>{tr('سلام', 'Hello')}</p>
      <LangToggle lang={lang} onChange={setLang} />
    </>
  )
}

test('switching to English changes the text, the direction and is remembered', () => {
  render(<LangProvider><Probe /></LangProvider>)
  expect(screen.getByText('سلام')).toBeDefined()
  fireEvent.click(screen.getByRole('button', { name: 'English' }))
  expect(screen.getByText('Hello')).toBeDefined()
  expect(document.documentElement.dir).toBe('ltr')
  expect(document.documentElement.lang).toBe('en')
  expect(localStorage.getItem('msi-lang')).toBe('en')
})

test('the dark mode button toggles the page class and is remembered', () => {
  render(<ThemeToggle />)
  fireEvent.click(screen.getByRole('button'))
  expect(document.documentElement.classList.contains('dark')).toBe(true)
  expect(localStorage.getItem('msi-theme')).toBe('dark')
  fireEvent.click(screen.getByRole('button'))
  expect(document.documentElement.classList.contains('dark')).toBe(false)
})
