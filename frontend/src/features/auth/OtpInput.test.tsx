// @vitest-environment jsdom
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { useState } from 'react'
import { afterEach, expect, test, vi } from 'vitest'
import { OtpInput } from './OtpInput'

afterEach(cleanup)

function Harness({ onComplete }: { onComplete?: (v: string) => void }) {
  const [value, setValue] = useState('')
  return (
    <>
      <OtpInput value={value} onChange={setValue} onComplete={onComplete} label="رقم" />
      <output data-testid="value">{value}</output>
    </>
  )
}

const box = (n: number) => screen.getByLabelText(`رقم ${n}`) as HTMLInputElement

test('typing moves to the next box and the last digit completes the code', () => {
  const done = vi.fn()
  render(<Harness onComplete={done} />)
  expect(document.activeElement).toBe(box(1))
  for (const [i, d] of ['1', '2', '3', '4', '5'].entries()) {
    fireEvent.change(box(i + 1), { target: { value: d } })
  }
  expect(screen.getByTestId('value').textContent).toBe('12345')
  expect(done).toHaveBeenCalledWith('12345')
})

test('Persian digits are accepted and letters are ignored', () => {
  render(<Harness />)
  fireEvent.change(box(1), { target: { value: 'x' } })
  expect(screen.getByTestId('value').textContent).toBe('')
  fireEvent.change(box(1), { target: { value: '۷' } })
  expect(screen.getByTestId('value').textContent).toBe('7')
  expect(document.activeElement).toBe(box(2))
})

test('clearing a box sends the focus back to the one before it', () => {
  render(<Harness />)
  fireEvent.paste(box(1), { clipboardData: { getData: () => '12345' } })
  expect(document.activeElement).toBe(box(5))
  fireEvent.keyDown(box(5), { key: 'Backspace' })
  expect(box(5).value).toBe('')
  expect(document.activeElement).toBe(box(4))
  fireEvent.keyDown(box(4), { key: 'Backspace' })
  expect(screen.getByTestId('value').textContent).toBe('123')
  expect(document.activeElement).toBe(box(3))
  // On an empty box, Backspace clears the previous one.
  fireEvent.change(box(1), { target: { value: '' } })
  fireEvent.keyDown(box(4), { key: 'Backspace' })
  expect(screen.getByTestId('value').textContent).toBe('12')
})

test('a whole code arriving in the first box (SMS autofill) fills every box', () => {
  const done = vi.fn()
  render(<Harness onComplete={done} />)
  fireEvent.change(box(1), { target: { value: '90210' } })
  expect([1, 2, 3, 4, 5].map((n) => box(n).value).join('')).toBe('90210')
  expect(done).toHaveBeenCalledWith('90210')
  expect(box(1).getAttribute('autocomplete')).toBe('one-time-code')
})
