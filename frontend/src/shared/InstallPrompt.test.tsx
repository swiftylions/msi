// @vitest-environment jsdom
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { InstallPrompt } from './InstallPrompt'

beforeEach(() => {
  localStorage.clear()
  vi.stubGlobal('matchMedia', () => ({ matches: false }))
})
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

function offer() {
  const event = Object.assign(new Event('beforeinstallprompt', { cancelable: true }), {
    prompt: vi.fn(async () => {}),
    userChoice: Promise.resolve({ outcome: 'accepted' as const }),
  })
  act(() => { window.dispatchEvent(event) })
  return event
}

test('shows nothing until the browser offers to install, then installs on click', async () => {
  render(<InstallPrompt />)
  expect(screen.queryByRole('status')).toBeNull()
  const event = offer()
  expect(event.defaultPrevented).toBe(true)
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'نصب' })) })
  expect(event.prompt).toHaveBeenCalled()
  expect(screen.queryByRole('status')).toBeNull()
})

test('closing it is remembered', () => {
  const { unmount } = render(<InstallPrompt />)
  offer()
  fireEvent.click(screen.getByRole('button', { name: 'بستن' }))
  expect(screen.queryByRole('status')).toBeNull()
  unmount()
  render(<InstallPrompt />)
  offer()
  expect(screen.queryByRole('status')).toBeNull()
})

test('an installed app never asks again', () => {
  vi.stubGlobal('matchMedia', () => ({ matches: true }))
  render(<InstallPrompt />)
  offer()
  expect(screen.queryByRole('status')).toBeNull()
})
