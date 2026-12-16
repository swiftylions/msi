// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AdminHome } from './AdminHome'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const as = (role: string) =>
  vi.stubGlobal('fetch', vi.fn(async () => ({ status: 200, ok: true, json: async () => ({ phone: '+989', role }) }) as Response))

test('an admin sees content, users and accounting but not the owner-only pages', async () => {
  as('ADMIN')
  render(<MemoryRouter><AdminHome /></MemoryRouter>)
  expect(await screen.findByText('محتوا و دوره‌ها')).toBeTruthy()
  expect(screen.getByText('کاربران و دسترسی')).toBeTruthy()
  expect(screen.getByRole('link', { name: /^حسابداری/ })).toBeTruthy()
  expect(screen.queryByRole('link', { name: /امور مالی/ })).toBeNull()
  expect(screen.queryByText('تنظیمات سایت')).toBeNull()
})

test('the owner also sees finance and site settings', async () => {
  as('OWNER')
  render(<MemoryRouter><AdminHome /></MemoryRouter>)
  expect(await screen.findByRole('link', { name: /امور مالی/ })).toBeTruthy()
  expect(screen.getByRole('link', { name: /تنظیمات ویدیو/ })).toBeTruthy()
})

test('an ordinary user is refused', async () => {
  as('USER')
  render(<MemoryRouter><AdminHome /></MemoryRouter>)
  expect(await screen.findByText('دسترسی ندارید.')).toBeTruthy()
})
