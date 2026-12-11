package de.fuersorgebuch.audit.internal;

import de.fuersorgebuch.audit.AuditEntry;
import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.audit.ChainCheck;
import de.fuersorgebuch.shared.ApiException;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Protokoll lesen: alle Rollen eines Buchs (Rechtematrix, Abschnitt 9). */
@RestController
@RequestMapping("/api/v1/books/{bookId}/audit")
class AuditController {

    private final AuditLog auditLog;
    private final JdbcClient jdbc;

    AuditController(AuditLog auditLog, JdbcClient jdbc) {
        this.auditLog = auditLog;
        this.jdbc = jdbc;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<AuditEntry> list(@PathVariable UUID bookId,
            @RequestParam(defaultValue = "0") long afterSeq,
            @RequestParam(defaultValue = "200") int limit) {
        requireMember(bookId);
        return auditLog.list(bookId, afterSeq, limit);
    }

    @GetMapping("/verify")
    @Transactional(readOnly = true)
    public ChainCheck verify(@PathVariable UUID bookId) {
        requireMember(bookId);
        return auditLog.verifyBook(bookId);
    }

    private void requireMember(UUID bookId) {
        boolean member = jdbc.sql("select app_is_member(:b)").param("b", bookId).query(Boolean.class).single();
        if (!member) {
            throw new ApiException.NotFound("BOOK_NOT_FOUND");
        }
    }
}
