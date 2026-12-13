// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import { Curriculum } from './Curriculum'

afterEach(cleanup)

const chapters = [
  { title: 'شروع', lessons: [
    { id: '1', title: 'معرفی', durationSeconds: 125, preview: true },
    { id: '2', title: 'نصب', durationSeconds: 60, preview: false },
  ] },
  { title: 'میکس', lessons: [{ id: '3', title: 'کمپرسور', durationSeconds: null, preview: false }] },
]

test('chapters open on demand and only previews can be played', () => {
  const onPlay = vi.fn()
  render(<Curriculum chapters={chapters} onPlay={onPlay} />)
  // The first chapter is open, the second closed.
  expect(screen.getByText('معرفی')).toBeDefined()
  expect(screen.queryByText('کمپرسور')).toBeNull()
  expect(screen.getAllByRole('button', { name: 'پیش‌نمایش' })).toHaveLength(1)
  expect(screen.getAllByLabelText('قفل')).toHaveLength(1)
  fireEvent.click(screen.getByRole('button', { name: 'پیش‌نمایش' }))
  expect(onPlay).toHaveBeenCalledWith(chapters[0].lessons[0])

  fireEvent.click(screen.getByRole('button', { name: 'باز کردن همه' }))
  expect(screen.getByText('کمپرسور')).toBeDefined()
  fireEvent.click(screen.getByRole('button', { name: 'بستن همه' }))
  expect(screen.queryByText('معرفی')).toBeNull()
})

test('searching opens matching chapters and keeps lesson numbers', () => {
  render(<Curriculum chapters={chapters} onPlay={() => {}} />)
  fireEvent.change(screen.getByLabelText('جستجوی درس'), { target: { value: 'کمپ' } })
  expect(screen.getByText('کمپرسور').closest('li')?.textContent).toContain('۳')
  expect(screen.queryByText('معرفی')).toBeNull()
})
