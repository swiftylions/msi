import { type ReactNode, useState } from 'react'
import { Link } from 'react-router'
import { BarChart, Legend, LineChart, type Series } from '../../shared/charts'
import { LoadState } from '../../shared/LoadState'
import { INPUT } from '../../shared/styles'
import { useLoad } from '../../shared/useLoad'
import { useTitle } from '../../shared/useTitle'
import { toman } from '../pricing/price'
import { ENTRY } from '../wallet/FinanceDesk'
import { addDays, change, type Day, fill, jalali, months, periods, tehranToday } from './series'

const BASE = '/api/admin/finance/reports'
const SKY = 'var(--color-brand-sky)'
const VIOLET = 'var(--color-brand-violet)'
const MOSS = 'var(--color-action)'
const FA = (n: number) => n.toLocaleString('fa')

type Liability = { earnedRial: number; heldRial: number; requestedRial: number; paidOutRial: number; owedToSellersRial: number; walletDepositsRial: number }

/** 12 500 000 Toman → "۱٫۲۵ م", short enough for an axis. */
function compact(rial: number): string {
  const t = Math.abs(rial) / 10
  const sign = rial < 0 ? '−' : ''
  if (t >= 1e9) return `${sign}${FA(Math.round(t / 1e7) / 100)} میلیارد`
  if (t >= 1e6) return `${sign}${FA(Math.round(t / 1e4) / 100)} م`
  if (t >= 1e3) return `${sign}${FA(Math.round(t / 10) / 100)} هزار`
  return `${sign}${FA(t)}`
}

const dayLabel = (day: string) => {
  const j = jalali(day)
  return `${FA(j.m)}/${FA(j.d)}`
}

/** Finance panel for the site owner: totals, charts and tables, all read from the ledger. */
export function FinanceReports() {
  useTitle('گزارش مالی')
  const daily = useLoad<Day[]>(`${BASE}/daily`)
  const liability = useLoad<Liability>(`${BASE}/liability`)
  if (!daily.data || !liability.data) return <LoadState status={[daily, liability].find((l) => !l.data)?.status} />
  return (
    <section className="flex w-full max-w-5xl flex-col gap-8 text-start">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-xl font-bold">گزارش مالی</h2>
        <Link className="link" to="/admin/finance">امور مالی (برداشت‌ها و بازپرداخت)</Link>
      </div>
      <Cards rows={daily.data} />
      <Debt data={liability.data} />
      <Charts rows={daily.data} />
      <Tables />
      <p className="text-sm opacity-80">
        همه‌ی عددها از دفتر کل خوانده می‌شود و روزها به وقت تهران است. «سهم سایت» کمیسیون پس از کسر بازپرداخت‌هاست و
        هزینه‌ها در آن نیست.
      </p>
      <Link className="link self-start" to="/admin">بازگشت به پنل مدیریت</Link>
    </section>
  )
}

function Delta({ now, before }: { now: number; before: number }) {
  const pct = change(now, before)
  if (pct === null) return <span className="opacity-60">—</span>
  return <span className="text-sm" dir="ltr">{pct > 0 ? '▲' : pct < 0 ? '▼' : '■'} {FA(Math.abs(pct))}٪</span>
}

function Cards({ rows }: { rows: Day[] }) {
  const list = periods(rows, tehranToday())
  const lines = [
    ['فروش ناخالص', 'grossRial'], ['بازپرداخت', 'refundRial'],
    ['سهم سایت (خالص)', 'platformRial'], ['سهم استادان (خالص)', 'sellerRial'],
  ] as const
  return (
    <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
      {list.map((p) => (
        <div key={p.label} className="flex flex-col gap-2 rounded-2xl border border-brand-moss/25 p-3">
          <h3 className="font-bold">{p.label}</h3>
          <span className="text-sm opacity-80">{FA(p.now.orders)} سفارش</span>
          {lines.map(([name, key]) => (
            <div key={key} className="flex flex-col">
              <span className="text-sm opacity-80">{name}</span>
              <span className="flex flex-wrap items-baseline justify-between gap-2">
                <strong>{toman(p.now[key])}</strong>
                <Delta now={p.now[key]} before={p.before[key]} />
              </span>
            </div>
          ))}
        </div>
      ))}
    </div>
  )
}

