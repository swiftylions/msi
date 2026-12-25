// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { showToast } from '../../shared/toast'
import { AdminCategories } from './Categories'

vi.mock('../../shared/toast', () => ({ showToast: vi.fn() }))

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

const groups = [
  { id: 'g1', name: 'پیانو', categories: [{ id: 'c1', name: 'جاز', courses: 2 }] },
  { id: 'g2', name: 'گیتار', categories: [] },
]

function server(deleteStatus = 204) {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    if (init?.method === 'DELETE') {
      return { status: deleteStatus, ok: deleteStatus < 300, json: async () => ({ detail: 'courses still use this category' }) } as Response
    }
    if (init?.method) return { status: 204, ok: true } as Response
    return { status: 200, ok: true, json: async () => groups } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

test('lists groups with course counts and adds a category in place', async () => {
  const fetchMock = server()
  render(<MemoryRouter><AdminCategories /></MemoryRouter>)
  await screen.findByText('جاز')
  fireEvent.change(screen.getAllByLabelText('نام دسته‌ی تازه')[0], { target: { value: 'بلوز' } })
  fireEvent.click(screen.getByRole('button', { name: 'افزودن دسته به پیانو' }))
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/admin/category-groups/g1/categories',
    expect.objectContaining({ method: 'POST', body: JSON.stringify({ name: 'بلوز' }) })))
})

test('deleting a used category only warns how many courses lose it', async () => {
  const fetchMock = server()
  const confirm = vi.fn(() => true)
  vi.stubGlobal('confirm', confirm)
  render(<MemoryRouter><AdminCategories /></MemoryRouter>)
  await screen.findByText('جاز')
  fireEvent.click(screen.getByRole('button', { name: 'حذف جاز' }))
  expect(confirm).toHaveBeenCalledWith(expect.stringContaining('۲ دوره آن را از دست می‌دهد'))
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/admin/categories/c1', expect.objectContaining({ method: 'DELETE' })))
})

test('says the name is taken on a duplicate', async () => {
  server(409)
  vi.stubGlobal('confirm', () => true)
  render(<MemoryRouter><AdminCategories /></MemoryRouter>)
  await screen.findByText('جاز')
  fireEvent.click(screen.getByRole('button', { name: 'حذف جاز' }))
  await waitFor(() => expect(showToast).toHaveBeenCalledWith('این نام قبلاً وجود دارد.'))
})
