package de.fuersorgebuch.identity;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface Users {

    Optional<UUID> findIdByEmail(String email);

    Map<UUID, UserInfo> findAll(Collection<UUID> ids);

    /** TOTP aktiv oder mindestens ein Passkey. Pflicht für Verwalter. */
    boolean hasSecondFactor(UUID userId);

    record UserInfo(UUID id, String email, String displayName) {
    }
}
