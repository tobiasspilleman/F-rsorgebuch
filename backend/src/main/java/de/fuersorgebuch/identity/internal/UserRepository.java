package de.fuersorgebuch.identity.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class UserRepository {

    record UserRow(UUID id, String email, String displayName, String passwordHash, String totpSecretEnc,
            boolean totpEnabled, Long totpLastStep) {
    }

    private static final String COLUMNS =
            "id, email, display_name, password_hash, totp_secret_enc, totp_enabled, totp_last_step";

    private final JdbcClient jdbc;

    UserRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<UserRow> findByEmail(String email) {
        return jdbc.sql("select " + COLUMNS + " from app_user where lower(email) = lower(:e) and deleted_at is null")
                .param("e", email).query(UserRepository::map).optional();
    }

    Optional<UserRow> findById(UUID id) {
        return jdbc.sql("select " + COLUMNS + " from app_user where id = :id and deleted_at is null")
                .param("id", id).query(UserRepository::map).optional();
    }

    List<UserRow> findAll(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("select " + COLUMNS + " from app_user where id in (:ids)")
                .param("ids", ids).query(UserRepository::map).list();
    }

    boolean emailExists(String email) {
        return jdbc.sql("select exists(select 1 from app_user where lower(email) = lower(:e))")
                .param("e", email).query(Boolean.class).single();
    }

    void insert(UUID id, String email, String displayName, String passwordHash) {
        jdbc.sql("insert into app_user (id, email, display_name, password_hash) values (:id, :e, :n, :p)")
                .param("id", id).param("e", email).param("n", displayName).param("p", passwordHash)
                .update();
    }

    void insertPasskeyUserEntity(String entityId, UUID userId, String displayName) {
        jdbc.sql("insert into user_entities (id, name, display_name) values (:id, :name, :dn)")
                .param("id", entityId).param("name", userId.toString()).param("dn", displayName)
                .update();
    }

    void setPendingTotp(UUID id, String secretEnc) {
        jdbc.sql("update app_user set totp_secret_enc = :s, totp_enabled = false, totp_last_step = null where id = :id")
                .param("s", secretEnc).param("id", id).update();
    }

    void enableTotp(UUID id, long step) {
        jdbc.sql("update app_user set totp_enabled = true, totp_last_step = :st where id = :id")
                .param("st", step).param("id", id).update();
    }

    void setTotpLastStep(UUID id, long step) {
        jdbc.sql("update app_user set totp_last_step = :st where id = :id").param("st", step).param("id", id).update();
    }

    int passkeyCount(UUID userId) {
        return jdbc.sql("""
                select count(*) from user_credentials c
                join user_entities e on e.id = c.user_entity_user_id
                where e.name = :n
                """).param("n", userId.toString()).query(Integer.class).single();
    }

    private static UserRow map(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        long step = rs.getLong("totp_last_step");
        return new UserRow(
                rs.getObject("id", UUID.class),
                rs.getString("email"),
                rs.getString("display_name"),
                rs.getString("password_hash"),
                rs.getString("totp_secret_enc"),
                rs.getBoolean("totp_enabled"),
                rs.wasNull() ? null : step);
    }
}
