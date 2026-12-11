package de.fuersorgebuch.book.internal;

import static de.fuersorgebuch.book.BookRole.VERWALTER;

import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.book.BookAccess;
import de.fuersorgebuch.book.BookRole;
import de.fuersorgebuch.book.RepresentationType;
import de.fuersorgebuch.identity.Users;
import de.fuersorgebuch.shared.ApiException;
import de.fuersorgebuch.shared.CurrentUser;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class BookService {

    private final BookRepository books;
    private final BookAccess access;
    private final Users users;
    private final AuditLog audit;

    BookService(BookRepository books, BookAccess access, Users users, AuditLog audit) {
        this.books = books;
        this.access = access;
        this.users = users;
        this.audit = audit;
    }

    record Member(UUID userId, String displayName, String email, BookRole role, boolean canSeeHealth,
            Instant joinedAt) {
    }

    @Transactional
    UUID create(String wardName, String courtFileNo, RepresentationType type) {
        UUID me = CurrentUser.require();
        if (!users.hasSecondFactor(me)) {
            throw new ApiException.Forbidden("SECOND_FACTOR_REQUIRED");
        }
        UUID id = UUID.randomUUID();
        books.insertBook(id, wardName.trim(), blankToNull(courtFileNo), type, me);
        books.insertMember(id, me, VERWALTER, true);
        audit.record(id, "BOOK_CREATED", "book", id.toString(), Map.of(
                "representationType", type.name(),
                "courtFileNoSet", courtFileNo != null && !courtFileNo.isBlank()));
        audit.record(id, "MEMBER_ADDED", "membership", me.toString(), Map.of(
                "userId", me.toString(), "role", VERWALTER.name(), "canSeeHealth", true));
        return id;
    }

    @Transactional(readOnly = true)
    List<BookRepository.BookRow> list() {
        return books.listForCurrentUser();
    }

    @Transactional(readOnly = true)
    BookRepository.BookRow get(UUID bookId) {
        access.requireMember(bookId);
        return books.find(bookId).orElseThrow(() -> new ApiException.NotFound("BOOK_NOT_FOUND"));
    }

    @Transactional(readOnly = true)
    List<Member> members(UUID bookId) {
        BookRole myRole = access.requireMember(bookId);
        var rows = books.members(bookId);
        var info = users.findAll(rows.stream().map(BookRepository.MemberRow::userId).toList());
        return rows.stream().map(r -> {
            var u = info.get(r.userId());
            // E-Mail-Adressen sieht nur der Verwalter
            String email = myRole == VERWALTER && u != null ? u.email() : null;
            return new Member(r.userId(), u == null ? null : u.displayName(), email, r.role(), r.canSeeHealth(),
                    r.createdAt());
        }).toList();
    }

    @Transactional
    UUID addMember(UUID bookId, String email, BookRole role, boolean canSeeHealth) {
        access.requireRole(bookId, VERWALTER);
        if (role == VERWALTER) {
            throw new ApiException.BadRequest("ONLY_ONE_VERWALTER");
        }
        UUID userId = users.findIdByEmail(email).orElseThrow(() -> new ApiException.NotFound("USER_NOT_FOUND"));
        if (books.memberExists(bookId, userId)) {
            throw new ApiException.Conflict("ALREADY_MEMBER");
        }
        books.insertMember(bookId, userId, role, canSeeHealth);
        audit.record(bookId, "MEMBER_ADDED", "membership", userId.toString(), Map.of(
                "userId", userId.toString(), "role", role.name(), "canSeeHealth", canSeeHealth));
        return userId;
    }

    @Transactional
    void changeMember(UUID bookId, UUID userId, BookRole newRole, Boolean newCanSeeHealth) {
        access.requireRole(bookId, VERWALTER);
        var current = books.findMember(bookId, userId)
                .orElseThrow(() -> new ApiException.NotFound("MEMBER_NOT_FOUND"));
        if (current.role() == VERWALTER) {
            throw new ApiException.BadRequest("VERWALTER_NOT_CHANGEABLE");
        }
        BookRole role = newRole == null ? current.role() : newRole;
        if (role == VERWALTER) {
            throw new ApiException.BadRequest("ONLY_ONE_VERWALTER");
        }
        boolean health = newCanSeeHealth == null ? current.canSeeHealth() : newCanSeeHealth;
        if (role == current.role() && health == current.canSeeHealth()) {
            return;
        }
        books.updateMember(bookId, userId, role, health);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId.toString());
        payload.put("roleFrom", current.role().name());
        payload.put("roleTo", role.name());
        payload.put("canSeeHealthFrom", current.canSeeHealth());
        payload.put("canSeeHealthTo", health);
        audit.record(bookId, "MEMBER_CHANGED", "membership", userId.toString(), payload);
    }

    @Transactional
    void removeMember(UUID bookId, UUID userId) {
        access.requireRole(bookId, VERWALTER);
        var current = books.findMember(bookId, userId)
                .orElseThrow(() -> new ApiException.NotFound("MEMBER_NOT_FOUND"));
        if (current.role() == VERWALTER) {
            throw new ApiException.BadRequest("VERWALTER_NOT_REMOVABLE");
        }
        books.deleteMember(bookId, userId);
        audit.record(bookId, "MEMBER_REMOVED", "membership", userId.toString(), Map.of(
                "userId", userId.toString(), "role", current.role().name()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
