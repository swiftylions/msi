// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { LegacyCoursePage } from './CoursePage'
import { courseUrl } from './courseUrl'

afterEach(() => { cleanup(); vi.unstubAllGlobals() })

test('the address is /username/courses/number, the id only when there is no username', () => {
  expect(courseUrl({ id: 'x', number: 3, instructor: { username: 'sara' } })).toBe('/sara/courses/3')
  expect(courseUrl({ id: 'x', number: 3, instructor: null })).toBe('/courses/x')
})

function Where() {
  return <p data-testid="where">{useLocation().pathname}</p>
}

test('an old /courses/:id link goes on to the new address', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => ({
    status: 200, ok: true,
    json: async () => ({ id: 'c-1', number: 2, instructor: { username: 'sara', displayName: 'S' } }),
  })))
  render(
    <MemoryRouter initialEntries={['/courses/c-1']}>
      <Routes>
        <Route path="/courses/:id" element={<LegacyCoursePage />} />
        <Route path="/:username/courses/:number" element={<Where />} />
      </Routes>
    </MemoryRouter>)
  expect((await screen.findByTestId('where')).textContent).toBe('/sara/courses/2')
})
