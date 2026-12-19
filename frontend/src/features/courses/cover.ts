import { csrfHeader } from '../../shared/api'

const MIN_WIDTH = 1280
const MAX_WIDTH = 1920

export const coverUrl = (courseId: string, version: string) => `/api/catalog/${courseId}/cover?v=${version}`

/** The centred 16:9 part of a picture and the size to save it at; null if that part is too small. */
export function coverCrop(width: number, height: number) {
  const w = Math.min(width, Math.floor((height * 16) / 9))
  const h = Math.min(height, Math.floor((width * 9) / 16))
  if (w < MIN_WIDTH) return null
  const outWidth = Math.min(MAX_WIDTH, Math.floor(w / 16) * 16)
  return { x: Math.floor((width - w) / 2), y: Math.floor((height - h) / 2), w, h, outWidth, outHeight: (outWidth / 16) * 9 }
}

/** Crops in the browser, so any format it can show (WebP too) arrives as a JPEG. */
async function toCover(file: File) {
  const image = await createImageBitmap(file)
  const crop = coverCrop(image.width, image.height)
  if (!crop) return null
  const canvas = document.createElement('canvas')
  canvas.width = crop.outWidth
  canvas.height = crop.outHeight
  const context = canvas.getContext('2d')!
  context.fillStyle = 'white'
  context.fillRect(0, 0, crop.outWidth, crop.outHeight)
  context.drawImage(image, crop.x, crop.y, crop.w, crop.h, 0, 0, crop.outWidth, crop.outHeight)
  return new Promise<Blob>((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('no image'))), 'image/jpeg', 0.9))
}

/** Resolves to an error message, or '' once uploaded. */
export async function uploadCover(courseId: string, file: File) {
  try {
    const cover = await toCover(file)
    if (!cover) return 'تصویر کوچک است؛ دست‌کم ۱۲۸۰×۷۲۰ لازم است.'
    const res = await fetch(`/api/courses/${courseId}/cover`, {
      method: 'PUT',
      headers: { ...(await csrfHeader()), 'Content-Type': 'image/jpeg' },
      body: cover,
    })
    return res.status === 204 ? '' : 'آپلود کاور ناموفق بود.'
  } catch {
    return 'این فایل خوانده نشد. یک تصویر JPG، PNG یا WebP انتخاب کنید.'
  }
}
