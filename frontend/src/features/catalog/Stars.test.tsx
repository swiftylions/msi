// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { RatingSummary } from './Stars'

afterEach(cleanup)

test('shows average, rating count and students', () => {
  render(<RatingSummary average={4.5} count={2} students={12} />)
  expect(screen.getByText(/دانشجو/).textContent).toContain('۱۲')
  expect(document.body.textContent).toContain('۴')
})

test('shows nothing for a course nobody rated or bought', () => {
  const { container } = render(<RatingSummary average={null} count={0} students={0} />)
  expect(container.textContent).toBe('')
})