function Debt({ data }: { data: Liability }) {
  const tiles: [string, number, string][] = [
    ['بدهی به استادان', data.owedToSellersRial, 'درآمد ثبت‌شده منهای برداشت‌های پرداخت‌شده'],
    ['نگه‌داشته (هنوز آزاد نشده)', data.heldRial, 'بخشی از بدهی که مهلتش نرسیده'],
    ['درخواست برداشت در صف', data.requestedRial, 'منتظر واریز'],
    ['مانده‌ی کیف واریزی کاربران', data.walletDepositsRial, 'بازپرداخت‌ها و شارژهای خرج‌نشده'],
    ['پرداخت‌شده به استادان', data.paidOutRial, 'از ابتدا تا امروز'],
  ]
  return (
    <div className="flex flex-col gap-3">
      <h3 className="font-bold">تعهدات سایت</h3>
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {tiles.map(([name, value, hint]) => (
          <div key={name} className="flex flex-col rounded-2xl border border-brand-moss/25 p-3">
            <span className="text-sm opacity-80">{name}</span>
            <strong className="text-lg">{toman(value)}</strong>
            <span className="text-sm opacity-70">{hint}</span>
          </div>
        ))}
      </div>
    </div>
  )
}

function Chart({ title, series, children }: { title: string; series: Series[]; children: ReactNode }) {
  return (
    <figure className="flex flex-col gap-2 rounded-2xl border border-brand-moss/25 p-3">
      <figcaption className="font-bold">{title}</figcaption>
      <Legend series={series} />
      {children}
    </figure>
  )
}

function Charts({ rows }: { rows: Day[] }) {
  const today = tehranToday()
  const [span, setSpan] = useState(7)
  const recent = fill(rows, addDays(today, -(span - 1)), today)
  const monthly = months(rows, today)
  const labels = monthly.map((m) => m.label)
  const salesSeries: Series[] = [{ name: 'فروش ناخالص', color: SKY, values: recent.map((d) => d.grossRial) }]
  const trend: Series[] = [
    { name: 'فروش ناخالص', color: SKY, values: monthly.map((m) => m.grossRial) },
    { name: 'سهم سایت', color: MOSS, values: monthly.map((m) => m.platformRial) },
  ]
  const split: Series[] = [
    { name: 'سهم سایت', color: MOSS, values: monthly.map((m) => m.platformRial) },
    { name: 'سهم استادان', color: VIOLET, values: monthly.map((m) => m.sellerRial) },
  ]
  const refunds: Series[] = [{ name: 'بازپرداخت', color: VIOLET, values: monthly.map((m) => m.refundRial) }]
  const percent = monthly.map((m) => (m.grossRial === 0 ? '—' : `${FA(Math.round((m.refundRial / m.grossRial) * 100))}٪ از فروش`))
  return (
    <div className="grid gap-4 lg:grid-cols-2">
      <Chart title={`فروش روزانه، ${FA(span)} روز اخیر`} series={salesSeries}>
        <div className="flex gap-2">
          {[7, 30].map((n) => (
            <button key={n} type="button" aria-pressed={span === n} onClick={() => setSpan(n)}
              className={`link ${span === n ? 'font-bold underline' : ''}`}>{FA(n)} روز</button>
          ))}
        </div>
        <BarChart title="فروش روزانه" labels={recent.map((d) => dayLabel(d.day))} series={salesSeries} format={compact}
          notes={recent.map((d) => `${FA(d.orders)} سفارش`)} />
      </Chart>
      <Chart title="روند ماهانه، ۱۲ ماه اخیر" series={trend}>
        <LineChart title="روند ماهانه فروش و سهم سایت" labels={labels} series={trend} format={compact} />
      </Chart>
      <Chart title="سهم سایت و استادان در هر ماه" series={split}>
        <BarChart title="تفکیک سهم‌ها" labels={labels} series={split} stacked format={compact} />
      </Chart>
      <Chart title="بازپرداخت‌ها در هر ماه" series={refunds}>
        <BarChart title="بازپرداخت ماهانه" labels={labels} series={refunds} format={compact} notes={percent} />
        <p className="text-sm opacity-80">این ماه: {percent[percent.length - 1]}</p>
      </Chart>
    </div>
  )
}

