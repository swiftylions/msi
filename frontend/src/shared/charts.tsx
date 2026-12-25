/** Small SVG charts with no library. Time runs left to right, so they are always LTR. */
export type Series = { name: string; color: string; values: number[] }

type Props = {
  title: string
  labels: string[]
  series: Series[]
  format: (value: number) => string
  stacked?: boolean
  /** Shown as a tooltip on each column, after the values. */
  notes?: string[]
}

const W = 600
const H = 220
const PAD = { top: 12, right: 8, bottom: 28, left: 56 }

function scale(max: number) {
  if (max <= 0) return 1
  const power = 10 ** Math.floor(Math.log10(max))
  return [1, 2, 5, 10].map((m) => m * power).find((v) => v >= max) ?? max
}

const x = (i: number, n: number) => PAD.left + ((i + 0.5) * (W - PAD.left - PAD.right)) / n
const y = (value: number, top: number) => PAD.top + (1 - value / top) * (H - PAD.top - PAD.bottom)

function Frame({ title, labels, top, format, children }: { title: string; labels: string[]; top: number; format: Props['format']; children: React.ReactNode }) {
  const every = Math.ceil(labels.length / 12)
  return (
    <svg viewBox={`0 0 ${W} ${H}`} role="img" aria-label={title} className="w-full" style={{ direction: 'ltr' }}>
      {[0, 0.5, 1].map((t) => (
        <g key={t}>
          <line x1={PAD.left} x2={W - PAD.right} y1={y(top * t, top)} y2={y(top * t, top)} stroke="currentColor" strokeOpacity="0.15" />
          <text x={PAD.left - 6} y={y(top * t, top) + 4} textAnchor="end" fontSize="11" fill="currentColor" fillOpacity="0.75">{format(top * t)}</text>
        </g>
      ))}
      {labels.map((label, i) => i % every === 0 && (
        <text key={label + i} x={x(i, labels.length)} y={H - 8} textAnchor="middle" fontSize="11" fill="currentColor" fillOpacity="0.75">{label}</text>
      ))}
      {children}
    </svg>
  )
}

export function BarChart({ title, labels, series, format, stacked, notes }: Props) {
  const n = labels.length
  const columnTotals = labels.map((_, i) => (stacked ? series.reduce((s, x2) => s + Math.max(0, x2.values[i] ?? 0), 0) : Math.max(0, ...series.map((x2) => x2.values[i] ?? 0))))
  const top = scale(Math.max(0, ...columnTotals))
  const slot = (W - PAD.left - PAD.right) / n
  const width = Math.max(2, (slot * 0.7) / (stacked ? 1 : series.length))
  return (
    <Frame title={title} labels={labels} top={top} format={format}>
      {labels.map((label, i) => {
        let floor = 0
        return (
          <g key={label + i}>
            <title>{[label, ...series.map((s) => `${s.name}: ${format(s.values[i] ?? 0)}`), notes?.[i]].filter(Boolean).join(' · ')}</title>
            {series.map((s, k) => {
              const value = Math.max(0, s.values[i] ?? 0)
              const bottom = stacked ? floor : 0
              floor += value
              const left = stacked ? x(i, n) - width / 2 : x(i, n) - (width * series.length) / 2 + k * width
              const height = y(bottom, top) - y(bottom + value, top)
              return <rect key={s.name} x={left} y={y(bottom + value, top)} width={width} height={Math.max(0, height)} rx="2" fill={s.color} />
            })}
          </g>
        )
      })}
    </Frame>
  )
}

export function LineChart({ title, labels, series, format }: Props) {
  const n = labels.length
  const top = scale(Math.max(0, ...series.flatMap((s) => s.values)))
  return (
    <Frame title={title} labels={labels} top={top} format={format}>
      {series.map((s) => (
        <g key={s.name}>
          <polyline fill="none" stroke={s.color} strokeWidth="2.5" strokeLinejoin="round" points={s.values.map((v, i) => `${x(i, n)},${y(Math.max(0, v), top)}`).join(' ')} />
          {s.values.map((v, i) => (
            <circle key={labels[i] + i} cx={x(i, n)} cy={y(Math.max(0, v), top)} r="3.5" fill={s.color}>
              <title>{`${labels[i]} · ${s.name}: ${format(v)}`}</title>
            </circle>
          ))}
        </g>
      ))}
    </Frame>
  )
}

export function Legend({ series }: { series: Series[] }) {
  return (
    <ul className="flex flex-wrap gap-4 text-sm">
      {series.map((s) => (
        <li key={s.name} className="flex items-center gap-2">
          <span aria-hidden className="inline-block size-3 rounded-sm" style={{ background: s.color }} />
          {s.name}
        </li>
      ))}
    </ul>
  )
}
