/**
 * A course's public address is /username/courses/number, never its id. A course whose owner has no username
 * yet has no such address; /courses/:id then sends whoever follows it to the right place once it has one.
 */
export function courseUrl(c: { id: string; number?: number; instructor?: { username: string } | null }) {
  return c.instructor && c.number ? `/${c.instructor.username}/courses/${c.number}` : `/courses/${c.id}`
}