// ---- Tables

type Column<T> = { head: string; cell: (row: T) => ReactNode; csv: (row: T) => string | number; total?: (rows: T[]) => number }

const when = (iso: string | null) => (iso ? new Date(iso).toLocaleString('fa-IR') : '—')
const phone = (value: string | null) => <bdi dir="ltr">{value ?? '—'}</bdi>
const money = (rial: number) => toman(rial)
const sumOf = <T,>(rows: T[], pick: (row: T) => number) => rows.reduce((s, r) => s + pick(r), 0)

function csvText<T>(columns: Column<T>[], rows: T[]) {
  const quote = (v: string | number) => `"${String(v).replaceAll('"', '""')}"`
  return [columns.map((c) => quote(c.head)), ...rows.map((r) => columns.map((c) => quote(c.csv(r))))].map((l) => l.join(',')).join('\r\n')
}

function download(name: string, text: string) {
  const link = document.createElement('a')
  link.href = URL.createObjectURL(new Blob(['\uFEFF' + text], { type: 'text/csv;charset=utf-8' }))
  link.download = name
  link.click()
  URL.revokeObjectURL(link.href)
}

function DataTable<T>({ name, columns, rows }: { name: string; columns: Column<T>[]; rows: T[] }) {
  const totals = columns.some((c) => c.total)
  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="text-sm opacity-80">{FA(rows.length)} ردیف{rows.length >= 500 && ' (۵۰۰ مورد آخر؛ بازه را کوچک‌تر کنید)'}</span>
        <button type="button" className="link" disabled={rows.length === 0}
          onClick={() => download(`${name}.csv`, csvText(columns, rows))}>دریافت CSV</button>
      </div>
      {rows.length === 0 ? <p>موردی نیست.</p> : (
        <div className="overflow-x-auto">
          <table className="w-full border-collapse text-sm">
            <thead>
              <tr className="border-b text-start">{columns.map((c) => <th key={c.head} className="p-2">{c.head}</th>)}</tr>
            </thead>
            <tbody>
              {rows.map((row, i) => (
                <tr key={i} className="border-b border-brand-moss/15">
                  {columns.map((c) => <td key={c.head} className="p-2">{c.cell(row)}</td>)}
                </tr>
              ))}
            </tbody>
            {totals && (
              <tfoot>
                <tr className="font-bold">
                  {columns.map((c, i) => <td key={c.head} className="p-2">{c.total ? money(c.total(rows)) : i === 0 ? 'جمع' : ''}</td>)}
                </tr>
              </tfoot>
            )}
          </table>
        </div>
      )}
    </div>
  )
}

type Order = { orderId: string; paidAt: string; courseTitle: string; buyerPhone: string; sellerPhone: string; amountRial: number; sellerShareRial: number; platformShareRial: number; refunded: boolean }
type Refund = { orderId: string; createdAt: string; courseTitle: string; buyerPhone: string | null; amountRial: number }
type Withdrawal = { id: string; phone: string | null; amountRial: number; status: string; reference: string | null; createdAt: string; decidedAt: string | null }
type Ledger = { id: string; createdAt: string; type: string; orderId: string | null; phone: string | null; amountRial: number }
type Seller = { accountId: string; phone: string | null; earnedRial: number; heldRial: number; requestedRial: number; paidOutRial: number; availableRial: number }

const WITHDRAWAL = { REQUESTED: 'در صف', PAID: 'پرداخت‌شده', REJECTED: 'ردشده' } as Record<string, string>

