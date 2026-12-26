// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { ReportButton } from './ReportButton'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

test('sends the chosen reason and closes the dialog', async () => {
  const fetcher = vi.fn(async () => ({ status: 204, ok: true }))
  vi.stubGlobal('fetch', fetcher)
  document.cookie = 'XSRF-TOKEN=t'
  render(<ReportButton kind="PROFILE" target="sara" />)
  fireEvent.click(screen.getByRole('button', { name: 'گزارش' }))
  fireEvent.change(screen.getByLabelText('دلیل'), { target: { value: 'ABUSIVE' } })
  fireEvent.click(screen.getByRole('button', { name: 'ارسال گزارش' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  const [url, init] = fetcher.mock.calls[0] as unknown as [string, RequestInit]
  expect(url).toBe('/api/reports')
  expect(JSON.parse(init.body as string)).toEqual({ kind: 'PROFILE', target: 'sara', reason: 'ABUSIVE', note: '' })
})
