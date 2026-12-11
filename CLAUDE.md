# CLAUDE.md – Arbeitsregeln für Fürsorgebuch

Quelle: `docs/zielplan.md`, Abschnitt 14.

**Aktueller Meilenstein: M1 Fundament** (siehe `docs/zielplan.md`, Abschnitt 12).

- Lies vor jeder Aufgabe `docs/zielplan.md`. Arbeite nur am aktuellen Meilenstein.
- Plane zuerst, zeige den Plan, dann implementiere in kleinen Schritten mit Tests.
- Geld immer in Cent als `long`. Nie `double` oder `float`.
- Jede schreibende Aktion erzeugt ein Audit-Ereignis in derselben Transaktion.
- Jede neue Tabelle mit Buchdaten bekommt `book_id`, eine RLS-Policy und eine Flyway-Migration. Migrationen werden nie nachträglich geändert.
- Rechte immer im Backend prüfen. Für jeden neuen Endpunkt einen Test mit falscher Rolle schreiben.
- Keine personenbezogenen Daten in Logs, Fehlermeldungen oder Testdaten.
- Keine neuen externen Dienste ohne Rückfrage. Nur EU-Anbieter.
- Neue Abhängigkeiten nur mit Begründung.
- Befehle: `./mvnw verify` für das Backend, `pnpm test` und `pnpm lint` für das Frontend, `docker compose up` für die lokale Umgebung.
- Commits klein, im Format `feat(modul): …`, `fix(modul): …`.

## Technische Konventionen (aus M1 abgeleitet)

- Datenbankzugriff: Spring `JdbcClient`, kein JPA. SQL bleibt sichtbar, RLS bleibt nachvollziehbar.
- Zwei Datenbankrollen: `fsb_owner` (Flyway, besitzt die Tabellen) und `fsb_app` (Anwendung, unterliegt RLS, auf `audit_event` nur `SELECT` und `INSERT`).
- Jede Transaktion setzt `app.user_id` per `set_config(..., true)`. RLS-Policies lesen diesen Wert.
- `import` ist ein Java-Schlüsselwort. Das Modul aus dem Zielplan heißt im Code `imports`.
- Audit: `AuditLog.record(...)` aus dem Modul `audit` aufrufen, innerhalb der fachlichen Transaktion.
