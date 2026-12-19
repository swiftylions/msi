// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { BuyButton } from './BuyButton'
import { OrderPage } from './OrderPage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

function server(answers: Record<string, { status: number; body?: unknown }>) {
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const answer = answers[`${init?.method ?? 'GET'} ${String(input)}`] ?? { status: 404 }
    return { status: answer.status, ok: answer.status < 300, json: async () => answer.body } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

test('with enough in the deposit wallet, buying asks once and then opens the course', async () => {
  const fetchMock = server({
    'GET /api/wallet': { status: 200, body: { depositRial: 100, topupMaxRial: 1000 } },
    'POST /api/courses/c1/wallet-purchase': { status: 201, body: { id: 'o1' } },
  })
  render(<MemoryRouter initialEntries={['/c']}><Routes>
    <Route path="/c" element={<BuyButton courseId="c1" priceRial={10} />} />
    <Route path="/courses/c1" element={<p>learning</p>} />
  </Routes></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: /^خرید دوره/ }))
  fireEvent.click(screen.getByRole('button', { name: 'تأیید و خرید' }))
  expect(await screen.findByText('learning')).toBeDefined()
  expect(fetchMock).toHaveBeenCalledWith('/api/courses/c1/wallet-purchase', expect.objectContaining({ method: 'POST' }))
})

test('bought on the course page itself: the dialog closes and the page is asked to look again', async () => {
  server({
    'GET /api/wallet': { status: 200, body: { depositRial: 100, topupMaxRial: 1000 } },
    'POST /api/courses/c1/wallet-purchase': { status: 201, body: { id: 'o1' } },
  })
  const onBought = vi.fn()
  render(<MemoryRouter><BuyButton courseId="c1" priceRial={10} onBought={onBought} /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: /^خرید دوره/ }))
  fireEvent.click(screen.getByRole('button', { name: 'تأیید و خرید' }))
  await waitFor(() => expect(onBought).toHaveBeenCalled())
  expect(screen.queryByRole('dialog')).toBeNull()
})

test('short of money, buying opens the top-up dialog with the missing amount', async () => {
  server({ 'GET /api/wallet': { status: 200, body: { depositRial: 0, topupMaxRial: 100_000_000 } } })
  render(<MemoryRouter><BuyButton courseId="c1" priceRial={50_000} /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: /^خرید دوره/ }))
  expect(await screen.findByRole('dialog', { name: 'شارژ کیف واریزی' })).toBeDefined()
  expect((screen.getByLabelText('مبلغ شارژ (تومان)') as HTMLInputElement).value).toBe('5000')
})

test('an unanswered payment can be checked again', async () => {
  const fetchMock = server({
    'GET /api/orders/o1': {
      status: 200,
      body: { id: 'o1', courseId: 'c1', courseTitle: 'دوره', amountRial: 10, payment: 'UNKNOWN' },
    },
    'POST /api/orders/o1/check': { status: 200, body: {} },
  })
  render(
    <MemoryRouter initialEntries={['/checkout/orders/o1']}>
      <Routes><Route path="/checkout/orders/:id" element={<OrderPage />} /></Routes>
    </MemoryRouter>,
  )
  fireEvent.click(await screen.findByRole('button', { name: 'بررسی دوباره' }))
  await waitFor(() => {
    expect(fetchMock).toHaveBeenCalledWith('/api/orders/o1/check', expect.objectContaining({ method: 'POST' }))
  })
})
