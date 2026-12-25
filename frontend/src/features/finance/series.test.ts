import { expect, test } from 'vitest'
import { addDays, change, fill, jalali, months, periods, type Day } from './series'

const day = (d: string, gross: number, extra: Partial<Day> = {}): Day => ({
  day: d, orders: gross ? 1 : 0, grossRial: gross, refundCount: 0, refundRial: 0, platformRial: gross / 5, sellerRial: (gross * 4) / 5, ...extra,
})

test('turns a Gregorian day into the Persian date', () => {
  expect(jalali('2026-03-21')).toEqual({ y: 1405, m: 1, d: 1 })
  expect(jalali('2026-09-23')).toEqual({ y: 1405, m: 7, d: 1 })
  expect(addDays('2026-12-31', 1)).toBe('2027-01-01')
})

test('compares today, 7 days, the month and the year with the stretch before', () => {
  // 1405-10-04 is 2026-12-25. This month started on 2026-12-22; last month on 2026-11-22.
  const rows = [
    day('2026-12-25', 1000), day('2026-12-24', 500), day('2026-12-22', 200),
    day('2026-11-22', 100), day('2026-11-24', 100), day('2026-11-25', 9999),
    day('2026-03-21', 50),
  ]
  const [today, week, month, year] = periods(rows, '2026-12-25')
  expect(today.now.grossRial).toBe(1000)
  expect(today.before.grossRial).toBe(500)
  expect(week.now.grossRial).toBe(1700)
  // Same four days of last month: the 25th is day 4 so 9999 on day 4 counts.
  expect(month.now.grossRial).toBe(1700)
  expect(month.before.grossRial).toBe(100 + 100 + 9999)
  expect(year.now.grossRial).toBe(1700 + 100 + 100 + 9999 + 50)
  expect(year.before.grossRial).toBe(0)
})

test('percent change is empty when there was nothing before', () => {
  expect(change(150, 100)).toBe(50)
  expect(change(50, 100)).toBe(-50)
  expect(change(5, 0)).toBeNull()
})

test('fills empty days and builds twelve Persian months ending with this one', () => {
  const rows = [day('2026-12-25', 1000), day('2026-03-10', 300)]
  const week = fill(rows, '2026-12-19', '2026-12-25')
  expect(week).toHaveLength(7)
  expect(week[6].grossRial).toBe(1000)
  expect(week[0].grossRial).toBe(0)
  const list = months(rows, '2026-12-25')
  expect(list).toHaveLength(12)
  expect(list[11].grossRial).toBe(1000)
  expect(list.reduce((s, m) => s + m.grossRial, 0)).toBe(1300)
  expect(new Set(list.map((m) => m.key)).size).toBe(12)
})
