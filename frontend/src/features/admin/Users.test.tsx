// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { Users } from './Users'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const rows = [
  { id: 'u-1', username: 'sara', displayName: 'سارا', phone: '+989120000001', accountType: 'PERSON',
    staffRole: null, status: 'ACTIVE', createdAt: '2026-12-01T00:00:00Z' },
  { id: 'u-2', username: null, displayName: null, phone: '+989120000002', accountType: 'PERSON',
    staffRole: 'OWNER', status: 'ACTIVE', createdAt: '2026-12-01T00:00:00Z' },
]

function stub(role: string, calls: Array<[string, RequestInit | undefined]>) {
  vi.stubGlobal('fetch', vi.fn(async (url: RequestInfo | URL, init?: RequestInit) => {
    calls.push([String(url), init])
    if (init?.method === 'PUT') return { status: 204, ok: true } as Response
    if (String(url).includes('/api/auth/me')) {
      return { status: 200, ok: true, json: async () => ({ id: 'me', phone: '', role }) } as Response
    }
    return { status: 200, ok: true, json: async () => rows } as Response
  }))
}

test('shows id and name, and the owner changes a role', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const calls: Array<[string, RequestInit | undefined]> = []
  stub('OWNER', calls)
  render(<MemoryRouter><Users /></MemoryRouter>)
  expect(await screen.findByText('u-1')).toBeTruthy()
  expect(screen.getByText('سارا')).toBeTruthy()
  const select = await screen.findByLabelText('نقش sara')
  fireEvent.change(select, { target: { value: 'ACCOUNTANT' } })
  await waitFor(() => expect(calls.some(([, i]) => i?.method === 'PUT')).toBe(true))
  const [url, init] = calls.find(([, i]) => i?.method === 'PUT')!
  expect(url).toBe('/api/admin/users/u-1/role')
  expect(JSON.parse(String(init!.body))).toEqual({ role: 'ACCOUNTANT' })
  expect(screen.queryByLabelText('نقش +989120000002')).toBeNull()
})

test('an admin sees roles but cannot change them', async () => {
  stub('ADMIN', [])
  render(<MemoryRouter><Users /></MemoryRouter>)
  await screen.findByText('u-1')
  expect(screen.queryByLabelText('نقش sara')).toBeNull()
})
