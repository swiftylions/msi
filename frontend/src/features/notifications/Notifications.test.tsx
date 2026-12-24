// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { Notifications } from './Notifications'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const item = { id: 'n1', kind: 'COURSE_APPROVED', courseId: 'c1', courseTitle: 'میکس', note: 'عالی', createdAt: '2026-12-01T00:00:00Z', read: false }

test('shows the sentence for the kind and marks one read when opened', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    if (String(input).startsWith('/api/notifications?')) {
      return { status: 200, ok: true, json: async () => ({ unread: 1, items: [item], hasMore: false }) } as Response
    }
    return { status: 204, ok: true } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter><Notifications /></MemoryRouter>)
  const link = await screen.findByText(/تأیید و منتشر شد/)
  expect(link.textContent).toContain('«میکس»')
  expect(screen.getByText('عالی')).toBeTruthy()
  fireEvent.click(link)
  expect(fetchMock).toHaveBeenCalledWith('/api/notifications/n1/read', expect.objectContaining({ method: 'PUT' }))
})
