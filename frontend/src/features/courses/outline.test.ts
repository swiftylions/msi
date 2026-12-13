import { describe, expect, it } from 'vitest'
import { flatten, move, regroup } from './outline'
import type { Chapter } from './types'

const lesson = (id: string) => ({ id, title: id, videoName: null, videoBytes: null, durationSeconds: null, preview: false })
const outline: Chapter[] = [
  { id: 'A', title: 'A', lessons: [lesson('1'), lesson('2')] },
  { id: 'B', title: 'B', lessons: [lesson('3')] },
]
const ids = (chapters: Chapter[]) => chapters.map((c) => [c.id, ...c.lessons.map((l) => l.id)])
const drag = (active: string, over: string) => ids(regroup(move(flatten(outline), active, over)))

describe('dragging a lesson', () => {
  it('reorders inside a chapter and moves into another one', () => {
    expect(drag('2', '1')).toEqual([['A', '2', '1'], ['B', '3']])
    expect(drag('1', '3')).toEqual([['A', '2'], ['B', '3', '1']])
    // Upwards past a chapter's title goes to the end of the one before.
    expect(drag('3', 'B')).toEqual([['A', '1', '2', '3'], ['B']])
  })

  it('never ends up above the first chapter', () => {
    expect(drag('3', 'A')).toEqual([['A', '3', '1', '2'], ['B']])
  })
})
