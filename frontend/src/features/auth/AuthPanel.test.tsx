// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { AuthPanel } from './AuthPanel'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

function server(statuses: Record<string, number>, bodies: Record<string, object> = {}) {
  let loggedIn = false
  const fetchMock = vi.fn(async (url: string, _init?: RequestInit) => {
    if (url === '/api/auth/me') {
      const status = loggedIn ? 200 : 401
      return { status, ok: loggedIn, json: async () => ({ phone: '+989123456789', role: 'USER' }) }
    }
    const status = statuses[url] ?? 500
    if (url === '/api/auth/login' && status === 204) loggedIn = true
    return { status, ok: status < 300, json: async () => bodies[url] ?? {} }
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

async function fillAndSubmit(button: string) {
  fireEvent.change(await screen.findByLabelText('شماره تلفن'), { target: { value: '09123456789' } })
  fireEvent.change(screen.getByLabelText('رمز عبور'), { target: { value: 'a-good-password' } })
  fireEvent.click(screen.getByRole('button', { name: button }))
}

test('registers, then logs in (no code needed when the server does not ask for one)', async () => {
  const fetchMock = server({ '/api/auth/register/code': 204, '/api/auth/register': 201, '/api/auth/login': 204 })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'حساب ندارم، ثبت‌نام' }))
  await fillAndSubmit('ارسال کد تأیید')
  expect(await screen.findByText('+989123456789')).toBeDefined()
  expect(fetchMock.mock.calls.map(([url]) => url)).toContain('/api/auth/register')
})

test('explains a wrong password', async () => {
  server({ '/api/auth/login': 401 })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  await fillAndSubmit('ورود')
  expect((await screen.findByRole('alert')).textContent).toBe('شماره تلفن یا رمز اشتباه است.')
})

test('asks for the SMS code, and registers with it as soon as the fifth digit is typed', async () => {
  const fetchMock = server({ '/api/auth/register/code': 200, '/api/auth/register': 201, '/api/auth/login': 204 },
    { '/api/auth/register/code': { retryAfterSeconds: 120 } })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'حساب ندارم، ثبت‌نام' }))
  await fillAndSubmit('ارسال کد تأیید')
  const first = await screen.findByLabelText('رقم کد 1')
  expect((screen.getByRole('button', { name: /ارسال دوباره/ }) as HTMLButtonElement).disabled).toBe(true)
  fireEvent.change(first, { target: { value: '12345' } })
  expect(await screen.findByText('+989123456789')).toBeDefined()
  const register = fetchMock.mock.calls.find(([url]) => url === '/api/auth/register')!
  expect(JSON.parse(String(register[1]!.body))).toMatchObject({ phone: '09123456789', code: '12345' })
})

test('says so when the code is wrong, and when too many codes were asked for', async () => {
  server({ '/api/auth/register/code': 200, '/api/auth/register': 422 }, { '/api/auth/register/code': { retryAfterSeconds: 120 } })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'حساب ندارم، ثبت‌نام' }))
  await fillAndSubmit('ارسال کد تأیید')
  fireEvent.change(await screen.findByLabelText('رقم کد 1'), { target: { value: '11111' } })
  expect((await screen.findByRole('alert')).textContent).toContain('کد اشتباه است')
  cleanup()
  server({ '/api/auth/register/code': 429 }, { '/api/auth/register/code': { reason: 'LIMIT', retryAfterSeconds: 7200 } })
  render(<AuthPanel />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'حساب ندارم، ثبت‌نام' }))
  await fillAndSubmit('ارسال کد تأیید')
  expect((await screen.findByRole('alert')).textContent).toContain('2 ساعت')
})
