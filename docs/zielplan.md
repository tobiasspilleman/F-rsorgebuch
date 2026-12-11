# Fürsorgebuch – Technischer Zielplan

Dec 11, 2026 · @Tobias · Gemeinsam verwalten. Alles belegt.

## 1. Zweck dieses Dokuments

Dieses Dokument ist die Arbeitsgrundlage für Claude Code. Als Markdown exportieren und im Repository als `docs/zielplan.md` ablegen. Abschnitt 14 kommt zusätzlich als `CLAUDE.md` ins Wurzelverzeichnis.

**Vorbedingung:** Phase 0 (Validierung) ist abgeschlossen, bevor Meilenstein M1 startet. Kriterium: Mindestens 5 von 15 Befragten (ehrenamtliche Betreuer, Bevollmächtigte) sagen zu, für einen Pilot zu zahlen.

## 2. Produkt in einem Absatz

**Fürsorgebuch** ist eine Web-App, mit der Familien das Geld einer betreuten oder pflegebedürftigen Person gemeinsam verwalten und lückenlos belegen. Ein **Verwalter** (rechtlicher Betreuer oder Vorsorgebevollmächtigter) legt ein Buch an, erfasst Belege, gleicht Kontoauszüge ab und erzeugt die Unterlagen für das Betreuungsgericht oder die Miterben. Familienmitglieder reichen eigene Belege ein, kommentieren und sehen den Stand. Ein unveränderliches **Änderungsprotokoll** schützt alle Beteiligten vor Vorwürfen. Keine Bankanbindung, keine Rechtsberatung.

## 3. Rollen

| Rolle | Wer | Darf |
| --- | --- | --- |
| Verwalter | Betreuer oder Bevollmächtigter, genau einer je Buch | alles: Konten, Belege, Import, Abgleich, Einladungen, Rechte, Export, Abschluss von Zeiträumen |
| Mitwirkend | Geschwister, Angehörige | eigene Belege und Auslagen einreichen, kommentieren, freigegebene Bereiche lesen |
| Lesend | weitere Angehörige, Miterben | freigegebene Bereiche lesen, kommentieren |
| Betreute Person | optional, eigener Zugang | eigenes Buch lesen |

**Grundregel:** Gesundheitsbezogene Belege (Kategorie „Gesundheit/Pflege“) sind für Mitwirkende und Lesende standardmäßig ausgeblendet. Nur der Verwalter gibt sie frei.

## 4. Umfang des MVP

**Im MVP** (Use Cases 1–6, 8, 10 aus der Use-Case-Liste):

1. Buch anlegen: betreute Person, Konten, Gerichtsaktenzeichen, Art der Vertretung (befreit, nicht befreit, Vollmacht).
2. Beleg erfassen: Foto oder PDF, KI schlägt Datum, Betrag, Empfänger und Kategorie vor, Nutzer bestätigt.
3. Kontoauszug importieren und abgleichen, fehlende Belege markieren.
4. Bargeldbuch: Abhebungen und Barausgaben.
5. Familie einladen, Rollen vergeben.
6. Export: Vermögensübersicht zum Stichtag und Rechnungslegung für einen Zeitraum als PDF.
7. Auslage einreichen (Familienmitglied hat vorgestreckt).
8. Kommentare an Belegen und Buchungen.

**Nicht im MVP:** native Apps, Bankanbindung, Erben-Rechenschaftsbericht, Verwalterwechsel, Lizenzen für Betreuungsvereine, Mehrsprachigkeit, direkte Einreichung beim Gericht.

## 5. Architekturentscheidungen

