import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, errorCode, messageFor } from '../api/client'
import { Alert, Button, Card, Field, Input } from '../components/ui'
import { useAuth } from '../lib/auth'

export function RegisterPage() {
  const { refresh } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ email: '', displayName: '', password: '' })
  const [error, setError] = useState<string>()
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(undefined)
    const reg = await api.POST('/api/v1/auth/register', { body: form })
    if (!reg.response.ok) {
      setBusy(false)
      setError(messageFor(errorCode(reg.error, reg.response)))
      return
    }
    await api.POST('/api/v1/auth/login', { body: { email: form.email, password: form.password } })
    await refresh()
    setBusy(false)
    navigate('/sicherheit')
  }

  return (
    <div className="mx-auto max-w-sm space-y-4 pt-16">
      <h1 className="text-2xl font-semibold">Konto anlegen</h1>
      <Card>
        <form onSubmit={submit} className="space-y-4">
          <Field label="Name">
            <Input required maxLength={100} value={form.displayName} onChange={(e) => setForm({ ...form, displayName: e.target.value })} />
          </Field>
          <Field label="E-Mail">
            <Input type="email" autoComplete="username" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
          </Field>
          <Field label="Passwort" hint="Mindestens 12 Zeichen.">
            <Input type="password" autoComplete="new-password" minLength={12} required value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
          </Field>
          {error && <Alert>{error}</Alert>}
          <Button type="submit" disabled={busy} className="w-full">Konto anlegen</Button>
        </form>
      </Card>
      <p className="text-sm text-stone-600">
        Schon registriert? <Link className="text-brand-700 underline" to="/anmelden">Anmelden</Link>
      </p>
    </div>
  )
}
