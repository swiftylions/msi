// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { FinanceReports } from './FinanceReports'
import { tehranToday } from './series'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

function server() {
  const day = { day: tehranToday(), orders: 2, grossRial: 26_400_000, refundCount: 1, refundRial: 13_200_000, platformRial: 2_200_000, sellerRial: 11_000_000 }
  const liability = { earnedRial: 22_000_000, heldRial: 11_000_000, requestedRial: 0, paidOutRial: 0, owedToSellersRial: 22_000_000, walletDepositsRial: 13_200_000 }
  const orders = [{ orderId: 'o1', paidAt: '2026-12-25T08:00:00Z', courseTitle: 'مسترینگ', buyerPhone: '+989370000001', sellerPhone: '+989370000002', amountRial: 13_200_000, sellerShareRial: 11_000_000, platformShareRial: 2_200_000, refunded: false }]
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    const url = String(input)
    const body = url.includes('/daily') ? [day] : url.includes('/liability') ? liability : url.includes('/orders') ? orders : []
    return { status: 200, ok: true, json: async () => body } as Response
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

test('shows the totals, the charts and the order table with its sum', async () => {
  const fetchMock = server()
  render(<MemoryRouter><FinanceReports /></MemoryRouter>)
  await screen.findByText('بدهی به استادان')
  expect(screen.getAllByText('امروز').length).toBeGreaterThan(0)
  expect(screen.getByRole('img', { name: 'فروش روزانه' })).toBeTruthy()
  expect(screen.getByRole('img', { name: 'تفکیک سهم‌ها' })).toBeTruthy()
  await screen.findByText('مسترینگ')
  expect(screen.getByText('جمع')).toBeTruthy()
  expect(fetchMock).toHaveBeenCalledWith('/api/admin/finance/reports/orders?')
})

test('filters the tables by status and date and switches tables', async () => {
  const fetchMock = server()
  render(<MemoryRouter><FinanceReports /></MemoryRouter>)
  await screen.findByText('مسترینگ')
  fireEvent.change(screen.getByLabelText('وضعیت'), { target: { value: 'REFUNDED' } })
  fireEvent.change(screen.getByLabelText('از تاریخ'), { target: { value: '2026-12-01' } })
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/admin/finance/reports/orders?from=2026-12-01&status=REFUNDED'))
  fireEvent.click(screen.getByRole('tab', { name: 'مانده‌ی استادان' }))
  await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/admin/finance/reports/sellers?'))
})
