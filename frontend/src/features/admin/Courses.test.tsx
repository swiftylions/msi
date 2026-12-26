// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { Courses } from './Courses'

vi.mock('../../shared/toast', () => ({ showToast: vi.fn() }))

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const rows = ['الف', 'ب'].map((title, i) => ({
  id: `c${i}`, ownerAccountId: 'o', details: { title }, createdAt: '2026-12-01T00:00:00Z', archived: false, ownedByCurrentAccount: false,
}))

function server(role: string) {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    if (init?.method) return { status: 204, ok: true } as Response
    const url = String(input)
    if (url.includes('/api/admin/courses')) return { status: 200, ok: true, json: async () => rows } as Response
    return { status: 200, ok: true, json: async () => ({ id: 'me', role }) } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

test('the site owner deletes the selected courses for good', async () => {
  const fetchMock = server('OWNER')
  vi.stubGlobal('confirm', vi.fn(() => true))
  render(<MemoryRouter><Courses /></MemoryRouter>)
  await screen.findByText('الف')
  await waitFor(() => expect(screen.getByLabelText('انتخاب الف')).toBeTruthy())
  fireEvent.click(screen.getByLabelText('انتخاب الف'))
  fireEvent.click(screen.getByLabelText('انتخاب ب'))
  fireEvent.click(screen.getByRole('button', { name: /حذف کامل انتخاب‌شده‌ها/ }))
  await waitFor(() => {
    expect(fetchMock).toHaveBeenCalledWith('/api/admin/courses/c0', expect.objectContaining({ method: 'DELETE' }))
    expect(fetchMock).toHaveBeenCalledWith('/api/admin/courses/c1', expect.objectContaining({ method: 'DELETE' }))
  })
})

test('an admin who is not the owner sees no delete button', async () => {
  server('ADMIN')
  render(<MemoryRouter><Courses /></MemoryRouter>)
  await screen.findByText('الف')
  expect(screen.queryByRole('button', { name: /حذف کامل/ })).toBeNull()
})