| Thema | Entscheidung | Begründung |
| --- | --- | --- |
| Architekturstil | **Modularer Monolith** (eine Anwendung, intern in klar getrennte Module geteilt) mit Spring Modulith | Eine Person betreibt das System. Microservices wären nur Overhead. Module lassen sich später herauslösen. |
| Backend | Java 21, Spring Boot 3 | Stärkster eigener Stack, Wiederverwendung aus WG Hive, ausgereifte Sicherheitsbibliotheken |
| Frontend | React, TypeScript, Vite, als **PWA** (Web-App, die sich wie eine App installieren lässt) | Kamera-Upload im Browser, kein App-Store zum Start |
| UI-Bausteine | Tailwind CSS plus shadcn/ui | Schnell, zugänglich, gut für KI-gestütztes Bauen |
| Datenbank | PostgreSQL 16, Migrationen mit Flyway | Relationale Konsistenz für Geldbeträge, **Row-Level Security** (Zugriffsregeln direkt in der Datenbank) |
| Dateispeicher | S3-kompatibler **Objektspeicher** (Speicher für Dateien) bei Hetzner, Standort Deutschland | Günstig, EU, keine öffentlichen Links, nur kurzlebige signierte URLs |
| Verschlüsselung | **Envelope Encryption** (jede Datei mit eigenem Schlüssel, dieser mit einem Hauptschlüssel verschlüsselt) | Ein Datenleck im Speicher allein legt keine Belege offen |
| Anmeldung | Spring Security: **Passkeys** (Anmeldung per Fingerabdruck oder Geräte-PIN, ohne Passwort), alternativ Passwort plus **TOTP** (Einmalcode aus einer Authenticator-App) | Zwei-Faktor-Pflicht für Verwalter |
| Sitzungen | Serverseitige Sitzung, HttpOnly-Cookie, kein Token im Browser-Speicher | Schützt gegen Diebstahl per Skript im Browser |
| Belegauslesung | **OCR** (Texterkennung) und Sprachmodell über Mistral (Sitz in Frankreich), hinter einer eigenen Schnittstelle `ReceiptExtractor` | EU-Anbieter, austauschbar, Ergebnis immer vom Nutzer bestätigt |
| Kontoimport | Zuerst **CAMT.053** (standardisiertes XML-Format für Kontoauszüge, viele Banken bieten es an) und CSV, PDF nur als Rückfall über die KI | Strukturierte Daten sind genauer und billiger als PDF-Auswertung |
| PDF-Export | HTML-Vorlagen (Thymeleaf), umgewandelt mit OpenHTMLtoPDF | Vorlagen ohne Code anpassbar, wenn Gerichte andere Formulare verlangen |
| Hintergrundjobs | JobRunr oder db-scheduler mit PostgreSQL als Warteschlange | Kein zusätzlicher Message-Broker |
| E-Mail | EU-Anbieter (z. B. Brevo), nur Einladungen und Fristen, keine Inhalte | Keine sensiblen Daten in E-Mails |
| Zahlung | Mollie (Niederlande), Abo pro Buch | EU-Anbieter, SEPA-Lastschrift üblich bei der Zielgruppe |
| Betrieb | Hetzner Cloud, Docker Compose, Caddy als Reverse Proxy mit automatischem TLS | Einfachster sichere Betrieb. Kubernetes erst bei echtem Bedarf. |
| Backups | pgBackRest, verschlüsselt, in eine zweite Hetzner-Region, Wiederherstellung monatlich getestet | Ein ungetestetes Backup ist keins |
| Monitoring | GlitchTip (Open-Source-Fehlerüberwachung) plus Uptime-Check | Selbst gehostet, keine Daten an Drittanbieter |

## 6. Systemüberblick

```
Browser (PWA, React)
   │  HTTPS, Session-Cookie
   ▼
Caddy (TLS) ──► Spring-Boot-Anwendung
                  ├─ Modul identity      (Konten, Passkeys, TOTP, Sitzungen)
                  ├─ Modul book          (Buch, Mitglieder, Rollen, Freigaben)
                  ├─ Modul ledger        (Konten, Buchungen, Bargeldbuch, Zeiträume)
                  ├─ Modul receipt       (Belege, Auslesung, Zuordnung)
                  ├─ Modul import        (CAMT, CSV, PDF-Rückfall)
                  ├─ Modul collaboration (Kommentare, Auslagen, Benachrichtigungen)
                  ├─ Modul reporting     (Vermögensübersicht, Rechnungslegung, PDF)
                  ├─ Modul audit         (Änderungsprotokoll mit Hash-Kette)
                  └─ Modul billing       (Mollie-Abo)
                       │            │             │
                       ▼            ▼             ▼
                  PostgreSQL   Objektspeicher   Mistral-API (EU)
```

