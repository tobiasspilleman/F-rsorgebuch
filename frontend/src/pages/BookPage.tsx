import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useParams } from 'react-router-dom'
import { api, errorCode, messageFor, representationLabels, roleLabels, type Role, type Schemas } from '../api/client'
import { Alert, Button, Card, Field, Input, Select } from '../components/ui'
import { AuditLog } from './AuditLog'

const assignableRoles: Role[] = ['MITWIRKEND', 'LESEND', 'BETREUTER']

export function BookPage() {
  const { bookId = '' } = useParams()
  const [book, setBook] = useState<Schemas['BookRow']>()
  const [members, setMembers] = useState<Schemas['Member'][]>([])
  const [invite, setInvite] = useState({ email: '', role: 'MITWIRKEND' as Role, canSeeHealth: false })
  const [error, setError] = useState<string>()
  const [auditVersion, setAuditVersion] = useState(0)

  const load = useCallback(async () => {
    const path = { params: { path: { bookId } } }
    const [b, m] = await Promise.all([
      api.GET('/api/v1/books/{bookId}', path),
      api.GET('/api/v1/books/{bookId}/members', path),
    ])
    if (!b.response.ok) {
      setError(messageFor(errorCode(b.error, b.response)))
      return
    }
    setBook(b.data)
    setMembers(m.data ?? [])
    setAuditVersion((v) => v + 1)
  }, [bookId])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    void load()
  }, [load])

  const isVerwalter = book?.myRole === 'VERWALTER'

  async function addMember(e: FormEvent) {
    e.preventDefault()
    setError(undefined)
    const { error: err, response } = await api.POST('/api/v1/books/{bookId}/members', {
      params: { path: { bookId } },
      body: invite,
    })
    if (!response.ok) {
      setError(messageFor(errorCode(err, response)))
      return
    }
    setInvite({ ...invite, email: '' })
    await load()
  }

  async function change(userId: string, body: Schemas['ChangeMemberRequest']) {
    const { error: err, response } = await api.PATCH('/api/v1/books/{bookId}/members/{userId}', {
      params: { path: { bookId, userId } },
      body,
    })
    if (!response.ok) setError(messageFor(errorCode(err, response)))
    await load()
  }

  async function remove(userId: string) {
    const { error: err, response } = await api.DELETE('/api/v1/books/{bookId}/members/{userId}', {
      params: { path: { bookId, userId } },
    })
    if (!response.ok) setError(messageFor(errorCode(err, response)))
    await load()
  }

  if (!book) return error ? <Alert>{error}</Alert> : null

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">{book.wardName}</h1>
        <p className="text-sm text-stone-600">
          {book.representationType && representationLabels[book.representationType]}
          {book.courtFileNo && ` · Az. ${book.courtFileNo}`} · Deine Rolle: {book.myRole && roleLabels[book.myRole]}
        </p>
      </div>
      {error && <Alert>{error}</Alert>}

      <Card title="Mitglieder">
        <table className="w-full text-left text-sm">
          <thead className="text-xs text-stone-500">
            <tr>
              <th className="py-2">Name</th>
              <th>Rolle</th>
              <th>Gesundheitsbelege</th>
              {isVerwalter && <th className="sr-only">Aktionen</th>}
            </tr>
          </thead>
          <tbody className="divide-y divide-stone-200">
            {members.map((m) => {
              const editable = isVerwalter && m.role !== 'VERWALTER' && m.userId
              return (
                <tr key={m.userId}>
                  <td className="py-2">
                    {m.displayName}
                    {m.email && <div className="text-xs text-stone-500">{m.email}</div>}
                  </td>
                  <td>
                    {editable ? (
                      <Select aria-label={`Rolle von ${m.displayName}`} value={m.role} onChange={(e) => change(m.userId!, { role: e.target.value as Role })}>
                        {assignableRoles.map((r) => <option key={r} value={r}>{roleLabels[r]}</option>)}
                      </Select>
                    ) : (
                      m.role && roleLabels[m.role]
                    )}
                  </td>
                  <td>
                    {editable ? (
                      <input type="checkbox" aria-label={`Gesundheitsbelege für ${m.displayName}`} checked={!!m.canSeeHealth} onChange={(e) => change(m.userId!, { canSeeHealth: e.target.checked })} />
                    ) : m.canSeeHealth ? 'freigegeben' : 'ausgeblendet'}
                  </td>
                  {isVerwalter && (
                    <td className="text-right">
                      {editable && <Button variant="danger" onClick={() => remove(m.userId!)}>Entfernen</Button>}
                    </td>
                  )}
                </tr>
              )
            })}
          </tbody>
        </table>

        {isVerwalter && (
          <form onSubmit={addMember} className="mt-6 grid items-end gap-4 border-t border-stone-200 pt-4 sm:grid-cols-4">
            <Field label="E-Mail der Person" hint="Die Person braucht bereits ein Konto. Einladungen per E-Mail folgen in M4.">
              <Input type="email" required value={invite.email} onChange={(e) => setInvite({ ...invite, email: e.target.value })} />
            </Field>
            <Field label="Rolle">
              <Select value={invite.role} onChange={(e) => setInvite({ ...invite, role: e.target.value as Role })}>
                {assignableRoles.map((r) => <option key={r} value={r}>{roleLabels[r]}</option>)}
              </Select>
            </Field>
            <label className="flex items-center gap-2 pb-2 text-sm">
              <input type="checkbox" checked={invite.canSeeHealth} onChange={(e) => setInvite({ ...invite, canSeeHealth: e.target.checked })} />
              Gesundheitsbelege freigeben
            </label>
            <Button type="submit">Hinzufügen</Button>
          </form>
        )}
      </Card>

      <AuditLog bookId={bookId} version={auditVersion} />
    </div>
  )
}
