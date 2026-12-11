package de.fuersorgebuch.audit;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Schreibt und liest das Änderungsprotokoll.
 * {@code record} muss innerhalb der fachlichen Transaktion aufgerufen werden: Fachänderung und
 * Protokolleintrag werden gemeinsam gespeichert oder gemeinsam verworfen.
 * Der Payload enthält nur IDs, Enums, Beträge und Wahrheitswerte, keine Namen oder Freitexte.
 */
public interface AuditLog {

    /** Akteur ist der angemeldete Nutzer. {@code bookId} ist {@code null} für buchlose Ereignisse. */
    void record(UUID bookId, String action, String entity, String entityId, Map<String, ?> payload);

    /** Für Ereignisse vor einer Anmeldung (Registrierung, Anmeldung), Akteur explizit. */
    void recordAs(UUID actorId, UUID bookId, String action, String entity, String entityId, Map<String, ?> payload);

    List<AuditEntry> list(UUID bookId, long afterSeq, int limit);

    /** Prüft die Kette eines Buchs mit den für den aktuellen Nutzer sichtbaren Ereignissen. */
    ChainCheck verifyBook(UUID bookId);
}
