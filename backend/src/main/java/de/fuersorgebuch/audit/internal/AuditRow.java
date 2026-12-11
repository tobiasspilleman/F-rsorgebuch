package de.fuersorgebuch.audit.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

record AuditRow(long seq, UUID bookId, UUID actorId, String action, String entity, String entityId,
        String payloadJson, String prevHash, String hash, Instant createdAt) {

    static AuditRow map(ResultSet rs, int i) throws SQLException {
        return new AuditRow(
                rs.getLong("seq"),
                rs.getObject("book_id", UUID.class),
                rs.getObject("actor_id", UUID.class),
                rs.getString("action"),
                rs.getString("entity"),
                rs.getString("entity_id"),
                rs.getString("payload_json"),
                rs.getString("prev_hash"),
                rs.getString("hash"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
