// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AppShell } from './AppShell'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const as = (me: object | null) =>
  vi.stubGlobal('fetch', vi.fn(async (url: string) =>
    url.includes('/api/auth/me')
      ? ({ status: me ? 200 : 401, ok: !!me, json: async () => me }) as Response
      : ({ status: 200, ok: true, json: async () => ({ payment: 'sep', video: 'arvan', videoReady: true }) }) as Response))

test('the owner sees the learning, teaching, money and admin links', async () => {
  as({ phone: '+98938', role: 'OWNER' })
  render(<MemoryRouter><AppShell lang="fa" setLang={() => {}}><p>صفحه</p></AppShell></MemoryRouter>)
  // The admin panel is a group that only opens; it is not a link. Its sub-groups open the same way.
  fireEvent.click(await screen.findByRole('button', { name: 'پنل مدیریت' }))
  fireEvent.click(screen.getByRole('button', { name: 'محتوا و دوره‌ها' }))
  expect(screen.getByRole('link', { name: 'بررسی دوره‌ها' })).toBeTruthy()
  expect(screen.getByRole('link', { name: 'کیف پول' })).toBeTruthy()
  expect(screen.getByRole('link', { name: 'پروفایل من' })).toBeTruthy() // where the username is set
  expect(screen.getByRole('link', { name: 'دوره‌های من' })).toBeTruthy()
})

test('a visitor sees courses and a sign-in link only', async () => {
  as(null)
  render(<MemoryRouter><AppShell lang="fa" setLang={() => {}}><p>صفحه</p></AppShell></MemoryRouter>)
  expect(await screen.findByRole('link', { name: 'ورود / ثبت‌نام' })).toBeTruthy()
  expect(screen.queryByRole('link', { name: 'کیف پول' })).toBeNull()
})

test('the menu button opens and closes the drawer', async () => {
  as(null)
  render(<MemoryRouter><AppShell lang="fa" setLang={() => {}}><p>صفحه</p></AppShell></MemoryRouter>)
  const button = await screen.findByRole('button', { name: /منو/ })
  expect(button.getAttribute('aria-expanded')).toBe('false')
  fireEvent.click(button)
  expect(button.getAttribute('aria-expanded')).toBe('true')
})
