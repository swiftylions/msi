import { INPUT } from '../../shared/styles'
import { type CourseDetails, LEVEL_LABEL, TYPE_LABEL } from './types'

export const EMPTY_COURSE: CourseDetails = {
  title: '',
  topic: '',
  type: 'SHORT',
  level: 'BEGINNER',
  description: '',
}

export function CourseFields({ value, onChange }: {
  value: CourseDetails
  onChange: (value: CourseDetails) => void
}) {
  const field = (name: keyof CourseDetails) => ({
    className: INPUT,
    value: value[name],
    onChange: (e: { target: { value: string } }) => onChange({ ...value, [name]: e.target.value }),
  })
  const options = (labels: Record<string, string>) =>
    Object.entries(labels).map(([key, label]) => <option key={key} value={key}>{label}</option>)

  return (
    <>
      <label>عنوان دوره<input required maxLength={120} {...field('title')} /></label>
      <label>موضوع<input required maxLength={60} {...field('topic')} /></label>
      <label>نوع دوره<select {...field('type')}>{options(TYPE_LABEL)}</select></label>
      <label>سطح<select {...field('level')}>{options(LEVEL_LABEL)}</select></label>
      <label>توضیحات<textarea rows={6} maxLength={5000} {...field('description')} /></label>
    </>
  )
}