const ORDER_COLUMNS: Column<Order>[] = [
  { head: 'تاریخ پرداخت', cell: (r) => when(r.paidAt), csv: (r) => r.paidAt },
  { head: 'دوره', cell: (r) => r.courseTitle, csv: (r) => r.courseTitle },
  { head: 'خریدار', cell: (r) => phone(r.buyerPhone), csv: (r) => r.buyerPhone },
  { head: 'استاد', cell: (r) => phone(r.sellerPhone), csv: (r) => r.sellerPhone },
  { head: 'مبلغ', cell: (r) => money(r.amountRial), csv: (r) => r.amountRial / 10, total: (rows) => sumOf(rows, (r) => r.amountRial) },
  { head: 'سهم استاد', cell: (r) => money(r.sellerShareRial), csv: (r) => r.sellerShareRial / 10, total: (rows) => sumOf(rows, (r) => r.sellerShareRial) },
  { head: 'سهم سایت', cell: (r) => money(r.platformShareRial), csv: (r) => r.platformShareRial / 10, total: (rows) => sumOf(rows, (r) => r.platformShareRial) },
  { head: 'وضعیت', cell: (r) => (r.refunded ? 'بازپرداخت‌شده' : 'پرداخت‌شده'), csv: (r) => (r.refunded ? 'REFUNDED' : 'PAID') },
]
const REFUND_COLUMNS: Column<Refund>[] = [
  { head: 'تاریخ', cell: (r) => when(r.createdAt), csv: (r) => r.createdAt },
  { head: 'دوره', cell: (r) => r.courseTitle, csv: (r) => r.courseTitle },
  { head: 'خریدار', cell: (r) => phone(r.buyerPhone), csv: (r) => r.buyerPhone ?? '' },
  { head: 'مبلغ', cell: (r) => money(r.amountRial), csv: (r) => r.amountRial / 10, total: (rows) => sumOf(rows, (r) => r.amountRial) },
]
const WITHDRAWAL_COLUMNS: Column<Withdrawal>[] = [
  { head: 'تاریخ درخواست', cell: (r) => when(r.createdAt), csv: (r) => r.createdAt },
  { head: 'استاد', cell: (r) => phone(r.phone), csv: (r) => r.phone ?? '' },
  { head: 'مبلغ', cell: (r) => money(r.amountRial), csv: (r) => r.amountRial / 10, total: (rows) => sumOf(rows, (r) => r.amountRial) },
  { head: 'وضعیت', cell: (r) => WITHDRAWAL[r.status] ?? r.status, csv: (r) => r.status },
  { head: 'تاریخ تصمیم', cell: (r) => when(r.decidedAt), csv: (r) => r.decidedAt ?? '' },
  { head: 'پیگیری یا دلیل', cell: (r) => r.reference ?? '—', csv: (r) => r.reference ?? '' },
]
const LEDGER_COLUMNS: Column<Ledger>[] = [
  { head: 'زمان', cell: (r) => when(r.createdAt), csv: (r) => r.createdAt },
  { head: 'نوع', cell: (r) => ENTRY[r.type] ?? r.type, csv: (r) => r.type },
  { head: 'کاربر', cell: (r) => phone(r.phone), csv: (r) => r.phone ?? '' },
  { head: 'سفارش', cell: (r) => <bdi dir="ltr">{r.orderId?.slice(0, 8) ?? '—'}</bdi>, csv: (r) => r.orderId ?? '' },
  { head: 'مبلغ', cell: (r) => <bdi dir="ltr">{money(r.amountRial)}</bdi>, csv: (r) => r.amountRial / 10 },
]
const SELLER_COLUMNS: Column<Seller>[] = [
  { head: 'استاد', cell: (r) => phone(r.phone), csv: (r) => r.phone ?? '' },
  { head: 'کل درآمد', cell: (r) => money(r.earnedRial), csv: (r) => r.earnedRial / 10, total: (rows) => sumOf(rows, (r) => r.earnedRial) },
  { head: 'نگه‌داشته', cell: (r) => money(r.heldRial), csv: (r) => r.heldRial / 10, total: (rows) => sumOf(rows, (r) => r.heldRial) },
  { head: 'در صف برداشت', cell: (r) => money(r.requestedRial), csv: (r) => r.requestedRial / 10, total: (rows) => sumOf(rows, (r) => r.requestedRial) },
  { head: 'پرداخت‌شده', cell: (r) => money(r.paidOutRial), csv: (r) => r.paidOutRial / 10, total: (rows) => sumOf(rows, (r) => r.paidOutRial) },
  { head: 'قابل برداشت', cell: (r) => money(r.availableRial), csv: (r) => r.availableRial / 10, total: (rows) => sumOf(rows, (r) => r.availableRial) },
]

