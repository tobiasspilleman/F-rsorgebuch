package de.fuersorgebuch.book;

import java.util.UUID;

/**
 * Rechteprüfung im Backend. Ergänzt Row-Level Security, ersetzt sie nicht.
 * Nicht-Mitglieder erhalten 404 (das Buch existiert für sie nicht), falsche Rolle 403.
 */
public interface BookAccess {

    BookRole requireRole(UUID bookId, BookRole... allowed);

    BookRole requireMember(UUID bookId);
}
