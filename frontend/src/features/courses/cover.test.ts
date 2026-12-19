import { describe, expect, it } from 'vitest'
import { coverCrop } from './cover'

describe('coverCrop', () => {
  it('cuts the sides of a wide picture and the top and bottom of a tall one', () => {
    expect(coverCrop(3000, 1080)).toMatchObject({ x: 540, y: 0, w: 1920, h: 1080, outWidth: 1920, outHeight: 1080 })
    expect(coverCrop(1280, 1280)).toMatchObject({ x: 0, y: 280, w: 1280, h: 720, outWidth: 1280, outHeight: 720 })
  })

  it('shrinks large pictures and refuses small ones', () => {
    expect(coverCrop(6000, 4000)).toMatchObject({ outWidth: 1920, outHeight: 1080 })
    expect(coverCrop(1279, 2000)).toBeNull()
    expect(coverCrop(2000, 719)).toBeNull()
  })
})