const TABS = [['orders', 'سفارش‌ها'], ['refunds', 'بازپرداخت‌ها'], ['withdrawals', 'برداشت‌ها'], ['ledger', 'دفتر کل'], ['sellers', 'مانده‌ی استادان']] as const
type Tab = (typeof TABS)[number][0]

function Tables() {
  const [tab, setTab] = useState<Tab>('orders')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [status, setStatus] = useState('')
  const [type, setType] = useState('')
  const filters = tab === 'sellers' ? {} : { ...(from && { from }), ...(to && { to }), ...(['orders', 'withdrawals'].includes(tab) && status && { status }), ...(tab === 'ledger' && type && { type }) }
  const url = `${BASE}/${tab}?${new URLSearchParams(filters)}`
  const load = useLoad<unknown[]>(url)
  const ready = load.url === url && load.data
  return (
    <div className="flex flex-col gap-3">
      <div role="tablist" className="flex flex-wrap gap-2">
        {TABS.map(([id, label]) => (
          <button key={id} role="tab" type="button" aria-selected={tab === id} onClick={() => setTab(id)}
            className={`link ${tab === id ? 'font-bold underline' : ''}`}>{label}</button>
        ))}
      </div>
      {tab !== 'sellers' && (
        <div className="flex flex-wrap items-end gap-3">
          <label className="flex flex-col text-sm">از تاریخ<input type="date" className={INPUT} value={from} onChange={(e) => setFrom(e.target.value)} /></label>
          <label className="flex flex-col text-sm">تا تاریخ<input type="date" className={INPUT} value={to} onChange={(e) => setTo(e.target.value)} /></label>
          {tab === 'orders' && (
            <label className="flex flex-col text-sm">وضعیت
              <select className={INPUT} value={status} onChange={(e) => setStatus(e.target.value)}>
                <option value="">همه</option><option value="PAID">پرداخت‌شده</option><option value="REFUNDED">بازپرداخت‌شده</option>
              </select>
            </label>
          )}
          {tab === 'withdrawals' && (
            <label className="flex flex-col text-sm">وضعیت
              <select className={INPUT} value={status} onChange={(e) => setStatus(e.target.value)}>
                <option value="">همه</option>
                {Object.entries(WITHDRAWAL).map(([id, label]) => <option key={id} value={id}>{label}</option>)}
              </select>
            </label>
          )}
          {tab === 'ledger' && (
            <label className="flex flex-col text-sm">نوع
              <select className={INPUT} value={type} onChange={(e) => setType(e.target.value)}>
                <option value="">همه</option>
                {Object.entries(ENTRY).map(([id, label]) => <option key={id} value={id}>{label}</option>)}
              </select>
            </label>
          )}
        </div>
      )}
      {!ready ? <LoadState status={load.url === url ? load.status : undefined} /> : (
        <>
          {tab === 'orders' && <DataTable name="orders" columns={ORDER_COLUMNS} rows={load.data as Order[]} />}
          {tab === 'refunds' && <DataTable name="refunds" columns={REFUND_COLUMNS} rows={load.data as Refund[]} />}
          {tab === 'withdrawals' && <DataTable name="withdrawals" columns={WITHDRAWAL_COLUMNS} rows={load.data as Withdrawal[]} />}
          {tab === 'ledger' && <DataTable name="ledger" columns={LEDGER_COLUMNS} rows={load.data as Ledger[]} />}
          {tab === 'sellers' && <DataTable name="sellers" columns={SELLER_COLUMNS} rows={load.data as Seller[]} />}
        </>
      )}
    </div>
  )
}
