import { csrfHeader } from '../../shared/api'

/** XMLHttpRequest, because fetch cannot report upload progress. Resolves to the status. */
export async function uploadVideo(url: string, file: File, onProgress: (percent: number) => void) {
  const headers = { ...(await csrfHeader()), 'Content-Type': 'video/mp4' }
  return new Promise<number>((resolve) => {
    const xhr = new XMLHttpRequest()
    xhr.open('PUT', `${url}?name=${encodeURIComponent(file.name)}`)
    Object.entries(headers).forEach(([name, value]) => xhr.setRequestHeader(name, value))
    xhr.upload.onprogress = (e) => e.lengthComputable && onProgress(Math.round((e.loaded / e.total) * 100))
    xhr.onload = () => resolve(xhr.status)
    xhr.onerror = () => resolve(0)
    xhr.send(file)
  })
}
