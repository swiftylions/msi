import { expect, test } from 'vitest'
import { categoryValue, searchParams } from './filters'

test('keeps every chosen tier and tells a group from a subcategory', () => {
  const form = new FormData()
  form.append('q', '')
  form.append('tier', 'SILVER')
  form.append('tier', 'GOLD')
  form.append('topic', 'group:طراحی صدا و سنتز')
  const params = searchParams(form)
  expect(params.getAll('tier')).toEqual(['SILVER', 'GOLD'])
  expect(params.get('group')).toBe('طراحی صدا و سنتز')
  expect(params.has('q')).toBe(false)
  expect(categoryValue(params)).toBe('group:طراحی صدا و سنتز')
})

test('the instant filter matches title or topic, ignoring case and Arabic letters', async () => {
  const { matchesText } = await import('./filters')
  const course = { details: { title: 'میکس و مسترینگ', topics: ['Mixing'] } }
  expect(matchesText(course, 'مسترینگ')).toBe(true)
  expect(matchesText(course, 'ميكس')).toBe(true)
  expect(matchesText(course, 'mix')).toBe(true)
  expect(matchesText(course, 'پیانو')).toBe(false)
  expect(matchesText(course, '')).toBe(true)
})
