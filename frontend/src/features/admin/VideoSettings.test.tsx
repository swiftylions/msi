// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { VideoSettings } from './VideoSettings'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

test('the IP lock checkbox sends the new value to the server', async () => {
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  const fetchMock = vi.fn(async (_url: RequestInfo | URL, init?: RequestInit) =>
    init?.method === 'PUT'
      ? ({ status: 204, ok: true }) as Response
      : ({ status: 200, ok: true, json: async () => ({ storage: 'arvan', ipLock: false, linkMinutes: 120 }) }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter><VideoSettings /></MemoryRouter>)

  const box = await screen.findByRole('checkbox')
  expect((box as HTMLInputElement).checked).toBe(false)
  fireEvent.click(box)

  await waitFor(() => expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PUT')).toBe(true))
  const [url, init] = fetchMock.mock.calls.find(([, i]) => i?.method === 'PUT')!
  expect(url).toBe('/api/admin/video-settings')
  expect(JSON.parse(String(init!.body))).toEqual({ ipLock: true })
})

test('with videos on our own disk the lock cannot be switched', async () => {
  vi.stubGlobal('fetch', vi.fn(async () =>
    ({ status: 200, ok: true, json: async () => ({ storage: 'local', ipLock: false, linkMinutes: 120 }) }) as Response))
  render(<MemoryRouter><VideoSettings /></MemoryRouter>)
  expect((await screen.findByRole('checkbox') as HTMLInputElement).disabled).toBe(true)
})
