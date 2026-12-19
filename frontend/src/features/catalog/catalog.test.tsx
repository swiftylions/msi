// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { Catalog } from './Catalog'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

test('searching asks the server with the typed text', async () => {
  const fetchMock = vi.fn(async (url: string) => ({
    status: 200,
    ok: true,
    json: async () => (url === '/api/categories' ? [] : { items: [], hasMore: false }),
  }))
  vi.stubGlobal('fetch', fetchMock)
  render(<Catalog />, { wrapper: MemoryRouter })
  expect(await screen.findByText('دوره‌ای پیدا نشد.')).toBeDefined()
  fireEvent.change(screen.getByLabelText('جستجو'), { target: { value: 'mix' } })
  fireEvent.click(screen.getByRole('button', { name: 'نمایش' }))
  await vi.waitFor(() => expect(fetchMock).toHaveBeenLastCalledWith('/api/catalog?q=mix'))
})

test('typing narrows the loaded list at once and asks the server after a pause', async () => {
  const course = (id: string, title: string) => ({
    id, details: { title, topics: [], type: 'SHORT', level: 'BEGINNER', tier: null, description: '' },
    cover: null, chapters: [], publishedAt: null, instructor: null,
  })
  const fetchMock = vi.fn(async (url: string) => ({
    status: 200,
    ok: true,
    json: async () => (url === '/api/categories' ? [] : { items: [course('1', 'میکس'), course('2', 'پیانو')], hasMore: false }),
  }))
  vi.stubGlobal('fetch', fetchMock)
  render(<Catalog />, { wrapper: MemoryRouter })
  expect(await screen.findByText('پیانو')).toBeDefined()
  fireEvent.change(screen.getByLabelText('جستجو'), { target: { value: 'پیانو' } })
  expect(screen.queryByText('میکس')).toBeNull()
  expect(screen.getByText('پیانو')).toBeDefined()
  expect(screen.getByRole('status').textContent).toContain('موقت')
  await vi.waitFor(() => expect(fetchMock).toHaveBeenLastCalledWith(expect.stringContaining('/api/catalog?q=')))
})

test('the temporary notice goes away once the server has answered', async () => {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => ({
    status: 200, ok: true, json: async () => (url === '/api/categories' ? [] : { items: [], hasMore: false }),
  })))
  render(<Catalog />, { wrapper: MemoryRouter })
  expect(await screen.findByText('دوره‌ای پیدا نشد.')).toBeDefined()
  expect(screen.queryByRole('status')).toBeNull()
})
