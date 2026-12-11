package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.shared.ApiException;
import de.fuersorgebuch.shared.CurrentUser;
import de.fuersorgebuch.shared.DbSession;
import de.fuersorgebuch.shared.SecretBox;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountService {

    private static final String TOTP_CONTEXT = "totp:";
    /** Vergleichswert, damit unbekannte E-Mails gleich lange brauchen wie falsche Passwörter. */
    private final String dummyHash;

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SecretBox secretBox;
    private final AuditLog audit;
    private final DbSession dbSession;
    private final Clock clock;

    AccountService(UserRepository users, PasswordEncoder passwordEncoder, SecretBox secretBox, AuditLog audit,
            DbSession dbSession, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.secretBox = secretBox;
        this.audit = audit;
        this.dbSession = dbSession;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    record Me(UUID id, String email, String displayName, boolean totpEnabled, int passkeyCount,
            boolean secondFactor) {
    }

    record TotpSetup(String secret, String otpauthUri) {
    }

    @Transactional
    UUID register(String email, String displayName, String password) {
        if (users.emailExists(email)) {
            throw new ApiException.Conflict("EMAIL_TAKEN");
        }
        UUID id = UUID.randomUUID();
        dbSession.actAs(id);
        users.insert(id, email.trim(), displayName.trim(), passwordEncoder.encode(password));
        users.insertPasskeyUserEntity(Bytes.random().toBase64UrlString(), id, email.trim());
        audit.recordAs(id, null, "USER_REGISTERED", "user", id.toString(), Map.of());
        return id;
    }

    /** Prüft Passwort und gegebenenfalls TOTP. Liefert die Nutzer-ID. */
    @Transactional
    UUID authenticate(String email, String password, String totpCode) {
        var user = users.findByEmail(email).orElse(null);
        if (user == null || user.passwordHash() == null) {
            passwordEncoder.matches(password, dummyHash);
            throw new ApiException.Unauthorized("INVALID_CREDENTIALS");
        }
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new ApiException.Unauthorized("INVALID_CREDENTIALS");
        }
        if (user.totpEnabled()) {
            if (totpCode == null || totpCode.isBlank()) {
                throw new ApiException.Unauthorized("TOTP_REQUIRED");
            }
            String secret = secretBox.decrypt(user.totpSecretEnc(), TOTP_CONTEXT + user.id());
            OptionalLong step = Totp.verify(secret, totpCode, clock, user.totpLastStep());
            if (step.isEmpty()) {
                throw new ApiException.Unauthorized("INVALID_CREDENTIALS");
            }
            users.setTotpLastStep(user.id(), step.getAsLong());
        }
        dbSession.actAs(user.id());
        audit.recordAs(user.id(), null, "LOGIN_SUCCEEDED", "user", user.id().toString(),
                Map.of("method", user.totpEnabled() ? "PASSWORD_TOTP" : "PASSWORD"));
        return user.id();
    }

    @Transactional(readOnly = true)
    Me me() {
        UUID id = CurrentUser.require();
        var u = users.findById(id).orElseThrow(() -> new ApiException.Unauthorized("NOT_AUTHENTICATED"));
        int passkeys = users.passkeyCount(id);
        return new Me(u.id(), u.email(), u.displayName(), u.totpEnabled(), passkeys, u.totpEnabled() || passkeys > 0);
    }

    @Transactional
    TotpSetup startTotp() {
        UUID id = CurrentUser.require();
        var u = users.findById(id).orElseThrow(() -> new ApiException.Unauthorized("NOT_AUTHENTICATED"));
        if (u.totpEnabled()) {
            throw new ApiException.Conflict("TOTP_ALREADY_ENABLED");
        }
        String secret = Totp.newSecret();
        users.setPendingTotp(id, secretBox.encrypt(secret, TOTP_CONTEXT + id));
        String label = URLEncoder.encode("Fürsorgebuch:" + u.email(), StandardCharsets.UTF_8).replace("+", "%20");
        String issuer = URLEncoder.encode("Fürsorgebuch", StandardCharsets.UTF_8);
        String uri = "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + issuer
                + "&algorithm=SHA1&digits=" + Totp.DIGITS + "&period=" + Totp.PERIOD_SECONDS;
        return new TotpSetup(secret, uri);
    }

    @Transactional
    void enableTotp(String code) {
        UUID id = CurrentUser.require();
        var u = users.findById(id).orElseThrow(() -> new ApiException.Unauthorized("NOT_AUTHENTICATED"));
        if (u.totpEnabled()) {
            throw new ApiException.Conflict("TOTP_ALREADY_ENABLED");
        }
        if (u.totpSecretEnc() == null) {
            throw new ApiException.BadRequest("TOTP_NOT_STARTED");
        }
        String secret = secretBox.decrypt(u.totpSecretEnc(), TOTP_CONTEXT + id);
        OptionalLong step = Totp.verify(secret, code, clock, null);
        if (step.isEmpty()) {
            throw new ApiException.BadRequest("TOTP_INVALID");
        }
        users.enableTotp(id, step.getAsLong());
        audit.record(null, "TOTP_ENABLED", "user", id.toString(), Map.of());
    }
}
