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
