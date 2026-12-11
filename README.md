# Fürsorgebuch

Gemeinsam verwalten. Alles belegt.

Web-App, mit der Familien das Geld einer betreuten Person gemeinsam verwalten und lückenlos belegen.
Grundlage: [`docs/zielplan.md`](docs/zielplan.md). Arbeitsregeln: [`CLAUDE.md`](CLAUDE.md).

## Stand: Meilenstein M1 Fundament

| Abnahmekriterium M1 | Nachweis |
| --- | --- |
| Zwei Nutzer, ein Buch, jede Aktion steht prüfbar im Protokoll | `backend/src/test/java/de/fuersorgebuch/M1AcceptanceIT.java`, `frontend/e2e/m1.spec.ts` |

Umgesetzt: Registrierung, Anmeldung mit Passwort plus TOTP, Passkeys, zweiter Faktor Pflicht für Verwalter, Buch anlegen, Mitglieder und Rollen, Gesundheitsfreigabe je Mitglied, Änderungsprotokoll mit SHA-256-Hash-Kette, Kettenprüfung per Endpunkt und täglichem Job, Row-Level Security, CI.

## Lokal starten

Voraussetzungen: Java 21, Node 22 mit pnpm, PostgreSQL 16.

```bash
# Datenbank und Rollen anlegen (einmalig)
PGUSER=postgres FSB_DB_OWNER_PASSWORD=fsb_owner FSB_DB_APP_PASSWORD=fsb_app infra/postgres/init-roles.sh

# Backend (Port 8080)
cd backend
FSB_MASTER_KEY=$(openssl rand -base64 32) ./mvnw spring-boot:run

# Frontend (Port 5173, leitet /api an das Backend weiter)
cd frontend && pnpm install && pnpm dev
```

Mit Docker: `cd infra && cp .env.example .env`, Werte setzen, `docker compose up --build`.

## Befehle

| Zweck | Befehl |
| --- | --- |
| Backend-Tests (Unit, Modulgrenzen, Integration) | `cd backend && FSB_TEST_ADMIN_URL=jdbc:postgresql://localhost:5432/postgres ./mvnw verify` |
| Frontend prüfen | `cd frontend && pnpm lint && pnpm test && pnpm build` |
| End-to-End (Backend muss laufen) | `cd frontend && pnpm test:e2e` |
| API-Typen neu erzeugen | `cd frontend && pnpm gen:api:live` |

Ohne `FSB_TEST_ADMIN_URL` starten die Integrationstests PostgreSQL über Testcontainers (Docker nötig).
