// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AuthPanel } from './AuthPanel'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

function server(statuses: Record<string, number>) {
  let loggedIn = false
  const fetchMock = vi.fn(async (url: string) => {
    if (url === '/api/auth/me') {
      const status = loggedIn ? 200 : 401
      return { status, ok: loggedIn, json: async () => ({ phone: '+989123456789', role: 'USER' }) }
    }
    const status = statuses[url] ?? 500
    if (url === '/api/auth/login' && status === 204) loggedIn = true
    return { status, ok: status < 300 }
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

async function fillAndSubmit(button: string) {
  fireEvent.change(await screen.findByLabelText('شماره تلفن'), { target: { value: '09123456789' } })
  fireEvent.change(screen.getByLabelText('رمز عبور'), { target: { value: 'a-good-password' } })
  fireEvent.click(screen.getByRole('button', { name: button }))
}

test('registers, then logs in', async () => {
  const fetchMock = server({ '/api/auth/register': 201, '/api/auth/login': 204 })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'حساب ندارم، ثبت‌نام' }))
  await fillAndSubmit('ثبت‌نام')
  expect(await screen.findByText('+989123456789')).toBeDefined()
  expect(fetchMock.mock.calls.map(([url]) => url)).toContain('/api/auth/register')
})

test('explains a wrong password', async () => {
  server({ '/api/auth/login': 401 })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  await fillAndSubmit('ورود')
  expect((await screen.findByRole('alert')).textContent).toBe('شماره تلفن یا رمز اشتباه است.')
})
