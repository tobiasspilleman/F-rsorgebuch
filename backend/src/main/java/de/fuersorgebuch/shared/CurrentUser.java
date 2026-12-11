package de.fuersorgebuch.shared;

import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Liefert die ID des angemeldeten Nutzers. Konvention: {@link Authentication#getName()} ist immer die
 * Nutzer-ID als UUID-Text, bei Passwort- und bei Passkey-Anmeldung.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Optional<UUID> id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(auth.getName()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static UUID require() {
        return id().orElseThrow(() -> new ApiException.Unauthorized("NOT_AUTHENTICATED"));
    }
}
