import { expect, test } from 'vitest'
import { parseDigits, toman } from './price'

test('Rial is shown as Toman', () => {
  expect(toman(13_200_000)).toBe('۱٬۳۲۰٬۰۰۰ تومان')
})

test('digits are read in any script', () => {
  expect(parseDigits('۱٬۰۰۰٬۰۰۰')).toBe(1_000_000)
  expect(parseDigits('٢٥٠٠')).toBe(2500)
  expect(parseDigits('1,500')).toBe(1500)
  expect(parseDigits('12.5')).toBeNull()
  expect(parseDigits('')).toBeNull()
})
