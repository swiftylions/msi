// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { WalletPage } from './WalletPage'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

test('withdraws the typed part of the income wallet, in Rial', async () => {
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  const wallets = {
    depositRial: 0, availableRial: 5_000_000, heldRial: 0, minRial: null, maxRial: null,
    withdrawalsOn: true, ibanLast4: '1234', earnings: [], withdrawals: [], deposits: [], topupMaxRial: 100_000_000,
  }
  const fetchMock = vi.fn(async (_url: RequestInfo | URL, init?: RequestInit) =>
    ({ status: init?.method === 'POST' ? 201 : 200, ok: true, json: async () => wallets }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter><WalletPage /></MemoryRouter>)

  fireEvent.change(await screen.findByLabelText('مبلغ برداشت (تومان)'), { target: { value: '۲۰۰,۰۰۰' } })
  fireEvent.click(screen.getByRole('button', { name: 'درخواست برداشت' }))

  await waitFor(() => expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(true))
  const [url, init] = fetchMock.mock.calls.find(([, i]) => i?.method === 'POST')!
  expect(url).toBe('/api/wallet/withdrawals')
  expect(JSON.parse(String(init!.body))).toMatchObject({ amountRial: 2_000_000, iban: '' })
})

test('a preset fills the charge amount and the charge is sent in Rial', async () => {
  document.cookie = 'XSRF-TOKEN=test-token; Path=/'
  const wallets = {
    depositRial: 0, availableRial: 0, heldRial: 0, minRial: null, maxRial: null,
    withdrawalsOn: false, ibanLast4: null, earnings: [], withdrawals: [], deposits: [], topupMaxRial: 100_000_000,
  }
  const fetchMock = vi.fn(async (_url: RequestInfo | URL, init?: RequestInit) =>
    ({ status: init?.method === 'POST' ? 503 : 200, ok: true, json: async () => wallets }) as Response)
  vi.stubGlobal('fetch', fetchMock)
  render(<MemoryRouter><WalletPage /></MemoryRouter>)

  fireEvent.click(await screen.findByRole('button', { name: 'شارژ کیف واریزی' }))
  fireEvent.click(await screen.findByRole('button', { name: /^۱٬۵۰۰٬۰۰۰/ }))
  fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'شارژ کیف واریزی' }))

  await waitFor(() => expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(true))
  const [url, init] = fetchMock.mock.calls.find(([, i]) => i?.method === 'POST')!
  expect(url).toBe('/api/wallet/topups')
  expect(JSON.parse(String(init!.body))).toEqual({ amountRial: 15_000_000 })
})
