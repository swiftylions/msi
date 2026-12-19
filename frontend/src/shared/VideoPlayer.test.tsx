// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { VideoPlayer } from './VideoPlayer'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

test('starts with the best quality and lets the viewer pick another', async () => {
  const fetchMock = vi.fn(async () => ({
    ok: true,
    json: async () => ({ mp4: 'https://host/720.mp4', qualities: [{ height: 360, url: 'https://host/360.mp4' }, { height: 720, url: 'https://host/720.mp4' }] }),
  }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  const { container } = render(<VideoPlayer src="/api/lessons/l1/video" controls />)
  const video = container.querySelector('video')!
  await waitFor(() => expect(video.getAttribute('src')).toBe('https://host/720.mp4'))
  expect(fetchMock).toHaveBeenCalledWith('/api/lessons/l1/video?as=json')
  fireEvent.click(screen.getByRole('button', { name: 'کیفیت' }))
  fireEvent.click(screen.getByRole('menuitemradio', { name: '360p' }))
  expect(video.getAttribute('src')).toBe('https://host/360.mp4')
})

test('plays the plain source when there is no list of qualities, and has no right-click menu', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => ({ ok: true, json: async () => ({ mp4: null, qualities: [] }) }) as Response))
  const { container } = render(<VideoPlayer src="/api/lessons/l2/video" controls />)
  const video = container.querySelector('video')!
  await waitFor(() => expect(video.getAttribute('src')).toBe('/api/lessons/l2/video'))
  expect(fireEvent.contextMenu(video)).toBe(false) // default prevented
})

test('falls back to the plain source when the question fails', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => { throw new Error('offline') }))
  const { container } = render(<VideoPlayer src="/api/lessons/l3/video" controls />)
  await waitFor(() => expect(container.querySelector('video')!.getAttribute('src')).toBe('/api/lessons/l3/video'))
})

test('a quality that cannot play makes the next lower one start', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => ({
    ok: true,
    json: async () => ({ mp4: 'https://host/720.mp4', qualities: [{ height: 360, url: 'https://host/360.mp4' }, { height: 720, url: 'https://host/720.mp4' }] }),
  }) as Response))
  const { container } = render(<VideoPlayer src="/api/lessons/l4/video" controls />)
  const video = container.querySelector('video')!
  await waitFor(() => expect(video.getAttribute('src')).toBe('https://host/720.mp4'))
  fireEvent.error(video)
  expect(video.getAttribute('src')).toBe('https://host/360.mp4')
})
