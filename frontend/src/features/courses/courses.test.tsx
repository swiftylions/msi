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
  fireEvent.change(screen.getByLabelText('دلیل برگشت'), { target: { value: 'کامل نیست' } })
  expect((reject as HTMLButtonElement).disabled).toBe(false)
})
