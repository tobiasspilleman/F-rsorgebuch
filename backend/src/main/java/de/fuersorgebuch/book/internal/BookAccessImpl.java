package de.fuersorgebuch.book.internal;

import de.fuersorgebuch.book.BookAccess;
import de.fuersorgebuch.book.BookRole;
import de.fuersorgebuch.shared.ApiException;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class BookAccessImpl implements BookAccess {

    private final BookRepository books;

    BookAccessImpl(BookRepository books) {
        this.books = books;
    }

    @Override
    @Transactional(readOnly = true)
    public BookRole requireRole(UUID bookId, BookRole... allowed) {
        BookRole role = requireMember(bookId);
        if (Arrays.stream(allowed).noneMatch(r -> r == role)) {
            throw new ApiException.Forbidden("ROLE_NOT_ALLOWED");
        }
        return role;
    }

    @Override
    @Transactional(readOnly = true)
    public BookRole requireMember(UUID bookId) {
        return books.roleOfCurrentUser(bookId).orElseThrow(() -> new ApiException.NotFound("BOOK_NOT_FOUND"));
    }
}
