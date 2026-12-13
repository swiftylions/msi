// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { PersonalTrash } from './PersonalTrash'
import { ToastHost } from '../../shared/ToastHost'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const item = {
  courseId: 'course-1',
  courseTitle: 'دوره‌ی منتشرشده‌ی من',
  deletedAt: '2026-12-01T10:00:00Z',
  purgeAt: '2026-12-31T10:00:00Z',
  daysRemaining: 18,
  message: 'این دوره به درخواست شما به سطل زباله منتقل شده است.',
  ownerEditAllowedAfterRestore: true,
}

function setup() {
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  let inTrash = true
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input)
    if (url === '/api/my-courses/trash' && (!init?.method || init.method === 'GET')) {
      return { status: 200, ok: true, json: async () => inTrash ? [item] : [] } as Response
    }
    if (url.endsWith('/restore') && init?.method === 'POST') {
      inTrash = false
      return { status: 204, ok: true } as Response
    }
    if (url === '/api/my-courses/trash/course-1' && init?.method === 'DELETE') {
      inTrash = false
      return { status: 204, ok: true } as Response
    }
    return { status: 404, ok: false, json: async () => ({}) } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  render(
    <MemoryRouter>
      <PersonalTrash />
      <ToastHost />
    </MemoryRouter>,
  )
  return fetchMock
}

test('owner permanently deletes a course from the personal trash and receives a toast', async () => {
  const fetchMock = setup()
  vi.spyOn(window, 'confirm').mockReturnValue(true)

  fireEvent.click(await screen.findByRole('button', { name: 'حذف دائمی' }))

  expect((await screen.findByRole('status')).textContent).toContain('به طور کامل حذف شد')
  expect(fetchMock).toHaveBeenCalledWith('/api/my-courses/trash/course-1', expect.objectContaining({
    method: 'DELETE',
  }))
})

test('owner restores a course from the personal trash and receives a toast', async () => {
  const fetchMock = setup()

  fireEvent.click(await screen.findByRole('button', { name: 'بازیابی' }))

  expect((await screen.findByRole('status')).textContent).toContain('دوره بازیابی شد')
  expect(fetchMock).toHaveBeenCalledWith('/api/my-courses/trash/course-1/restore', expect.objectContaining({
    method: 'POST',
  }))
})
