import { send } from '../../shared/api'
import { showToast } from '../../shared/toast'

const ACTIONS = {
  trash: {
    method: 'DELETE',
    path: '',
    confirm: (title: string) => `دوره «${title}» به سطل زباله منتقل شود؟`,
    done: 'به سطل منتقل شد. برای حذف دائمی به سطل بروید',
  },
  archive: {
    method: 'POST',
    path: '/archive',
    confirm: (title: string) => `دوره «${title}» بایگانی شود؟ دیگر در فهرست دیده نمی‌شود و هر وقت بخواهید برمی‌گردد.`,
    done: 'دوره بایگانی شد',
  },
  unarchive: { method: 'POST', path: '/unarchive', confirm: null, done: 'دوره از بایگانی خارج شد' },
} as const

/** What an owner can do to hide or bring back their course. Returns an error message, '' on success, null if cancelled. */
export async function changeVisibility(action: keyof typeof ACTIONS, id: string, title: string) {
  const { method, path, confirm, done } = ACTIONS[action]
  if (confirm && !window.confirm(confirm(title))) return null
  try {
    const response = await send(method, `/api/courses/${id}${path}`)
    if (response.status !== 204) return 'انجام نشد. صفحه را دوباره بارگذاری کنید.'
    showToast(done)
    return ''
  } catch {
    return 'ارتباط با سرور برقرار نشد.'
  }
}
