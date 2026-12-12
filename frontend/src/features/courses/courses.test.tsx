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
  lessons: [{ id: 'l1', title: 'مقدمه', videoName: null, videoBytes: null }],
  details: { title: 'میکس', topic: 'mix', type: 'SHORT', level: 'BEGINNER', description: 'متن' },
})

const answer = (body: unknown) => ({ status: 200, ok: true, json: async () => body })

test('a course under review cannot be edited', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(answer(course('PENDING'))))
  render(
    <MemoryRouter initialEntries={['/c/c1']}>
      <Routes><Route path="/c/:id" element={<CourseEditor />} /></Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByText('در انتظار بررسی')).toBeDefined()
  expect(screen.queryByRole('button', { name: 'ذخیره' })).toBeNull()
})

test('returning a course needs a reason', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(answer([course('PENDING')])))
  render(<ReviewQueue />, { wrapper: MemoryRouter })
  const reject = await screen.findByRole('button', { name: 'برگشت برای اصلاح' })
  expect((reject as HTMLButtonElement).disabled).toBe(true)
  fireEvent.change(screen.getByLabelText('توضیح برای مدرس'), { target: { value: 'کامل نیست' } })
  expect((reject as HTMLButtonElement).disabled).toBe(false)
})

test('a correction needs an explanation before publishing', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(answer([course('PENDING')])))
  render(<ReviewQueue />, { wrapper: MemoryRouter })
  fireEvent.click(await screen.findByRole('button', { name: 'اصلاح توسط ادمین' }))
  fireEvent.change(screen.getByLabelText('عنوان دوره'), { target: { value: 'میکس مقدماتی' } })
  const publish = screen.getByRole('button', { name: 'اصلاح و انتشار' }) as HTMLButtonElement
  expect(publish.disabled).toBe(true)
  fireEvent.change(screen.getByLabelText('توضیح برای مدرس'), { target: { value: 'عنوان دقیق‌تر' } })
  expect(publish.disabled).toBe(false)
})

test('only an editable course offers upload', async () => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(answer(course('DRAFT'))))
  render(
    <MemoryRouter initialEntries={['/c/c1']}>
      <Routes><Route path="/c/:id" element={<CourseEditor />} /></Routes>
    </MemoryRouter>,
  )
  expect(await screen.findByLabelText('انتخاب ویدیو (MP4)')).toBeDefined()
})
