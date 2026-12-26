// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { Collaborators } from './Collaborators'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

function serve(overview: unknown) {
  const fetcher = vi.fn(async (url: string, init?: RequestInit) => {
    const json = (body: unknown) => ({ status: 200, ok: true, json: async () => body })
    if (url === '/api/courses/c1/collaborators' && !init?.method) return json(overview)
    if (url.startsWith('/api/collaborators/search')) return json([{ username: 'sara', displayName: 'Sara', stageName: '' }])
    return { status: 204, ok: true, json: async () => ({}) }
  })
  vi.stubGlobal('fetch', fetcher)
  return fetcher
}

test('shows what each person gets of the seller part and keeps the total at 100', async () => {
  serve({ ownerShareBp: 7000, editable: true, members: [
    { accountId: 'a', username: 'sara', displayName: 'Sara', shareBp: 3000, status: 'PENDING' }] })
  render(<Collaborators courseId="c1" sellerShareRial={110000000} />)
  expect(await screen.findByText('Sara')).toBeDefined()
  expect(screen.getByText('منتظر پذیرش')).toBeDefined()
  expect(screen.getByText(/۷۰٪/)).toBeDefined()
  expect(screen.getByText(/۳٬۳۰۰٬۰۰۰|۳,۳۰۰,۰۰۰|3,300,000/)).toBeDefined()
  fireEvent.change(screen.getByLabelText('درصد Sara'), { target: { value: '100' } })
  expect(screen.getByRole('button', { name: 'ذخیره‌ی تقسیم درآمد' }).hasAttribute('disabled')).toBe(true)
})

test('finds a person, adds them with a part and saves in basis points; a locked split cannot change', async () => {
  const fetcher = serve({ ownerShareBp: 10000, editable: true, members: [] })
  render(<Collaborators courseId="c1" sellerShareRial={null} />)
  fireEvent.change(await screen.findByLabelText(/افزودن همکار/), { target: { value: 'sa' } })
  fireEvent.click(await screen.findByRole('button', { name: /Sara/ }))
  fireEvent.change(screen.getByLabelText('درصد Sara'), { target: { value: '۲۵' } })
  fireEvent.click(screen.getByRole('button', { name: 'ذخیره‌ی تقسیم درآمد' }))
  await waitFor(() => {
    const put = fetcher.mock.calls.find((c) => (c[1] as RequestInit | undefined)?.method === 'PUT')
    expect(JSON.parse((put![1] as RequestInit).body as string)).toEqual({ collaborators: [{ username: 'sara', shareBp: 2500 }] })
  })
})

test('a locked split shows no editing controls', async () => {
  serve({ ownerShareBp: 8000, editable: false, members: [
    { accountId: 'a', username: 'sara', displayName: 'Sara', shareBp: 2000, status: 'ACCEPTED' }] })
  render(<Collaborators courseId="c1" sellerShareRial={null} />)
  expect(await screen.findByText('Sara')).toBeDefined()
  expect(screen.queryByRole('button', { name: 'ذخیره‌ی تقسیم درآمد' })).toBeNull()
  expect(screen.queryByLabelText(/افزودن همکار/)).toBeNull()
  expect(screen.getByLabelText('درصد Sara').hasAttribute('disabled')).toBe(true)
})
