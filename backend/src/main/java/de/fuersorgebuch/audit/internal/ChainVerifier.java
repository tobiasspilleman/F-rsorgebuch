package de.fuersorgebuch.audit.internal;

import de.fuersorgebuch.audit.ChainCheck;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Prüft Ereignisse in aufsteigender seq-Reihenfolge, getrennt nach Kette (Buch oder buchlos). */
final class ChainVerifier {

    private static final Object NO_BOOK = new Object();

    private final Map<Object, String> lastHash = new HashMap<>();
    private long checked;
    private Long firstBrokenSeq;

    void accept(AuditRow row) {
        checked++;
        Object key = row.bookId() == null ? NO_BOOK : row.bookId();
        String expectedPrev = lastHash.getOrDefault(key, HashChain.GENESIS);
        boolean ok = Objects.equals(expectedPrev, row.prevHash()) && Objects.equals(HashChain.hashOf(row), row.hash());
        if (!ok && firstBrokenSeq == null) {
            firstBrokenSeq = row.seq();
        }
        lastHash.put(key, row.hash());
    }

    /** Für Teilprüfungen, die mitten in einer Kette beginnen. */
    void seed(UUID bookId, String hash) {
        lastHash.put(bookId == null ? NO_BOOK : bookId, hash);
    }

    ChainCheck result() {
        return new ChainCheck(firstBrokenSeq == null, checked, firstBrokenSeq);
    }
}
