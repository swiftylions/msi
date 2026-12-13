// @vitest-environment jsdom
import { act, cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, test } from 'vitest'
import { ToastHost } from './ToastHost'
import { showToast } from './toast'

afterEach(cleanup)

test('displays the trash and permanent-delete success messages', () => {
  render(<ToastHost />)
  act(() => showToast('به سطل منتقل شد. برای حذف دائمی به سطل بروید'))
  expect(screen.getByRole('status').textContent).toContain('به سطل منتقل شد. برای حذف دائمی به سطل بروید')

  act(() => showToast('به طور کامل حذف شد'))
  expect(screen.getByRole('status').textContent).toContain('به طور کامل حذف شد')
})