Module sprechen nur über ihre öffentliche Schnittstelle oder über Ereignisse miteinander. Spring Modulith prüft das im Test.

## 7. Datenmodell

| Entität | Wichtige Felder |
| --- | --- |
| `user` | id, email, name, passkeys, totp\_secret (verschlüsselt) |
| `book` | id, ward\_name (betreute Person), court\_file\_no, representation\_type (BEFREIT, NICHT\_BEFREIT, VOLLMACHT), created\_at |
| `membership` | book\_id, user\_id, role (VERWALTER, MITWIRKEND, LESEND, BETREUTER), can\_see\_health |
| `account` | id, book\_id, type (GIRO, SPAR, BARKASSE, DEPOT, SONSTIGES), name, iban\_masked, opening\_balance\_cents, opening\_date |
| `transaction` | id, account\_id, booking\_date, amount\_cents, counterparty, purpose, category, source (IMPORT, MANUELL, BAR), status (OFFEN, BELEGT, OHNE\_BELEG\_BEGRUENDET) |
| `receipt` | id, book\_id, file\_key, uploaded\_by, doc\_date, amount\_cents, issuer, category, extraction\_json, confirmed\_at |
| `receipt_match` | receipt\_id, transaction\_id, matched\_by, score |
| `reimbursement` | id, book\_id, member\_id, receipt\_id, amount\_cents, status (EINGEREICHT, ERSTATTET, ABGELEHNT) |
| `comment` | id, book\_id, target\_type, target\_id, author\_id, body, created\_at |
| `period` | id, book\_id, start\_date, end\_date, status (OFFEN, ABGESCHLOSSEN) |
| `report` | id, book\_id, period\_id, type (VERMOEGENSUEBERSICHT, RECHNUNGSLEGUNG), file\_key, content\_hash |
| `audit_event` | seq, book\_id, actor\_id, action, entity, entity\_id, payload\_json, prev\_hash, hash, created\_at |

**Regeln, die nie verletzt werden dürfen**

- Geldbeträge sind ganze Zahlen in Cent (`BIGINT`). Nie Gleitkommazahlen.
- Jede Änderung an Buchungen, Belegen, Rechten und Zeiträumen erzeugt ein `audit_event` in derselben Datenbanktransaktion.
- In einem abgeschlossenen Zeitraum werden Buchungen nicht geändert. Korrekturen laufen über eine **Stornobuchung** (Gegenbuchung, die den Fehler sichtbar ausgleicht).
- Gelöscht wird nur weich (Markierung mit Zeitpunkt und Person). Endgültig gelöscht wird erst nach der Löschfrist.
- Jede Tabelle mit Buchdaten trägt `book_id` und ist durch Row-Level Security an die Mitgliedschaft gebunden.

## 8. Kernabläufe

**Beleg erfassen**

1. Upload (Foto oder PDF, maximal 20 MB) direkt in den Objektspeicher über eine signierte URL.
2. Job startet die Auslesung. Ergebnis landet als Vorschlag in `extraction_json`.
3. Nutzer prüft und bestätigt. Erst dann zählt der Beleg.
4. Das System sucht passende Buchungen und schlägt eine Zuordnung vor.

**Kontoauszug abgleichen**

1. Datei hochladen, Format erkennen (CAMT.053, CSV mit Bankprofil, PDF).
2. Buchungen anlegen, Dubletten über Datum, Betrag und Verwendungszweck verwerfen.
3. Zuordnung mit Punktwert: Betrag exakt (Pflicht), Datum innerhalb von ±7 Tagen, Empfängername ähnlich. Ab einem Schwellenwert als Vorschlag anzeigen, nie automatisch bestätigen.
4. Ansicht „Fehlende Belege“ zeigt alle offenen Buchungen. Der Verwalter kann einen Beleg nachreichen oder eine Begründung erfassen.

**Bargeld**

Eine Abhebung vom Girokonto erzeugt automatisch eine Einzahlung in die Barkasse. Barausgaben werden mit Beleg gegen die Barkasse gebucht. Der Kassenstand darf nie negativ werden.

**Auslage**

Familienmitglied reicht Beleg mit „von mir bezahlt“ ein. Der Verwalter erstattet und bucht die Erstattung. Die App zeigt offene Forderungen je Person.

