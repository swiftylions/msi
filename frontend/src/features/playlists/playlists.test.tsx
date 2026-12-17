// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { MyPlaylists } from './MyPlaylists'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

test('the three built-in lists can be shown on the profile', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const mine = {
    builtIn: [
      { kind: 'FAVORITES', visibility: 'PRIVATE' },
      { kind: 'PURCHASED', visibility: 'PRIVATE' },
      { kind: 'UPLOADED', visibility: 'PUBLIC' },
    ],
    custom: [],
  }
  const favorites = { id: null, kind: 'FAVORITES', title: null, visibility: 'PRIVATE', courses: [] }
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) =>
    init?.method === 'PUT' ? { status: 204, ok: true }
      : { status: 200, ok: true, json: async () => (url === '/api/my-playlists/favorites' ? favorites : mine) })
  vi.stubGlobal('fetch', fetchMock)
  render(<MyPlaylists />, { wrapper: MemoryRouter })

  fireEvent.click(await screen.findByLabelText('عمومی بودن مورد علاقه‌ها'))
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/my-playlists/visibility/FAVORITES',
    expect.objectContaining({ method: 'PUT', body: '{"visibility":"PUBLIC"}' })))
})

test('a list shows what is inside it and each course can be taken out', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const mine = { builtIn: [{ kind: 'FAVORITES', visibility: 'PRIVATE' }], custom: [] }
  const course = { id: 'c1', details: { title: 'مبانی میکس', topics: [] }, chapters: [], priceRial: 0 }
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) =>
    init?.method === 'DELETE' ? { status: 204, ok: true }
      : { status: 200, ok: true, json: async () => (url === '/api/my-playlists/favorites'
        ? { id: null, kind: 'FAVORITES', title: null, visibility: 'PRIVATE', courses: [course] } : mine) })
  vi.stubGlobal('fetch', fetchMock)
  render(<MyPlaylists />, { wrapper: MemoryRouter })

  expect(await screen.findByText('مبانی میکس')).toBeDefined()
  fireEvent.click(screen.getByRole('button', { name: 'حذف از این پلی‌لیست' }))
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/my-playlists/favorites/courses/c1',
    expect.objectContaining({ method: 'DELETE' })))
})
