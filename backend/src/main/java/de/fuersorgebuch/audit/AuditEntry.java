package de.fuersorgebuch.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditEntry(
        long seq,
        UUID bookId,
        UUID actorId,
        String actorName,
        String action,
        String entity,
        String entityId,
        String payloadJson,
        String prevHash,
        String hash,
        Instant createdAt) {
}
