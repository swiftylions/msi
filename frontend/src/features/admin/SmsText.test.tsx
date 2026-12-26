// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { SmsText } from './SmsText'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; Path=/'
})

function stub(calls: Array<[string, RequestInit | undefined]>, body = 'کد: {code}\n\n@{domain} #{code}') {
  vi.stubGlobal('fetch', vi.fn(async (url: RequestInfo | URL, init?: RequestInit) => {
    calls.push([String(url), init])
    if (init?.method === 'PUT') return { status: 204, ok: true } as Response
    return { status: 200, ok: true, json: async () => ({ body, sample: '', autofill: true, domain: 'site.ir', maxLength: 300, provider: 'fake', templateId: 0 }) } as Response
  }))
}

test('shows a preview with the code and domain filled in, and saves the edited text', async () => {
  document.cookie = 'XSRF-TOKEN=t; Path=/'
  const calls: Array<[string, RequestInit | undefined]> = []
  stub(calls)
  render(<MemoryRouter><SmsText /></MemoryRouter>)
  const area = await screen.findByRole('textbox') as HTMLTextAreaElement
  expect(screen.getByText(/@site\.ir #12345/)).toBeTruthy()
  fireEvent.change(area, { target: { value: 'سلام {code}\n\n@{domain} #{code}' } })
  fireEvent.click(screen.getByRole('button', { name: 'ذخیره' }))
  await waitFor(() => expect(calls.some(([, i]) => i?.method === 'PUT')).toBe(true))
  const put = calls.find(([, i]) => i?.method === 'PUT')!
  expect(JSON.parse(String(put[1]!.body))).toEqual({ body: 'سلام {code}\n\n@{domain} #{code}' })
})

test('a text without {code} cannot be saved', async () => {
  stub([])
  render(<MemoryRouter><SmsText /></MemoryRouter>)
  fireEvent.change(await screen.findByRole('textbox'), { target: { value: 'بدون کد' } })
  expect((screen.getByRole('button', { name: 'ذخیره' }) as HTMLButtonElement).disabled).toBe(true)
})
