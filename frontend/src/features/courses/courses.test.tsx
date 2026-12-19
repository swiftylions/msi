// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { ReviewQueue } from '../review/ReviewQueue'
import { CourseEditor } from './CourseEditor'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

const course = (status: string) => ({
  id: 'c1',
  status,
  reviewNote: null,
  corrections: [],
  everPublished: false,
  archived: false,
  suspensionMessage: null,
  chapters: [{ id: 'ch1', title: 'فصل ۱', lessons: [
    { id: 'l1', title: 'مقدمه', videoName: null, videoBytes: null, durationSeconds: null, preview: false },
  ] }],
  details: { title: 'میکس', topics: ['میکس'], type: 'SHORT', level: 'BEGINNER', tier: null, description: 'متن', outcomes: [], requirements: [], audience: [] },
})

const answer = (body: unknown) => ({ status: 200, ok: true, json: async () => body })

/** The category list has its own answer; every other request gets `body`. */
const serve = (body: unknown) =>
  vi.fn(async (url: string, init?: RequestInit) =>
    init?.method === 'PUT' ? { status: 204, ok: true } : answer(url === '/api/categories' ? [{ name: 'میکس', categories: ['مسترینگ'] }] : body),
  )

test('a course under review cannot be edited', async () => {
  vi.stubGlobal('fetch', serve(course('PENDING')))
  render(
    <MemoryRouter initialEntries={['/c/c1']}>
      <Routes><Route path="/c/:id" element={<CourseEditor />} /></Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByText('در انتظار بررسی')).toBeDefined()
  expect(screen.queryByRole('button', { name: 'ارسال برای بررسی' })).toBeNull()
})

test('returning a course needs a reason', async () => {
  vi.stubGlobal('fetch', serve([course('PENDING')]))
  render(<ReviewQueue />, { wrapper: MemoryRouter })
  const reject = await screen.findByRole('button', { name: 'برگشت برای اصلاح' })
  expect((reject as HTMLButtonElement).disabled).toBe(true)
  fireEvent.change(screen.getByLabelText('توضیح برای مدرس'), { target: { value: 'کامل نیست' } })
  expect((reject as HTMLButtonElement).disabled).toBe(false)
})

test('a correction needs an explanation before publishing', async () => {
  vi.stubGlobal('fetch', serve([course('PENDING')]))
  render(<ReviewQueue />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'اصلاح توسط ادمین' }))
  fireEvent.change(screen.getByLabelText('عنوان دوره'), { target: { value: 'میکس مقدماتی' } })
  const publish = screen.getByRole('button', { name: 'اصلاح و انتشار' }) as HTMLButtonElement
  expect(publish.disabled).toBe(true)
  fireEvent.change(screen.getByLabelText('توضیح برای مدرس'), { target: { value: 'عنوان دقیق‌تر' } })
  expect(publish.disabled).toBe(false)
})

test('a draft offers drag-and-drop upload and saves before the next step', async () => {
  const fetchMock = serve(course('DRAFT'))
  vi.stubGlobal('fetch', fetchMock)
  render(
    <MemoryRouter initialEntries={['/c/c1']}>
      <Routes><Route path="/c/:id" element={<CourseEditor />} /></Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByText(/بکشید و رها کنید/)).toBeDefined()
  fireEvent.change(screen.getByLabelText('عنوان دوره'), { target: { value: 'میکس پیشرفته' } })
  fireEvent.click(screen.getByRole('button', { name: 'ذخیره و بعدی' }))
  await vi.waitFor(() =>
    expect(fetchMock).toHaveBeenCalledWith('/api/courses/c1', expect.objectContaining({ method: 'PUT' })),
  )
})

test('a subcategory is picked inside its category', async () => {
  vi.stubGlobal('fetch', serve(course('DRAFT')))
  render(
    <MemoryRouter initialEntries={['/c/c1?step=2']}>
      <Routes><Route path="/c/:id" element={<CourseEditor />} /></Routes>
    </MemoryRouter>,
  )
  const category = await screen.findByLabelText('دسته')
  const subcategory = screen.getByLabelText('زیردسته') as HTMLSelectElement
  expect(subcategory.disabled).toBe(true)
  await screen.findByRole('option', { name: 'میکس' })
  fireEvent.change(category, { target: { value: 'میکس' } })
  fireEvent.change(subcategory, { target: { value: 'مسترینگ' } })
  expect(screen.getByRole('button', { name: 'حذف مسترینگ' })).toBeDefined()
})