**Export**

Vermögensübersicht: Bestand aller Konten zum Stichtag. Rechnungslegung: Anfangsbestand, Einnahmen und Ausgaben nach Kategorien, Endbestand, Belegverzeichnis mit fortlaufenden Nummern. Belege optional als Anhang im selben PDF. Der Hash des Exports wird im Protokoll gespeichert.

## 9. Sicherheit

**Rechtematrix**

| Aktion | Verwalter | Mitwirkend | Lesend |
| --- | --- | --- | --- |
| Buchungen und Belege lesen | ja | freigegebene | freigegebene |
| Gesundheitsbelege lesen | ja | nur nach Freigabe | nur nach Freigabe |
| Beleg oder Auslage einreichen | ja | ja | nein |
| Buchung ändern, Abgleich bestätigen | ja | nein | nein |
| Mitglieder einladen, Rechte ändern | ja | nein | nein |
| Export erzeugen | ja | nein | nein |
| Protokoll lesen | ja | ja | ja |

**Änderungsprotokoll mit Hash-Kette:** `hash = SHA-256(prev_hash + kanonisches JSON des Ereignisses)`. Die Anwendung schreibt mit einer Datenbankrolle, die auf `audit_event` nur `INSERT` darf, kein `UPDATE` und kein `DELETE`. Ein täglicher Job prüft die Kette und meldet Brüche. So ist jede nachträgliche Manipulation nachweisbar.

**Weitere Maßnahmen**

- Rechte werden im Backend bei jedem Zugriff geprüft, zusätzlich durch Row-Level Security. Das Frontend blendet nur aus.
- Rate Limiting für Anmeldung und Upload.
- Hochgeladene Dateien: Typ anhand des Inhalts prüfen, nicht anhand der Endung. Nur PDF, JPEG, PNG, HEIC.
- Security-Header (CSP, HSTS), CSRF-Schutz von Spring Security aktiv.
- Abhängigkeiten automatisch prüfen (Dependabot oder Renovate, OWASP Dependency-Check).
- Vor dem Pilot: externer Penetrationstest oder mindestens OWASP ZAP gegen die Staging-Umgebung.

## 10. Datenschutz im Code

Die rechtlichen Pflichten stehen im Business Briefing. Für den Code folgt daraus:

- **Datenminimierung:** keine Felder für Diagnosen. Pflegegrad nur als optionale Zahl.
- **KI-Aufrufe:** nur das Belegbild, keine Namen aus dem Buch mitschicken. Vertraglich: kein Training auf den Daten. Jede KI-Auswertung ist im UI als Vorschlag gekennzeichnet.
- **Betroffenenrechte:** Export des gesamten Buchs (JSON plus Dateien als ZIP) und Löschung per Knopfdruck.
- **Löschkonzept:** Nach Abschluss eines Buchs Aufbewahrung für eine konfigurierbare Frist, danach endgültige Löschung inklusive Dateien und Schlüssel.
- **Logs:** keine Beträge, Namen oder Dateiinhalte in Anwendungslogs. Nur IDs.
- **Alle Dienste in der EU.** Neue Dienstleister nur mit Auftragsverarbeitungsvertrag.

## 11. API

REST unter `/api/v1`, OpenAPI-Spezifikation wird aus dem Code erzeugt, der TypeScript-Client daraus generiert.

- `/books`, `/books/{id}/members`, `/books/{id}/invitations`
- `/books/{id}/accounts`, `/accounts/{id}/transactions`
- `/books/{id}/receipts`, `/receipts/{id}/confirm`, `/receipts/{id}/matches`
- `/books/{id}/imports`
- `/books/{id}/reimbursements`
- `/books/{id}/comments`
- `/books/{id}/periods`, `/periods/{id}/close`
- `/books/{id}/reports`
- `/books/{id}/audit`
- `/me/export`, `/me` (DELETE)

## 12. Meilensteine

Aufwand bei rund 10–15 Stunden pro Woche.

