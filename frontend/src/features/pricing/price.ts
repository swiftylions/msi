/** Money is stored in Rial and shown in Toman. */
export const toman = (rial: number) => `${(rial / 10).toLocaleString('fa', { maximumFractionDigits: 1 })} تومان`

export type Quote = { basePriceRial: number; sellerShareRial: number; platformShareRial: number; finalPriceRial: number }

export type CoursePricing = { basePriceRial: number | null; quote: Quote | null }

const EASTERN = /[۰-۹٠-٩]/g

/** Digits typed in any of the three scripts, with or without separators; null if it is not a whole number. */
export function parseDigits(text: string): number | null {
  const latin = text
    .replace(EASTERN, (d) => String(d.charCodeAt(0) & 0xf))
    .replace(/[,٬\s]/g, '')
  return /^\d{1,12}$/.test(latin) ? Number(latin) : null
}
