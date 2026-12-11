package de.fuersorgebuch.shared;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Setzt den Nutzer für Row-Level Security innerhalb der laufenden Transaktion.
 * Normalfall: {@code RlsTransactionManager} setzt ihn automatisch aus dem Sicherheitskontext.
 * Diese Klasse braucht nur, wer handelt, bevor eine Anmeldung besteht (Registrierung, Anmeldung).
 */
@Component
public class DbSession {

    private final JdbcClient jdbc;

    public DbSession(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void actAs(UUID userId) {
        jdbc.sql("select set_config('app.user_id', :id, true)")
                .param("id", userId.toString())
                .query().singleValue();
    }
}
