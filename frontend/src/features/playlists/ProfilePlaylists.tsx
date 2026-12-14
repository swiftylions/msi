import { Link } from 'react-router'
import { CourseCard } from '../catalog/CourseCard'
import { useLoad } from '../../shared/useLoad'
import { type Detail, playlistTitle } from './types'

export function ProfilePlaylists({ username }: { username: string }) {
  const { data } = useLoad<Detail[]>(`/api/profiles/${encodeURIComponent(username)}/playlists`)
  if (!Array.isArray(data)) return null

  return data.map((list) => (
    <section key={list.id ?? list.kind} className="flex flex-col gap-2">
      <h3 className="text-lg font-bold">
        {list.id ? <Link className="underline" to={`/playlists/${list.id}`}>{playlistTitle(list)}</Link>
          : playlistTitle(list)}
      </h3>
      <ul className="grid gap-3 sm:grid-cols-2">
        {list.courses.map((course) => <CourseCard key={course.id} course={course} />)}
      </ul>
    </section>
  ))
}
