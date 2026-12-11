import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, errorCode, messageFor } from '../api/client'
import { Alert, Button, Card, Field, Input } from '../components/ui'
import { useAuth } from '../lib/auth'
import { loginWithPasskey, passkeysSupported } from '../lib/webauthn'

export function LoginPage() {
  const { refresh } = useAuth()
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [totpCode, setTotpCode] = useState('')
  const [needsTotp, setNeedsTotp] = useState(false)
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(undefined)
    const { error: err, response } = await api.POST('/api/v1/auth/login', {
      body: { email, password, totpCode: needsTotp ? totpCode : undefined },
    })
    setBusy(false)
    if (response.ok) {
      await refresh()
      navigate('/')
      return
    }
    const code = errorCode(err, response)
    if (code === 'TOTP_REQUIRED') {
      setNeedsTotp(true)
    } else {
      setError(messageFor(code))
    }
  }

  async function passkey() {
    setError(undefined)
    try {
      await loginWithPasskey()
      await refresh()
      navigate('/')
    } catch {
      setError('Anmeldung mit Passkey fehlgeschlagen.')
    }
  }

  return (
    <div className="mx-auto max-w-sm space-y-4 pt-16">
      <h1 className="text-2xl font-semibold">Anmelden</h1>
      <Card>
        <form onSubmit={submit} className="space-y-4">
          <Field label="E-Mail">
            <Input type="email" autoComplete="username webauthn" required value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <Field label="Passwort">
            <Input type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
          </Field>
          {needsTotp && (
            <Field label="Code aus der Authenticator-App">
              <Input inputMode="numeric" pattern="\d{6}" autoComplete="one-time-code" autoFocus required value={totpCode} onChange={(e) => setTotpCode(e.target.value)} />
            </Field>
          )}
          {needsTotp && !error && <Alert kind="info">{messageFor('TOTP_REQUIRED')}</Alert>}
          {error && <Alert>{error}</Alert>}
          <Button type="submit" disabled={busy} className="w-full">Anmelden</Button>
        </form>
        {passkeysSupported() && (
          <div className="mt-4 border-t border-stone-200 pt-4">
            <Button variant="secondary" className="w-full" onClick={passkey}>Mit Passkey anmelden</Button>
          </div>
        )}
      </Card>
      <p className="text-sm text-stone-600">
        Noch kein Konto? <Link className="text-brand-700 underline" to="/registrieren">Registrieren</Link>
      </p>
    </div>
  )
}
