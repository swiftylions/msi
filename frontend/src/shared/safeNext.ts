/** Where to go after signing in. Only a path on this site: never another address. */
export function safeNext(value: string | null): string | null {
  return value && /^\/(?![/\\])/.test(value) ? value : null
}
