import { useState, type FormEvent } from 'react'
import QRCode from 'qrcode'
import { api, errorCode, messageFor } from '../api/client'
import { Alert, Button, Card, Field, Input } from '../components/ui'
import { useAuth } from '../lib/auth'
import { passkeysSupported, registerPasskey } from '../lib/webauthn'

export function SecurityPage() {
  const { me, refresh } = useAuth()
  const [setup, setSetup] = useState<{ secret: string; qr: string }>()
  const [code, setCode] = useState('')
  const [message, setMessage] = useState<{ kind: 'error' | 'success'; text: string }>()
  const [label, setLabel] = useState('Mein Gerät')

  async function startTotp() {
    setMessage(undefined)
    const { data, error, response } = await api.POST('/api/v1/me/totp/setup')
    if (!response.ok || !data?.secret || !data.otpauthUri) {
      setMessage({ kind: 'error', text: messageFor(errorCode(error, response)) })
      return
    }
    setSetup({ secret: data.secret, qr: await QRCode.toDataURL(data.otpauthUri, { margin: 1, width: 200 }) })
  }

  async function enableTotp(e: FormEvent) {
    e.preventDefault()
    const { error, response } = await api.POST('/api/v1/me/totp/enable', { body: { code } })
    if (!response.ok) {
      setMessage({ kind: 'error', text: messageFor(errorCode(error, response)) })
      return
    }
    setSetup(undefined)
    setCode('')
    setMessage({ kind: 'success', text: 'TOTP ist aktiv. Ab jetzt fragt die Anmeldung nach dem Code.' })
    await refresh()
  }

  async function addPasskey() {
    setMessage(undefined)
    try {
      await registerPasskey(label)
      setMessage({ kind: 'success', text: 'Passkey gespeichert.' })
      await refresh()
    } catch {
      setMessage({ kind: 'error', text: 'Passkey konnte nicht gespeichert werden.' })
    }
  }

  if (!me) return null

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">Sicherheit</h1>
      {!me.secondFactor && (
        <Alert kind="info">
          Wer ein Buch anlegt, wird Verwalter. Verwalter brauchen einen zweiten Faktor: einen Passkey oder einen Code aus einer Authenticator-App (TOTP).
        </Alert>
      )}
      {message && <Alert kind={message.kind}>{message.text}</Alert>}

      <Card title="Passkeys">
        <p className="mb-4 text-sm text-stone-600">
          Anmeldung per Fingerabdruck, Gesichtserkennung oder Geräte-PIN, ohne Passwort. Gespeichert: {me.passkeyCount ?? 0}
        </p>
        {passkeysSupported() ? (
          <div className="flex items-end gap-3">
            <Field label="Bezeichnung">
              <Input value={label} onChange={(e) => setLabel(e.target.value)} maxLength={100} />
            </Field>
            <Button onClick={addPasskey}>Passkey hinzufügen</Button>
          </div>
        ) : (
          <p className="text-sm text-stone-600">Dieser Browser unterstützt keine Passkeys.</p>
        )}
      </Card>

      <Card title="Authenticator-App (TOTP)">
        {me.totpEnabled ? (
          <p className="text-sm text-emerald-800">Aktiv.</p>
        ) : setup ? (
          <form onSubmit={enableTotp} className="space-y-4">
            <p className="text-sm text-stone-600">QR-Code mit der Authenticator-App scannen, dann den angezeigten Code eingeben.</p>
            <img src={setup.qr} alt="QR-Code für die Authenticator-App" width={200} height={200} />
            <p className="text-xs text-stone-500">
              Schlüssel zur manuellen Eingabe: <code className="break-all" data-testid="totp-secret">{setup.secret}</code>
            </p>
            <Field label="Code">
              <Input inputMode="numeric" pattern="\d{6}" required value={code} onChange={(e) => setCode(e.target.value)} />
            </Field>
            <Button type="submit">Aktivieren</Button>
          </form>
        ) : (
          <Button variant="secondary" onClick={startTotp}>TOTP einrichten</Button>
        )}
      </Card>
    </div>
  )
}
