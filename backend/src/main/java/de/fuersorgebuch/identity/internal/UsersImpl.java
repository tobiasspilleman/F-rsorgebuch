package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.identity.Users;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class UsersImpl implements Users {

    private final UserRepository repo;

    UsersImpl(UserRepository repo) {
        this.repo = repo;
    }

    @Override
    public Optional<UUID> findIdByEmail(String email) {
        return repo.findByEmail(email).map(UserRepository.UserRow::id);
    }

    @Override
    public Map<UUID, UserInfo> findAll(Collection<UUID> ids) {
        return repo.findAll(ids).stream()
                .collect(Collectors.toMap(UserRepository.UserRow::id,
                        u -> new UserInfo(u.id(), u.email(), u.displayName())));
    }

    @Override
    public boolean hasSecondFactor(UUID userId) {
        return repo.findById(userId).map(u -> u.totpEnabled() || repo.passkeyCount(userId) > 0).orElse(false);
    }
}
