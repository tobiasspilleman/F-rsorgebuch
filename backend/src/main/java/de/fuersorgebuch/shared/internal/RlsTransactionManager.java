package de.fuersorgebuch.shared.internal;

import de.fuersorgebuch.shared.CurrentUser;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.TransactionDefinition;

/**
 * Setzt zu Beginn jeder Transaktion {@code app.user_id} aus dem Sicherheitskontext.
 * Der Wert gilt nur für diese Transaktion ({@code is_local = true}) und verschwindet danach,
 * auch wenn die Verbindung in den Pool zurückgeht.
 */
public class RlsTransactionManager extends DataSourceTransactionManager {

    public RlsTransactionManager(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    protected void prepareTransactionalConnection(Connection con, TransactionDefinition definition)
            throws SQLException {
        super.prepareTransactionalConnection(con, definition);
        String userId = CurrentUser.id().map(Object::toString).orElse("");
        try (PreparedStatement ps = con.prepareStatement("select set_config('app.user_id', ?, true)")) {
            ps.setString(1, userId);
            ps.execute();
        }
    }
}
