package de.fuersorgebuch.book.internal;

import de.fuersorgebuch.book.BookRole;
import de.fuersorgebuch.book.RepresentationType;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class BookRepository {

    record BookRow(UUID id, String wardName, String courtFileNo, RepresentationType representationType,
            Instant createdAt, BookRole myRole) {
    }

    record MemberRow(UUID userId, BookRole role, boolean canSeeHealth, Instant createdAt) {
    }

    private final JdbcClient jdbc;

    BookRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<BookRole> roleOfCurrentUser(UUID bookId) {
        return jdbc.sql("select app_book_role(:b)").param("b", bookId)
                .query(String.class).optional().map(BookRole::valueOf);
    }

    void insertBook(UUID id, String wardName, String courtFileNo, RepresentationType type, UUID createdBy) {
        jdbc.sql("""
                insert into book (id, ward_name, court_file_no, representation_type, created_by)
                values (:id, :w, :c, :t, :by)
                """)
                .param("id", id).param("w", wardName).param("c", courtFileNo)
                .param("t", type.name()).param("by", createdBy)
                .update();
    }

    List<BookRow> listForCurrentUser() {
        return jdbc.sql("""
                select b.id, b.ward_name, b.court_file_no, b.representation_type, b.created_at, m.role
                from book b join membership m on m.book_id = b.id and m.user_id = app_current_user()
                where b.deleted_at is null
                order by b.created_at
                """).query(BookRepository::mapBook).list();
    }

    Optional<BookRow> find(UUID id) {
        return jdbc.sql("""
                select b.id, b.ward_name, b.court_file_no, b.representation_type, b.created_at, m.role
                from book b join membership m on m.book_id = b.id and m.user_id = app_current_user()
                where b.id = :id and b.deleted_at is null
                """).param("id", id).query(BookRepository::mapBook).optional();
    }

    void insertMember(UUID bookId, UUID userId, BookRole role, boolean canSeeHealth) {
        jdbc.sql("""
                insert into membership (book_id, user_id, role, can_see_health)
                values (:b, :u, :r, :h)
                """)
                .param("b", bookId).param("u", userId).param("r", role.name()).param("h", canSeeHealth)
                .update();
    }

    boolean memberExists(UUID bookId, UUID userId) {
        return jdbc.sql("select exists(select 1 from membership where book_id = :b and user_id = :u)")
                .param("b", bookId).param("u", userId).query(Boolean.class).single();
    }

    Optional<MemberRow> findMember(UUID bookId, UUID userId) {
        return jdbc.sql("select user_id, role, can_see_health, created_at from membership where book_id = :b and user_id = :u")
                .param("b", bookId).param("u", userId).query(BookRepository::mapMember).optional();
    }

    List<MemberRow> members(UUID bookId) {
        return jdbc.sql("select user_id, role, can_see_health, created_at from membership where book_id = :b order by created_at")
                .param("b", bookId).query(BookRepository::mapMember).list();
    }

    void updateMember(UUID bookId, UUID userId, BookRole role, boolean canSeeHealth) {
        jdbc.sql("update membership set role = :r, can_see_health = :h where book_id = :b and user_id = :u")
                .param("r", role.name()).param("h", canSeeHealth).param("b", bookId).param("u", userId)
                .update();
    }

    void deleteMember(UUID bookId, UUID userId) {
        jdbc.sql("delete from membership where book_id = :b and user_id = :u")
                .param("b", bookId).param("u", userId).update();
    }

    private static BookRow mapBook(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new BookRow(
                rs.getObject("id", UUID.class),
                rs.getString("ward_name"),
                rs.getString("court_file_no"),
                RepresentationType.valueOf(rs.getString("representation_type")),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                BookRole.valueOf(rs.getString("role")));
    }

    private static MemberRow mapMember(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new MemberRow(
                rs.getObject("user_id", UUID.class),
                BookRole.valueOf(rs.getString("role")),
                rs.getBoolean("can_see_health"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
