package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.shared.CurrentUser;
import java.util.List;
import java.util.Map;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.CredentialRecord;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Hängt das Änderungsprotokoll an die Passkey-Speicherung von Spring Security.
 * Neue Passkeys und gelöschte Passkeys erzeugen ein Audit-Ereignis in derselben Transaktion.
 */
class AuditingUserCredentialRepository implements UserCredentialRepository {

    private final UserCredentialRepository delegate;
    private final AuditLog audit;
    private final TransactionTemplate tx;

    AuditingUserCredentialRepository(UserCredentialRepository delegate, AuditLog audit, TransactionTemplate tx) {
        this.delegate = delegate;
        this.audit = audit;
        this.tx = tx;
    }

    @Override
    public void save(CredentialRecord record) {
        tx.executeWithoutResult(s -> {
            boolean isNew = delegate.findByCredentialId(record.getCredentialId()) == null;
            delegate.save(record);
            if (isNew && CurrentUser.id().isPresent()) {
                audit.record(null, "PASSKEY_REGISTERED", "user", CurrentUser.require().toString(),
                        Map.of("credentialId", record.getCredentialId().toBase64UrlString()));
            }
        });
    }

    @Override
    public void delete(Bytes credentialId) {
        tx.executeWithoutResult(s -> {
            delegate.delete(credentialId);
            if (CurrentUser.id().isPresent()) {
                audit.record(null, "PASSKEY_DELETED", "user", CurrentUser.require().toString(),
                        Map.of("credentialId", credentialId.toBase64UrlString()));
            }
        });
    }

    @Override
    public CredentialRecord findByCredentialId(Bytes credentialId) {
        return delegate.findByCredentialId(credentialId);
    }

    @Override
    public List<CredentialRecord> findByUserId(Bytes userId) {
        return delegate.findByUserId(userId);
    }
}
