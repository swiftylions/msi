import { INPUT } from '../../shared/styles'
import { TopicPicker } from './TopicPicker'
import { type CourseDetails, FIELD_LABEL, LEVEL_LABEL, TIER_LABEL, TYPE_LABEL } from './types'

type Props = { value: CourseDetails; onChange: (value: CourseDetails) => void }

const options = (labels: Record<string, string>) =>
  Object.entries(labels).map(([key, label]) => <option key={key} value={key}>{label}</option>)

const binder = ({ value, onChange }: Props) => (name: 'title' | 'type' | 'level' | 'description') => ({
  className: INPUT,
  value: value[name],
  onChange: (e: { target: { value: string } }) => onChange({ ...value, [name]: e.target.value }),
})

export function BasicFields(props: Props) {
  const field = binder(props)
  return (
    <>
      <label>عنوان دوره<input required maxLength={120} {...field('title')} /></label>
      <label>نوع دوره<select {...field('type')}>{options(TYPE_LABEL)}</select></label>
      <label>سطح<select {...field('level')}>{options(LEVEL_LABEL)}</select></label>
      <label>
        رده‌ی دوره (پیشنهاد شما؛ ادمین نهایی می‌کند)
        <select className={INPUT} value={props.value.tier ?? ''}
          onChange={(e) => props.onChange({ ...props.value, tier: (e.target.value || null) as CourseDetails['tier'] })}>
          <option value="">انتخاب کنید</option>
          {options(TIER_LABEL)}
        </select>
      </label>
    </>
  )
}

/** One item per line; the server drops blank lines. */
function ListField({ value, onChange, name }: Props & { name: 'outcomes' | 'requirements' | 'audience' }) {
  return (
    <label>
      {FIELD_LABEL[name]}
      <textarea className={INPUT} rows={4} maxLength={2000} value={value[name].join('\n')}
        onChange={(e) => onChange({ ...value, [name]: e.target.value.split('\n') })} />
      <span className="text-sm opacity-70">هر مورد در یک خط؛ حداکثر ۱۰ مورد و هر مورد ۲۰۰ نویسه (اختیاری)</span>
    </label>
  )
}

export function AboutFields(props: Props) {
  const field = binder(props)
  return (
    <>
      <label>توضیحات<textarea rows={8} maxLength={5000} {...field('description')} /></label>
      <TopicPicker value={props.value.topics} onChange={(topics) => props.onChange({ ...props.value, topics })} />
      <ListField {...props} name="outcomes" />
      <ListField {...props} name="requirements" />
      <ListField {...props} name="audience" />
    </>
  )
}

/** Everything on one screen, for the reviewer's corrections. */
export function CourseFields(props: Props) {
  return (
    <>
      <BasicFields {...props} />
      <AboutFields {...props} />
    </>
  )
}
