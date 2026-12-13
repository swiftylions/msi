// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { CoursePage } from './CoursePage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const course = {
  id: 'course-1',
  details: { title: 'دوره آزمایشی', topics: [], type: 'SHORT', level: 'BEGINNER', tier: null, description: '', outcomes: ['میکس یک آهنگ'], requirements: [], audience: [] },
  cover: null,
  chapters: [],
  publishedAt: null,
  instructor: null,
}

function server(role: string | null, isCourseOwner = false) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input)
    if (url === '/api/auth/me') {
      return {
        status: role ? 200 : 401,
        ok: role !== null,
        json: async () => ({ phone: '+989123456789', role }),
      } as Response
    }
    if (url === '/api/catalog/course-1') {
      return { status: 200, ok: true, json: async () => course } as Response
    }
    if (url === '/api/my-courses/course-1') {
      return { status: isCourseOwner ? 200 : 404, ok: isCourseOwner, json: async () => ({ id: 'course-1' }) } as Response
    }
    if (url === '/api/courses/course-1/archive' || url === '/api/admin/courses/course-1/suspend') {
      return { status: 204, ok: true } as Response
    }
    return { status: 404, ok: false, json: async () => ({}) } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderCourse() {
  return render(
    <MemoryRouter initialEntries={['/courses/course-1']}>
      <Routes>
        <Route path="/courses/:id" element={<CoursePage />} />
        <Route path="/" element={<p>فهرست دوره‌ها</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

test.each(['ADMIN', 'OWNER'])('%s can suspend someone else\'s course', async (role) => {
  server(role)
  renderCourse()
  expect(await screen.findByRole('button', { name: 'توقیف دوره' })).toBeDefined()
})

test.each(['USER', null])('%s cannot suspend', async (role) => {
  server(role)
  renderCourse()
  await screen.findByRole('heading', { name: 'دوره آزمایشی' })
  await waitFor(() => expect(screen.queryByRole('button', { name: 'توقیف دوره' })).toBeNull())
})

test.each(['USER', 'OWNER'])('%s archives their own published course', async (role) => {
  const fetchMock = server(role, true)
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  renderCourse()
  fireEvent.click(await screen.findByRole('button', { name: 'بایگانی دوره' }))
  await waitFor(() => {
    expect(fetchMock).toHaveBeenCalledWith('/api/courses/course-1/archive', expect.objectContaining({ method: 'POST' }))
  })
  expect(screen.queryByRole('button', { name: 'توقیف دوره' })).toBeNull()
})

test('suspending needs an internal report and a message to the owner', async () => {
  const fetchMock = server('ADMIN', false)
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  renderCourse()
  fireEvent.click(await screen.findByRole('button', { name: 'توقیف دوره' }))
  fireEvent.change(await screen.findByLabelText('گزارش داخلی (فقط برای Staff)'), {
    target: { value: 'policy violation' },
  })
  fireEvent.change(screen.getByLabelText('پیام برای صاحب دوره'), { target: { value: 'please fix' } })
  fireEvent.click(screen.getByRole('button', { name: 'توقیف' }))
  await waitFor(() => {
    expect(fetchMock).toHaveBeenCalledWith('/api/admin/courses/course-1/suspend', expect.objectContaining({
      method: 'POST',
      body: JSON.stringify({ internalReport: 'policy violation', ownerMessage: 'please fix' }),
    }))
  })
  expect(await screen.findByText('فهرست دوره‌ها')).toBeDefined()
})
