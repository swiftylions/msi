// @vitest-environment jsdom
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { LoadState } from './LoadState'
import { safeNext } from './safeNext'

afterEach(cleanup)

test('only a path on this site is followed after sign-in', () => {
  expect(safeNext('/account/wallet?x=1')).toBe('/account/wallet?x=1')
  expect(safeNext('//evil.example')).toBeNull()
  expect(safeNext('/\\evil.example')).toBeNull()
  expect(safeNext('https://evil.example')).toBeNull()
  expect(safeNext(null)).toBeNull()
})

test('a page that needs sign-in links to it and returns here afterwards', () => {
  window.history.pushState({}, '', '/account/wallet')
  render(<LoadState status={401} />)
  expect(screen.getByRole('link', { name: 'ورود' }).getAttribute('href')).toBe('/account?next=%2Faccount%2Fwallet')
})
