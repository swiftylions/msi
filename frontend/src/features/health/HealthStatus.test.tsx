// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { HealthStatus } from './HealthStatus'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const respond = (ok: boolean, status: string) =>
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok, json: async () => ({ status }) }))

test('shows connected when the server is UP', async () => {
  respond(true, 'UP')
  render(<HealthStatus />)
  expect(await screen.findByText('سرور و دیتابیس وصل‌اند')).toBeDefined()
})

test('shows disconnected when the server is DOWN', async () => {
  respond(false, 'DOWN')
  render(<HealthStatus />)
  expect(await screen.findByText('ارتباط با سرور برقرار نیست')).toBeDefined()
})

test('shows disconnected when the request fails', async () => {
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('offline')))
  render(<HealthStatus />)
  expect(await screen.findByText('ارتباط با سرور برقرار نیست')).toBeDefined()
})
