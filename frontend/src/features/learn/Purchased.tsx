import { Link } from 'react-router'
import { LoadState } from '../../shared/LoadState'
import { useLoad } from '../../shared/useLoad'

type Owned = { id: string; title: string; cover: string | null; percent: number }

export function Purchased() {
  const { data, status } = useLoad<Owned[]>('/api/learn')
  if (!data) return <LoadState status={status} />

  return (
    <section className="flex w-full max-w-md flex-col gap-4 text-start">
      <h2 className="text-xl font-bold">دوره‌های خریداری‌شده</h2>
      {data.length === 0 && <p>هنوز به دوره‌ای دسترسی ندارید.</p>}
      <ul className="flex flex-col gap-3">
        {data.map((course) => (
          <li key={course.id} className="overflow-hidden rounded-lg border border-brand-moss/20">
            <Link to={`/learn/${course.id}`} className="flex flex-col gap-2">
              {course.cover && (
                <img className="aspect-video w-full object-cover" alt=""
                  src={`/api/learn/${course.id}/cover?v=${course.cover}`} />
              )}
              <span className="px-3 font-bold">{course.title}</span>
              <span className="flex items-center gap-2 px-3 pb-3 text-sm">
                <progress className="flex-1" max={100} value={course.percent} />
                {course.percent.toLocaleString('fa')}٪
              </span>
            </Link>
          </li>
        ))}
      </ul>
      <Link className="underline" to="/account">بازگشت به حساب</Link>
    </section>
  )
}
