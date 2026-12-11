import createClient, { type Middleware } from 'openapi-fetch'
import type { components, paths } from './schema'
import { ensureCsrfToken } from '../lib/csrf'

export type Schemas = components['schemas']
export type Role = NonNullable<Schemas['BookRow']['myRole']>
export type RepresentationType = Schemas['CreateBookRequest']['representationType']

const csrf: Middleware = {
  async onRequest({ request }) {
    if (request.method !== 'GET' && request.method !== 'HEAD') {
      request.headers.set('X-XSRF-TOKEN', await ensureCsrfToken())
    }
    return request
  },
}

/** Typisierter Client, erzeugt aus der OpenAPI-Spezifikation des Backends (pnpm gen:api). */
export const api = createClient<paths>({ baseUrl: '', credentials: 'same-origin' })
api.use(csrf)

/** Fehlercode aus der Antwort ({"code": "..."}), sonst der HTTP-Status. */
export function errorCode(error: unknown, response: Response): string {
  if (error && typeof error === 'object' && 'code' in error && typeof error.code === 'string') {
    return error.code
  }
  return `HTTP_${response.status}`
}

const messages: Record<string, string> = {
  INVALID_CREDENTIALS: 'E-Mail, Passwort oder Code stimmen nicht.',
  TOTP_REQUIRED: 'Bitte den 6-stelligen Code aus der Authenticator-App eingeben.',
  RATE_LIMITED: 'Zu viele Versuche. Bitte in 15 Minuten erneut versuchen.',
  EMAIL_TAKEN: 'Für diese E-Mail-Adresse besteht bereits ein Konto.',
  VALIDATION_FAILED: 'Bitte die Eingaben prüfen. Das Passwort braucht mindestens 12 Zeichen.',
  SECOND_FACTOR_REQUIRED: 'Verwalter brauchen einen zweiten Faktor. Bitte zuerst unter „Sicherheit“ TOTP oder einen Passkey einrichten.',
  USER_NOT_FOUND: 'Zu dieser E-Mail-Adresse gibt es kein Konto. Die Person muss sich zuerst registrieren.',
  ALREADY_MEMBER: 'Diese Person ist bereits Mitglied.',
  ROLE_NOT_ALLOWED: 'Dafür fehlt die Berechtigung.',
  TOTP_INVALID: 'Der Code stimmt nicht. Bitte den aktuellen Code eingeben.',
  BOOK_NOT_FOUND: 'Buch nicht gefunden.',
}

export function messageFor(code: string): string {
  return messages[code] ?? `Fehler: ${code}`
}

export const roleLabels: Record<Role, string> = {
  VERWALTER: 'Verwalter',
  MITWIRKEND: 'Mitwirkend',
  LESEND: 'Lesend',
  BETREUTER: 'Betreute Person',
}

export const representationLabels: Record<RepresentationType, string> = {
  BEFREIT: 'Befreite Betreuung',
  NICHT_BEFREIT: 'Nicht befreite Betreuung',
  VOLLMACHT: 'Vorsorgevollmacht',
}
