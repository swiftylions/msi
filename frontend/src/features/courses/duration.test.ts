import { expect, test } from 'vitest'
import { clock, total } from './duration'

test('a course length is exact hh:mm:ss, never rounded', () => {
  const seconds = 40 * 3600 + 23 * 60 + 32
  expect(total([{ durationSeconds: seconds - 100 }, { durationSeconds: 100 }, { durationSeconds: null }])).toBe('۴۰:۲۳:۳۲')
  expect(total([{ durationSeconds: 59 }])).toBe('۰۰:۰۰:۵۹')
  expect(total([{ durationSeconds: null }])).toBe('')
  expect(clock(125)).toBe('۰۲:۰۵')
})
