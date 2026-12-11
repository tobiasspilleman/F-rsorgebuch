import { useEffect, useState } from 'react'
import { api, type Schemas } from '../api/client'
import { Alert, Button, Card } from '../components/ui'

const actionLabels: Record<string, string> = {
  BOOK_CREATED: 'Buch angelegt',
  MEMBER_ADDED: 'Mitglied hinzugefügt',
  MEMBER_CHANGED: 'Mitglied geändert',
  MEMBER_REMOVED: 'Mitglied entfernt',
}

const dateFormat = new Intl.DateTimeFormat('de-DE', { dateStyle: 'medium', timeStyle: 'medium' })

export function AuditLog({ bookId, version }: { bookId: string; version: number }) {
  const [entries, setEntries] = useState<Schemas['AuditEntry'][]>([])
  const [check, setCheck] = useState<Schemas['ChainCheck']>()

  useEffect(() => {
    let active = true
    void api.GET('/api/v1/books/{bookId}/audit', { params: { path: { bookId } } }).then(({ data }) => {
      if (active) setEntries(data ?? [])
    })
    return () => {
      active = false
    }
  }, [bookId, version])

  async function verify() {
    const { data } = await api.GET('/api/v1/books/{bookId}/audit/verify', { params: { path: { bookId } } })
    setCheck(data)
  }

  return (
    <Card title="Änderungsprotokoll" actions={<Button variant="secondary" onClick={verify}>Kette prüfen</Button>}>
      {check && (
        <div className="mb-4">
          {check.valid ? (
            <Alert kind="success">Kette intakt: {check.checked} Einträge geprüft, keine Änderung nachträglich.</Alert>
          ) : (
            <Alert>Kette gebrochen ab Eintrag {check.firstBrokenSeq}. Das Protokoll wurde nachträglich verändert.</Alert>
          )}
        </div>
      )}
      <ol className="space-y-2 text-sm">
        {entries.map((e) => (
          <li key={e.seq} className="grid grid-cols-[auto_1fr] gap-x-4 border-b border-stone-100 pb-2" data-testid="audit-entry">
            <span className="text-stone-500 tabular-nums">#{e.seq}</span>
            <div>
              <div>
                <span className="font-medium">{(e.action && actionLabels[e.action]) ?? e.action}</span> · {e.actorName}
                {' · '}
                {e.createdAt && dateFormat.format(new Date(e.createdAt))}
              </div>
              <code className="block truncate text-xs text-stone-400" title={e.hash}>{e.hash}</code>
            </div>
          </li>
        ))}
      </ol>
    </Card>
  )
}