| Meilenstein | Inhalt | Fertig, wenn | Dauer |
| --- | --- | --- | --- |
| M0 Validierung | Gespräche, Landingpage, Klick-Dummy | Abbruchkriterium aus Abschnitt 1 erfüllt | 4–6 Wochen |
| M1 Fundament | Repo, CI, Docker Compose, Anmeldung mit Passkey und TOTP, Buch anlegen, Rollen, Protokoll mit Hash-Kette | Zwei Nutzer, ein Buch, jede Aktion steht prüfbar im Protokoll | 2 Wochen |
| M2 Belege | Upload, Objektspeicher, Verschlüsselung, KI-Auslesung, Bestätigung | Foto einer Apothekenquittung ergibt einen bestätigten Beleg in unter einer Minute | 2 Wochen |
| M3 Konten und Abgleich | Konten, CAMT- und CSV-Import, Zuordnung, Bargeldbuch, Ansicht „Fehlende Belege“ | Echter Monatsauszug von drei Banken wird importiert und zu über 80 % korrekt vorgeschlagen | 3 Wochen |
| M4 Familie | Einladungen, Rechte, Gesundheitsfreigabe, Kommentare, Auslagen | Geschwister reicht Auslage ein, Verwalter erstattet, alles im Protokoll | 2 Wochen |
| M5 Export | Zeiträume, Abschluss, Vermögensübersicht, Rechnungslegung als PDF, Fristen-Erinnerung | Ein Betreuungsverein bestätigt, dass das PDF für das Gericht verwendbar ist | 2 Wochen |
| M6 Pilotreife | Mollie-Abo, Datenexport und Löschung, Backups mit Wiederherstellungstest, Monitoring, Sicherheitstest, DSFA fertig | 20 Pilotfamilien können starten | 2–3 Wochen |

Summe ab M1: rund 13–14 Wochen.

## 13. Qualitätssicherung

- **Unit-Tests** für Geldlogik, Zuordnung und Hash-Kette, Ziel über 90 % Abdeckung in `ledger`, `receipt`, `audit`.
- **Integrationstests** mit Testcontainers (echte PostgreSQL im Test).
- **Architekturtests:** Spring Modulith `verify()`, keine verbotenen Modulzugriffe.
- **Rechtetests:** Für jeden Endpunkt ein Test, der mit falscher Rolle 403 erwartet.
- **Golden-File-Tests** für PDFs: Ausgabe wird mit einer geprüften Referenz verglichen.
- **Testdaten:** anonymisierte Kontoauszüge pro Bank als Fixtures. Nie echte Daten ins Repository.
- **End-to-End:** Playwright für die Kernabläufe aus Abschnitt 8.

## 14. Arbeitsregeln für Claude Code

Dieser Abschnitt kommt als `CLAUDE.md` ins Repository.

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

## 15. Repository-Struktur

```
fuersorgebuch/
├─ CLAUDE.md
├─ docs/zielplan.md
├─ backend/                 Spring Boot, Maven
│  └─ src/main/java/de/fuersorgebuch/
│     ├─ identity/  book/  ledger/  receipt/  import/
│     ├─ collaboration/  reporting/  audit/  billing/
│     └─ shared/
├─ frontend/                React, Vite, TypeScript, PWA
├─ infra/
│  ├─ docker-compose.yml
│  ├─ Caddyfile
│  └─ backup/
└─ .github/workflows/       CI: Tests, Build, Sicherheitsprüfung
```

## 16. Offene Punkte vor dem Pilot

| Punkt | Wer klärt |
| --- | --- |
| Verantwortlicher oder Auftragsverarbeiter: Rolle des Anbieters gegenüber Betreuer und betreuter Person | Datenschutzjurist |
| Rechtsgrundlage für Gesundheitsdaten (Art. 9 Abs. 2 DSGVO), wenn die betreute Person nicht einwilligen kann | Datenschutzjurist |
| Verlangen die Betreuungsgerichte in NRW und anderen Ländern eigene Vordrucke? | Betreuungsverein, Gericht |
| Marke „Fürsorgebuch“ im DPMA-Register (Klassen 9, 42) und Domain fuersorgebuch.de | Tobias |
| Schriftliche Freigabe der Nebentätigkeit durch den Arbeitgeber | Tobias |
| Gewerbeanmeldung vor der ersten Zahlung | Tobias |
