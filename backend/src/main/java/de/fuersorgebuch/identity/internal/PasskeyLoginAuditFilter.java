package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.shared.DbSession;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthentication;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Protokolliert erfolgreiche Passkey-Anmeldungen. Spring Security 6.5 veröffentlicht für den
 * WebAuthn-Filter kein Erfolgsereignis, deshalb umschließt dieser Filter ihn.
 * Passwort-Anmeldungen protokolliert {@link AccountService}.
 */
class PasskeyLoginAuditFilter extends OncePerRequestFilter {

    private final AuditLog audit;
    private final DbSession dbSession;
    private final TransactionTemplate tx;

    PasskeyLoginAuditFilter(AuditLog audit, DbSession dbSession, TransactionTemplate tx) {
        this.audit = audit;
        this.dbSession = dbSession;
        this.tx = tx;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod()) && "/login/webauthn".equals(request.getServletPath()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        chain.doFilter(request, response);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof WebAuthnAuthentication && auth.isAuthenticated() && response.getStatus() < 400) {
            UUID userId = UUID.fromString(auth.getName());
            tx.executeWithoutResult(s -> {
                dbSession.actAs(userId);
                audit.recordAs(userId, null, "LOGIN_SUCCEEDED", "user", userId.toString(), Map.of("method", "PASSKEY"));
            });
        }
    }
}
