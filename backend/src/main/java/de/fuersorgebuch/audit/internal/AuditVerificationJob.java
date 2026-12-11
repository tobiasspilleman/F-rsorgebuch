package de.fuersorgebuch.audit.internal;

import de.fuersorgebuch.audit.ChainCheck;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prüft täglich alle Ketten. Ein Bruch wird als Fehler geloggt (nur seq, keine Inhalte)
 * und landet so in GlitchTip.
 */
@Component
class AuditVerificationJob {

    private static final Logger log = LoggerFactory.getLogger(AuditVerificationJob.class);

    private final JdbcClient jdbc;

    AuditVerificationJob(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(cron = "${fsb.audit.verify-cron:0 30 3 * * *}")
    void scheduled() {
        verifyAll();
    }

    @Transactional(readOnly = true)
    public ChainCheck verifyAll() {
        ChainVerifier verifier = new ChainVerifier();
        long after = 0;
        while (true) {
            List<AuditRow> page = jdbc.sql("select * from audit_events_for_verification(:after, 1000)")
                    .param("after", after)
                    .query(AuditRow::map).list();
            if (page.isEmpty()) {
                break;
            }
            page.forEach(verifier::accept);
            after = page.getLast().seq();
        }
        ChainCheck result = verifier.result();
        if (result.valid()) {
            log.info("Audit-Kette intakt, {} Ereignisse geprüft", result.checked());
        } else {
            log.error("Audit-Kette gebrochen ab seq {}", result.firstBrokenSeq());
        }
        return result;
    }
}
