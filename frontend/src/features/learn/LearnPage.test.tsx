// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { LearnPage } from './LearnPage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const course = {
  id: 'c1',
  title: 'دوره‌ی من',
  cover: null,
  percent: 0,
  resumeLessonId: 'l2',
  chapters: [{ title: 'فصل ۱', lessons: [
    { id: 'l1', title: 'اول', durationSeconds: 100, positionSeconds: 0, completed: false },
    { id: 'l2', title: 'دوم', durationSeconds: 100, positionSeconds: 40, completed: false },
  ] }],
}

test('resumes where the student left off and saves completion', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (_url: string, init?: RequestInit) =>
    init?.method === 'PUT' ? { status: 204, ok: true } : { status: 200, ok: true, json: async () => course })
  vi.stubGlobal('fetch', fetchMock)
  render(
    <MemoryRouter initialEntries={['/learn/c1']}>
      <Routes><Route path="/learn/:id" element={<LearnPage />} /></Routes>
    </MemoryRouter>,
  )
  const video = await screen.findByLabelText<HTMLVideoElement>('دوم')
  fireEvent.loadedMetadata(video)
  expect(video.currentTime).toBe(40)

  fireEvent.ended(video)
  await waitFor(() => expect(screen.getByText('۱ از ۲ درس تمام شده')).toBeDefined())
  expect(fetchMock).toHaveBeenCalledWith('/api/learn/c1/lessons/l2/progress', expect.objectContaining({ method: 'PUT' }))
})

test('opens the lesson chosen on the course page', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => ({ status: 200, ok: true, json: async () => course })))
  render(
    <MemoryRouter initialEntries={['/learn/c1?lesson=l1']}>
      <Routes><Route path="/learn/:id" element={<LearnPage />} /></Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByLabelText('اول')).toBeDefined()
})
