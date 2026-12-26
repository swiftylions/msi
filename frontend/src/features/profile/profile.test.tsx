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
  fireEvent.change(screen.getByLabelText('نام کامل'), { target: { value: 'سارا' } })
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

const full = {
  username: 'sara', displayName: 'سارا', stageName: '', bio: 'سلام', activity: 'میکس', birthYear: 1370, showAge: true,
  links: { INSTAGRAM: 'https://www.instagram.com/sara' }, hasAvatar: true, hasHeader: false, version: 7, followers: 2,
}

function publicFetch(follow: { status: number }) {
  return vi.fn(async (url: string, init?: RequestInit) => {
    const json = (body: unknown) => ({ status: 200, ok: true, json: async () => body })
    if (url === '/api/profiles/sara') return json(full)
    if (url === '/api/profiles/sara/courses') return json({ stats: { courses: 0, students: 0, ratingCount: 0, ratingAverage: null }, courses: [] })
    if (url === '/api/auth/me') return json({ phone: '+989350000000', role: 'USER' })
    if (url === '/api/profiles/sara/follow' && !init?.method) return json({ following: false })
    if (url === '/api/profiles/sara/follow') return follow
    return { status: 404, ok: false, json: async () => [] }
  })
}

function renderPublic() {
  render(
    <MemoryRouter initialEntries={['/sara']}>
      <Routes>
        <Route path="/:username" element={<PublicProfile />} />
      </Routes>
    </MemoryRouter>,
  )
}

test('shows the details, safe links and picture, and follows in place', async () => {
  vi.stubGlobal('fetch', publicFetch({ status: 204 }))
  renderPublic()
  expect(await screen.findByText('میکس')).toBeDefined()
  const link = screen.getByRole('link', { name: 'Instagram' })
  expect(link.getAttribute('rel')).toBe('noopener noreferrer nofollow')
  expect(link.getAttribute('target')).toBe('_blank')
  expect(document.querySelector('img')?.getAttribute('src')).toBe('/api/profiles/sara/avatar?v=7')
  expect(screen.getByText(/ساله/)).toBeDefined()
  expect(screen.queryByText('پاک‌سازی پروفایل')).toBeNull()

  fireEvent.click(await screen.findByRole('button', { name: 'دنبال کردن' }))
  expect(await screen.findByRole('button', { name: 'دنبال نمی‌کنم' })).toBeDefined()
  expect(screen.getByText(/۳ دنبال‌کننده/)).toBeDefined()
})

test('hides the age unless the server sent it', async () => {
  const fetcher = publicFetch({ status: 204 })
  vi.stubGlobal('fetch', async (url: string, init?: RequestInit) => {
    const res = await fetcher(url, init)
    return url === '/api/profiles/sara' ? { ...res, json: async () => ({ ...full, birthYear: null, showAge: false }) } : res
  })
  renderPublic()
  expect(await screen.findByText('میکس')).toBeDefined()
  expect(screen.queryByText(/ساله/)).toBeNull()
})
