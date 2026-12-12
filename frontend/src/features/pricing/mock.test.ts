import { expect, test } from 'vitest'
import { quote } from './mock'

test('adds the share on top, or takes it out of the price', () => {
  expect(quote(2_000_000, 30, 'add', 0)).toEqual({ buyer: 2_600_000, teacher: 2_000_000, site: 600_000 })
  expect(quote(2_000_000, 30, 'deduct', 0)).toEqual({ buyer: 2_000_000, teacher: 1_400_000, site: 600_000 })
})

test('a global coefficient moves every amount together', () => {
  expect(quote(2_000_000, 10, 'add', -20)).toEqual({ buyer: 1_760_000, teacher: 1_600_000, site: 160_000 })
})
