/**
 * CSRF nach dem SPA-Muster von Spring Security: Der Server setzt das Cookie XSRF-TOKEN,
 * die App sendet den Wert im Header X-XSRF-TOKEN zurück. Das Sitzungscookie selbst ist HttpOnly.
 */
export function readCsrfToken(cookie: string = document.cookie): string | undefined {
  const match = cookie.split('; ').find((c) => c.startsWith('XSRF-TOKEN='))
  return match ? decodeURIComponent(match.substring('XSRF-TOKEN='.length)) : undefined
}

export async function ensureCsrfToken(): Promise<string> {
  const existing = readCsrfToken()
  if (existing) return existing
  await fetch('/api/v1/auth/csrf', { credentials: 'same-origin' })
  const token = readCsrfToken()
  if (!token) throw new Error('CSRF-Token fehlt')
  return token
}

/** fetch mit CSRF-Header für schreibende Anfragen. */
export async function csrfFetch(input: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  const method = (init.method ?? 'GET').toUpperCase()
  if (method !== 'GET' && method !== 'HEAD') {
    headers.set('X-XSRF-TOKEN', await ensureCsrfToken())
  }
  return fetch(input, { ...init, headers, credentials: 'same-origin' })
}
