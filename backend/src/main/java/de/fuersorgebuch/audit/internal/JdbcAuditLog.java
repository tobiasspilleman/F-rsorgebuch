package de.fuersorgebuch.audit.internal;

import de.fuersorgebuch.audit.AuditEntry;
import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.audit.ChainCheck;
import de.fuersorgebuch.shared.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcAuditLog implements AuditLog {

    private final JdbcClient jdbc;
    private final Clock clock;

    JdbcAuditLog(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(UUID bookId, String action, String entity, String entityId, Map<String, ?> payload) {
        recordAs(CurrentUser.require(), bookId, action, entity, entityId, payload);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAs(UUID actorId, UUID bookId, String action, String entity, String entityId,
            Map<String, ?> payload) {
        // Serialisiert Schreiber derselben Kette bis zum Ende der Transaktion
        jdbc.sql("select pg_advisory_xact_lock(hashtextextended(:k, 0))")
                .param("k", "audit:" + (bookId == null ? "global" : bookId))
                .query().singleValue();

        String prev = jdbc.sql("select audit_last_hash(:b)")
                .param("b", bookId)
                .query(String.class).optional().orElse(HashChain.GENESIS);
        long seq = jdbc.sql("select nextval('audit_event_seq')").query(Long.class).single();
        Instant createdAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        String payloadJson = HashChain.canonicalPayload(payload);
        String hash = HashChain.hash(prev, HashChain.canonicalEvent(
                seq, bookId, actorId, action, entity, entityId, payloadJson, createdAt));

        jdbc.sql("""
                insert into audit_event
                  (seq, book_id, actor_id, action, entity, entity_id, payload_json, prev_hash, hash, created_at)
                values (:seq, :book, :actor, :action, :entity, :entityId, :payload, :prev, :hash, :createdAt)
                """)
                .param("seq", seq)
                .param("book", bookId)
                .param("actor", actorId)
                .param("action", action)
                .param("entity", entity)
                .param("entityId", entityId)
                .param("payload", payloadJson)
                .param("prev", prev)
                .param("hash", hash)
                .param("createdAt", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditEntry> list(UUID bookId, long afterSeq, int limit) {
        return jdbc.sql("""
                select a.*, u.display_name as actor_name
                from audit_event a left join app_user u on u.id = a.actor_id
                where a.book_id = :b and a.seq > :after
                order by a.seq
                limit :limit
                """)
                .param("b", bookId)
                .param("after", afterSeq)
                .param("limit", Math.min(Math.max(limit, 1), 500))
                .query((rs, i) -> {
                    AuditRow r = AuditRow.map(rs, i);
                    return new AuditEntry(r.seq(), r.bookId(), r.actorId(), rs.getString("actor_name"),
                            r.action(), r.entity(), r.entityId(), r.payloadJson(), r.prevHash(), r.hash(),
                            r.createdAt());
                })
                .list();
    }

    @Override
    @Transactional(readOnly = true)
    public ChainCheck verifyBook(UUID bookId) {
        ChainVerifier verifier = new ChainVerifier();
        long after = 0;
        while (true) {
            List<AuditRow> page = jdbc.sql("""
                    select * from audit_event where book_id = :b and seq > :after order by seq limit 1000
                    """)
                    .param("b", bookId).param("after", after)
                    .query(AuditRow::map).list();
            if (page.isEmpty()) {
                return verifier.result();
            }
            page.forEach(verifier::accept);
            after = page.getLast().seq();
        }
    }
}
