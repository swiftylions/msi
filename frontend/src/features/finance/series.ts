/** One Tehran day of money, as the server sums it from the ledger. */
export type Day = {
  day: string
  orders: number
  grossRial: number
  refundCount: number
  refundRial: number
  platformRial: number
  sellerRial: number
}

export type Totals = Omit<Day, 'day'>

export const EMPTY: Totals = { orders: 0, grossRial: 0, refundCount: 0, refundRial: 0, platformRial: 0, sellerRial: 0 }

const PARTS = new Intl.DateTimeFormat('en-u-ca-persian-nu-latn', { timeZone: 'UTC', year: 'numeric', month: 'numeric', day: 'numeric' })
const MONTH_NAME = new Intl.DateTimeFormat('fa-IR-u-ca-persian', { timeZone: 'UTC', month: 'long' })
const TODAY = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Tehran' })

const at = (day: string) => new Date(`${day}T12:00:00Z`)

export function addDays(day: string, n: number): string {
  const date = at(day)
  date.setUTCDate(date.getUTCDate() + n)
  return date.toISOString().slice(0, 10)
}

export const tehranToday = () => TODAY.format(new Date())

/** The Persian (Jalali) date of a Gregorian `YYYY-MM-DD`. */
export function jalali(day: string): { y: number; m: number; d: number } {
  const parts = PARTS.formatToParts(at(day))
  const get = (type: string) => Number(parts.find((p) => p.type === type)?.value)
  return { y: get('year'), m: get('month'), d: get('day') }
}

export const monthName = (day: string) => MONTH_NAME.format(at(day))
export const dayOfYear = ({ m, d }: { m: number; d: number }) => (m <= 6 ? (m - 1) * 31 + d : 186 + (m - 7) * 30 + d)

export function sum(rows: Day[], from: string, to: string): Totals {
  const total = { ...EMPTY }
  for (const row of rows) {
    if (row.day < from || row.day > to) continue
    for (const key of Object.keys(EMPTY) as (keyof Totals)[]) total[key] += row[key]
  }
  return total
}

export type Period = { label: string; now: Totals; before: Totals }

/** Today, the last 7 days, this Persian month and this Persian year, each against the same stretch before it. */
export function periods(rows: Day[], today: string): Period[] {
  const j = jalali(today)
  const monthStart = addDays(today, -(j.d - 1))
  const lastOfPreviousMonth = addDays(monthStart, -1)
  const previousMonth = jalali(lastOfPreviousMonth)
  const previousMonthStart = addDays(lastOfPreviousMonth, -(previousMonth.d - 1))
  const previousMonthEnd = minDay(addDays(previousMonthStart, j.d - 1), lastOfPreviousMonth)

  const doy = dayOfYear(j)
  const yearStart = addDays(today, -(doy - 1))
  const lastOfPreviousYear = addDays(yearStart, -1)
  const previousYearStart = addDays(lastOfPreviousYear, -(dayOfYear(jalali(lastOfPreviousYear)) - 1))
  const previousYearEnd = minDay(addDays(previousYearStart, doy - 1), lastOfPreviousYear)

  return [
    { label: 'امروز', now: sum(rows, today, today), before: sum(rows, addDays(today, -1), addDays(today, -1)) },
    { label: '۷ روز اخیر', now: sum(rows, addDays(today, -6), today), before: sum(rows, addDays(today, -13), addDays(today, -7)) },
    { label: 'این ماه', now: sum(rows, monthStart, today), before: sum(rows, previousMonthStart, previousMonthEnd) },
    { label: 'امسال', now: sum(rows, yearStart, today), before: sum(rows, previousYearStart, previousYearEnd) },
  ]
}

const minDay = (a: string, b: string) => (a < b ? a : b)

/** Change from before to now in percent; null when there is nothing before to compare with. */
export const change = (now: number, before: number) => (before === 0 ? null : Math.round(((now - before) / Math.abs(before)) * 100))

/** Every day from `from` to `to`, with zeros where nothing happened. */
export function fill(rows: Day[], from: string, to: string): Day[] {
  const byDay = new Map(rows.map((r) => [r.day, r]))
  const out: Day[] = []
  for (let day = from; day <= to; day = addDays(day, 1)) out.push(byDay.get(day) ?? { day, ...EMPTY })
  return out
}

export type Month = Totals & { key: string; label: string }

/** The last `count` Persian months up to and including this one, oldest first. */
export function months(rows: Day[], today: string, count = 12): Month[] {
  const list: Month[] = []
  let cursor = today
  for (let i = 0; i < count; i += 1) {
    const j = jalali(cursor)
    const start = addDays(cursor, -(j.d - 1))
    const end = i === 0 ? today : cursor
    list.unshift({ key: `${j.y}-${j.m}`, label: monthName(cursor), ...sum(rows, start, end) })
    cursor = addDays(start, -1)
  }
  return list
}
