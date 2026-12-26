// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { Ratings } from './Ratings'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const item = { id: 'r1', rating: 5, comment: 'عالی بود', username: 'a', displayName: 'علی', createdAt: '2026-12-01T00:00:00Z',
  likes: 2, dislikes: 0, own: false, myVote: null }

function server() {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    const url = String(input)
    if (url.startsWith('/api/catalog/c1/ratings')) {
      return { status: 200, ok: true, json: async () => ({ average: 5, count: 1, items: [item], hasMore: false }) } as Response
    }
    if (url === '/api/my-ratings/c1') return { status: 200, ok: true, json: async () => ({ canRate: false, rating: null, comment: null }) } as Response
    return { status: 204, ok: true } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

test('a signed-in reader gives a thumb and can take it back', async () => {
  const fetchMock = server()
  render(<Ratings courseId="c1" signedIn staff={false} />)
  const up = await screen.findByRole('button', { name: 'مفید بود' })
  fireEvent.click(up)
  await screen.findByRole('button', { name: 'مفید بود', pressed: true })
  expect(fetchMock).toHaveBeenCalledWith('/api/rating-votes/r1', expect.objectContaining({ method: 'PUT' }))
  expect(up.textContent).toContain('۳')
  fireEvent.click(up)
  await screen.findByRole('button', { name: 'مفید بود', pressed: false })
  expect(fetchMock).toHaveBeenCalledWith('/api/rating-votes/r1', expect.objectContaining({ method: 'DELETE' }))
})

test('visitors see the counts but cannot vote', async () => {
  server()
  render(<Ratings courseId="c1" signedIn={false} staff={false} />)
  const up = await screen.findByRole('button', { name: 'مفید بود' })
  expect((up as HTMLButtonElement).disabled).toBe(true)
})
