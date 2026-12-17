// @vitest-environment jsdom
import { cleanup, render, waitFor } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { VideoPlayer } from './VideoPlayer'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

test('asks the endpoint which links exist, then plays the single file when there is no adaptive playlist', async () => {
  const fetchMock = vi.fn(async () => ({ ok: true, json: async () => ({ mp4: 'https://host/x.mp4', hls: null }) }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  const { container } = render(<VideoPlayer src="/api/lessons/l1/video" controls />)
  await waitFor(() => expect(container.querySelector('video')!.getAttribute('src')).toBe('/api/lessons/l1/video'))
  expect(fetchMock).toHaveBeenCalledWith('/api/lessons/l1/video?as=json')
})

test('falls back to the plain source when the question fails', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => { throw new Error('offline') }))
  const { container } = render(<VideoPlayer src="/api/lessons/l2/video" controls />)
  await waitFor(() => expect(container.querySelector('video')!.getAttribute('src')).toBe('/api/lessons/l2/video'))
})
