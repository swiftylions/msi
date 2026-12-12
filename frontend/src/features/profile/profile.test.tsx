// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { ProfileForm } from './ProfileForm'
import { PublicProfile } from './PublicProfile'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

test('creates a profile, then locks the username', async () => {
  vi.stubGlobal('fetch', vi.fn(async (_url: string, init?: RequestInit) => ({
    status: init?.method === 'PUT' ? 204 : 404,
    ok: init?.method === 'PUT',
  })))
  render(<ProfileForm />, { wrapper: MemoryRouter })
  const username = await screen.findByLabelText('نام کاربری')
  fireEvent.change(username, { target: { value: 'Sara' } })
  fireEvent.change(screen.getByLabelText('نام نمایشی'), { target: { value: 'سارا' } })
  fireEvent.click(screen.getByRole('button', { name: 'ذخیره' }))
  expect((await screen.findByRole('status')).textContent).toBe('ذخیره شد.')
  expect((username as HTMLInputElement).value).toBe('sara')
  expect(username.hasAttribute('readonly')).toBe(true)
})

test('says when a public profile does not exist', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ status: 404, ok: false }))
  render(
    <MemoryRouter initialEntries={['/nobody']}>
      <Routes>
        <Route path="/:username" element={<PublicProfile />} />
      </Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByText('چنین صفحه‌ای پیدا نشد.')).toBeDefined()
})
