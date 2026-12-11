# Backups (Meilenstein M6)

Ziel laut Zielplan, Abschnitt 5: pgBackRest, verschlüsselt, in eine zweite Hetzner-Region, Wiederherstellung monatlich getestet.

Noch nicht umgesetzt. Geplant für M6:

1. pgBackRest-Repository in einem S3-Bucket einer zweiten Hetzner-Region, `repo1-cipher-type=aes-256-cbc`.
2. Vollsicherung wöchentlich, differenziell täglich, WAL-Archivierung fortlaufend.
3. Monatlicher Wiederherstellungstest in eine leere Instanz, danach `GET /api/v1/books/{id}/audit/verify` für Stichproben und der tägliche Kettenprüfjob über alle Ereignisse.
