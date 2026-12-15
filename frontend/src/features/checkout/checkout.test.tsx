// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { BuyButton } from './BuyButton'
import { MockBank } from './MockBank'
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

test('buying says so when payments are switched off', async () => {
  server({ 'POST /api/courses/c1/orders': { status: 503 } })
  render(<MemoryRouter><BuyButton courseId="c1" priceRial={10} /></MemoryRouter>)
  fireEvent.click(screen.getByRole('button', { name: 'خرید دوره' }))
  expect(await screen.findByText('پرداخت هنوز فعال نشده است.')).toBeDefined()
})

test('the pretend bank posts the answer back the way a bank does', async () => {
  server({
    'GET /api/mock-gateway/t1': { status: 200, body: { amountRial: 1_200_000 } },
    'POST /api/mock-gateway/t1/pay': {
      status: 200,
      body: { redirectUrl: 'http://site/api/payments/saman/callback', callback: { State: 'OK', RefNum: 'MOCK-1' } },
    },
  })
  const submit = vi.spyOn(HTMLFormElement.prototype, 'submit').mockImplementation(() => {})
  render(<MemoryRouter initialEntries={['/checkout/mock-bank?token=t1']}><MockBank /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: 'پرداخت موفق' }))
  await waitFor(() => expect(submit).toHaveBeenCalled())
  const form = document.querySelector('form')!
  expect(form.method).toBe('post')
  expect(form.action).toBe('http://site/api/payments/saman/callback')
  expect(new FormData(form).get('RefNum')).toBe('MOCK-1')
  form.remove()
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
