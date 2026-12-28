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

const hlsHandlers: Record<string, (...args: unknown[]) => void> = {}
const hlsFake = {
  loadSource: vi.fn(), attachMedia: vi.fn(), destroy: vi.fn(), startLoad: vi.fn(), recoverMediaError: vi.fn(), currentLevel: -1,
  levels: [{ height: 360 }, { height: 720 }],
  on: (name: string, fn: (...args: unknown[]) => void) => { hlsHandlers[name] = fn },
}
vi.mock('hls.js', () => ({
  default: class { static isSupported = () => true; static Events = { MANIFEST_PARSED: 'parsed', ERROR: 'error' }; static ErrorTypes = { NETWORK_ERROR: 'network', MEDIA_ERROR: 'media' }
    constructor() { return hlsFake as unknown as object } },
}))

test('plays the HLS stream first and never asks for the MP4 files', async () => {
  const fetchMock = vi.fn(async () => ({ ok: true, json: async () => ({ hls: 'https://host/master.m3u8', mp4: null, qualities: [] }) }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  const { container } = render(<VideoPlayer src="/api/lessons/h1/video" controls />)
  await waitFor(() => expect(hlsFake.loadSource).toHaveBeenCalledWith('https://host/master.m3u8'))
  expect(hlsFake.attachMedia).toHaveBeenCalledWith(container.querySelector('video'))
  expect(fetchMock).toHaveBeenCalledTimes(1)
  expect(container.querySelector('video')!.getAttribute('src')).toBeNull()
  // Quality: automatic by default, or a fixed one.
  hlsHandlers.parsed()
  fireEvent.click(await screen.findByRole('button', { name: 'کیفیت' }))
  fireEvent.click(screen.getByRole('menuitemradio', { name: '360p' }))
  expect(hlsFake.currentLevel).toBe(0)
})

test('when HLS fails for good the viewer can try again and no MP4 file is ever asked for', async () => {
  const fetchMock = vi.fn(async () => ({ ok: true, json: async () => ({ hls: 'https://host/master.m3u8', mp4: null, qualities: [] }) }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  hlsFake.loadSource.mockClear()
  const { container } = render(<VideoPlayer src="/api/lessons/h2/video" controls />)
  await waitFor(() => expect(hlsFake.loadSource).toHaveBeenCalledTimes(1))
  hlsHandlers.error({}, { fatal: true, type: 'other' })
  fireEvent.click(await screen.findByRole('button', { name: 'تلاش دوباره' }))
  await waitFor(() => expect(hlsFake.loadSource).toHaveBeenCalledTimes(2))
  expect(screen.queryByRole('alert')).toBeNull()
  expect(fetchMock).not.toHaveBeenCalledWith(expect.stringContaining('as=mp4'))
  expect(container.querySelector('video')!.getAttribute('src')).toBeNull()
  expect(hlsFake.destroy).toHaveBeenCalled()
})

test('a fatal network error asks for a fresh link and goes on, before the MP4 files are asked for', async () => {
  const fetchMock = vi.fn(async () => ({ ok: true, json: async () => ({ hls: 'https://host/fresh.m3u8', mp4: null, qualities: [] }) }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  hlsFake.startLoad.mockClear()
  hlsFake.loadSource.mockClear()
  const { container } = render(<VideoPlayer src="/api/lessons/h3/video" controls />)
  const video = container.querySelector('video')!
  video.canPlayType = () => 'maybe' // new Chrome says so; hls.js is still used
  await waitFor(() => expect(hlsFake.loadSource).toHaveBeenCalledTimes(1))
  hlsHandlers.error({}, { fatal: true, type: 'network' })
  await waitFor(() => expect(hlsFake.startLoad).toHaveBeenCalledTimes(1))
  expect(hlsFake.loadSource).toHaveBeenLastCalledWith('https://host/fresh.m3u8')
  expect(fetchMock).toHaveBeenCalledTimes(2)
  expect(fetchMock).not.toHaveBeenCalledWith(expect.stringContaining('as=mp4'))
  expect(video.getAttribute('src')).toBeNull()
})
