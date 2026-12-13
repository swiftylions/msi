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
