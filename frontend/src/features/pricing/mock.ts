/**
 * MOCK ONLY. Sample numbers for discussing the pricing flow; nothing is stored or charged.
 * Real ranges, shares and coefficients will be settings on the server, never constants.
 */
export const SAMPLE_RANGES = [
  { id: 'a', min: 1_500_000, max: 3_000_000 },
  { id: 'b', min: 3_000_000, max: 6_000_000 },
  { id: 'c', min: 12_000_000, max: 20_000_000 },
]

export const toman = (value: number) => `${value.toLocaleString('fa')} تومان`
export const rangeLabel = (r: { min: number; max: number }) => `${r.min.toLocaleString('fa')} تا ${toman(r.max)}`

export type ShareMode = 'add' | 'deduct'

/** The global coefficient moves the base price first, so both sides scale with it. */
export function quote(price: number, sharePercent: number, mode: ShareMode, globalPercent: number) {
  const round = (value: number) => Math.round(value / 1000) * 1000
  const base = round((price * (100 + globalPercent)) / 100)
  const share = round((base * sharePercent) / 100)
  return mode === 'add'
    ? { buyer: base + share, teacher: base, site: share }
    : { buyer: base, teacher: base - share, site: share }
}
