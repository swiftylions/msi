import { type ClipboardEvent, type KeyboardEvent, useEffect, useRef } from 'react'

const toAscii = (text: string) => text.replace(/[۰-۹٠-٩]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩'.indexOf(d) % 10))
const digitsOf = (text: string) => toAscii(text).replace(/\D/g, '')

type Props = {
  value: string
  onChange: (value: string) => void
  /** Called once when the last box is filled. */
  onComplete?: (value: string) => void
  length?: number
  disabled?: boolean
  label: string
}

/**
 * One box per digit, joined together. Typing moves forward; clearing a box moves back to the one before it.
 * A whole code can arrive at once (paste, or the phone filling it from the SMS): it is spread over the boxes.
 * The first box carries autocomplete="one-time-code", which is what makes iOS and Android offer the code.
 */
export function OtpInput({ value, onChange, onComplete, length = 5, disabled, label }: Props) {
  const boxes = useRef<Array<HTMLInputElement | null>>([])
  const digits = Array.from({ length }, (_, i) => value[i] ?? '')

  useEffect(() => {
    boxes.current[0]?.focus()
  }, [])

  function update(next: string[], focus: number) {
    const joined = next.join('').slice(0, length)
    onChange(joined)
    boxes.current[Math.max(0, Math.min(focus, length - 1))]?.focus()
    if (joined.length === length && next.every(Boolean)) onComplete?.(joined)
  }

  // Digits are kept at their own place; an empty box in the middle stays empty.
  function put(index: number, typed: string) {
    const entered = digitsOf(typed)
    if (!entered) return
    const next = [...digits]
    let at = index
    for (const d of entered) {
      if (at >= length) break
      next[at++] = d
    }
    update(next, at)
  }

  function onKeyDown(index: number, event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === 'Backspace') {
      event.preventDefault()
      const next = [...digits]
      if (next[index]) {
        next[index] = ''
        update(next, index - 1)
      } else if (index > 0) {
        next[index - 1] = ''
        update(next, index - 1)
      }
    } else if (event.key === 'ArrowLeft') {
      event.preventDefault()
      boxes.current[Math.max(0, index - 1)]?.focus()
    } else if (event.key === 'ArrowRight') {
      event.preventDefault()
      boxes.current[Math.min(length - 1, index + 1)]?.focus()
    }
  }

  function onPaste(index: number, event: ClipboardEvent<HTMLInputElement>) {
    event.preventDefault()
    put(index, event.clipboardData.getData('text'))
  }

  return (
    <div role="group" aria-label={label} dir="ltr" className="flex justify-center gap-2">
      {digits.map((digit, i) => (
        <input key={i} ref={(el) => { boxes.current[i] = el }}
          className="h-12 w-11 rounded-xl border border-brand-moss/40 bg-white text-center text-xl font-bold focus:border-action focus:outline-none focus:ring-2 focus:ring-action/40 disabled:opacity-50"
          type="text" inputMode="numeric" pattern="[0-9]*" disabled={disabled}
          autoComplete={i === 0 ? 'one-time-code' : 'off'} name={i === 0 ? 'otp' : undefined}
          aria-label={`${label} ${i + 1}`} value={digit}
          onChange={(e) => put(i, e.target.value)} onKeyDown={(e) => onKeyDown(i, e)}
          onPaste={(e) => onPaste(i, e)} onFocus={(e) => e.target.select()} />
      ))}
    </div>
  )
}

/** Chrome on Android can hand over the code from the SMS (WebOTP, needs the "@domain #code" last line). */
export function useWebOtp(active: boolean, onCode: (code: string) => void) {
  const callback = useRef(onCode)
  callback.current = onCode
  useEffect(() => {
    if (!active || typeof window === 'undefined' || !('OTPCredential' in window)) return
    const controller = new AbortController()
    const options = { otp: { transport: ['sms'] }, signal: controller.signal } as CredentialRequestOptions
    navigator.credentials.get(options)
      .then((credential) => {
        const code = (credential as (Credential & { code?: string }) | null)?.code
        if (code) callback.current(code)
      })
      .catch(() => undefined)
    return () => controller.abort()
  }, [active])
}
