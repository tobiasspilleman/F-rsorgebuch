import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { api, errorCode, messageFor, representationLabels, roleLabels, type RepresentationType, type Schemas } from '../api/client'
import { Alert, Button, Card, Field, Input, Select } from '../components/ui'
import { useAuth } from '../lib/auth'

export function BooksPage() {
  const { me } = useAuth()
  const [books, setBooks] = useState<Schemas['BookRow'][]>([])
  const [form, setForm] = useState({ wardName: '', courtFileNo: '', representationType: 'NICHT_BEFREIT' as RepresentationType })
  const [error, setError] = useState<string>()

  const load = useCallback(async () => {
    const { data } = await api.GET('/api/v1/books')
    setBooks(data ?? [])
  }, [])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load()
  }, [load])

  async function create(e: FormEvent) {
    e.preventDefault()
    setError(undefined)
    const { error: err, response } = await api.POST('/api/v1/books', {
      body: { ...form, courtFileNo: form.courtFileNo || undefined },
    })
    if (!response.ok) {
      setError(messageFor(errorCode(err, response)))
      return
    }
    setForm({ ...form, wardName: '', courtFileNo: '' })
    await load()
  }

  return (
    <div className="space-y-6">
      <h1 className="text-2xl font-semibold">Bücher</h1>
      <Card>
        {books.length === 0 ? (
          <p className="text-sm text-stone-600">Noch kein Buch. Lege unten eines an oder lass dich vom Verwalter hinzufügen.</p>
        ) : (
          <ul className="divide-y divide-stone-200">
            {books.map((b) => (
              <li key={b.id} className="flex items-center justify-between py-3">
                <div>
                  <Link to={`/buecher/${b.id}`} className="font-medium text-brand-700 hover:underline">{b.wardName}</Link>
                  <div className="text-xs text-stone-500">
                    {b.representationType && representationLabels[b.representationType]}
                    {b.courtFileNo && ` · Az. ${b.courtFileNo}`}
                  </div>
                </div>
                <span className="rounded-full bg-stone-100 px-2 py-0.5 text-xs">{b.myRole && roleLabels[b.myRole]}</span>
              </li>
            ))}
          </ul>
        )}
      </Card>

      <Card title="Neues Buch anlegen">
        {!me?.secondFactor && (
          <div className="mb-4">
            <Alert kind="info">
              Zum Anlegen brauchst du einen zweiten Faktor. <Link to="/sicherheit" className="underline">Jetzt einrichten</Link>
            </Alert>
          </div>
        )}
        <form onSubmit={create} className="grid gap-4 sm:grid-cols-3">
          <Field label="Betreute Person">
            <Input required maxLength={200} value={form.wardName} onChange={(e) => setForm({ ...form, wardName: e.target.value })} />
          </Field>
          <Field label="Gerichtsaktenzeichen" hint="Optional">
            <Input maxLength={100} value={form.courtFileNo} onChange={(e) => setForm({ ...form, courtFileNo: e.target.value })} />
          </Field>
          <Field label="Art der Vertretung">
            <Select value={form.representationType} onChange={(e) => setForm({ ...form, representationType: e.target.value as RepresentationType })}>
              {Object.entries(representationLabels).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </Select>
          </Field>
          <div className="sm:col-span-3 space-y-3">
            {error && <Alert>{error}</Alert>}
            <Button type="submit">Buch anlegen</Button>
          </div>
        </form>
      </Card>
    </div>
  )
}
