// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { HeartButton } from './HeartButton'
import { resetFavorites } from './useFavorites'

beforeEach(resetFavorites)
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

test('visitors see no heart', async () => {
  const fetchMock = vi.fn(async () => ({ status: 401, ok: false }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  render(<HeartButton courseId="c1" />)
  await waitFor(() => expect(fetchMock).toHaveBeenCalled())
  expect(screen.queryByRole('button')).toBeNull()
})

test('a signed-in reader hearts and un-hearts in place', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    if (String(input) === '/api/my-playlists/favorites/ids') return { status: 200, ok: true, json: async () => [] } as Response
    return { status: 204, ok: true, init } as unknown as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  render(<HeartButton courseId="c1" />)
  const heart = await screen.findByRole('button', { name: 'افزودن به علاقه‌مندی‌ها' })
  fireEvent.click(heart)
  await screen.findByRole('button', { name: 'برداشتن از علاقه‌مندی‌ها' })
  expect(fetchMock).toHaveBeenCalledWith('/api/my-playlists/favorites/courses/c1', expect.objectContaining({ method: 'PUT' }))
  fireEvent.click(screen.getByRole('button'))
  await screen.findByRole('button', { name: 'افزودن به علاقه‌مندی‌ها' })
})
