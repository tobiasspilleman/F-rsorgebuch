package de.fuersorgebuch.book.internal;

import de.fuersorgebuch.book.BookRole;
import de.fuersorgebuch.book.RepresentationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/books")
class BookController {

    private final BookService service;

    BookController(BookService service) {
        this.service = service;
    }

    record CreateBookRequest(
            @NotBlank @Size(max = 200) String wardName,
            @Size(max = 100) String courtFileNo,
            @NotNull RepresentationType representationType) {
    }

    record AddMemberRequest(@NotBlank @Email String email, @NotNull BookRole role, boolean canSeeHealth) {
    }

    record ChangeMemberRequest(BookRole role, Boolean canSeeHealth) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@Valid @RequestBody CreateBookRequest req) {
        return Map.of("id", service.create(req.wardName(), req.courtFileNo(), req.representationType()));
    }

    @GetMapping
    List<BookRepository.BookRow> list() {
        return service.list();
    }

    @GetMapping("/{bookId}")
    BookRepository.BookRow get(@PathVariable UUID bookId) {
        return service.get(bookId);
    }

    @GetMapping("/{bookId}/members")
    List<BookService.Member> members(@PathVariable UUID bookId) {
        return service.members(bookId);
    }

    @PostMapping("/{bookId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> addMember(@PathVariable UUID bookId, @Valid @RequestBody AddMemberRequest req) {
        return Map.of("userId", service.addMember(bookId, req.email(), req.role(), req.canSeeHealth()));
    }

    @PatchMapping("/{bookId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeMember(@PathVariable UUID bookId, @PathVariable UUID userId, @RequestBody ChangeMemberRequest req) {
        service.changeMember(bookId, userId, req.role(), req.canSeeHealth());
    }

    @DeleteMapping("/{bookId}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@PathVariable UUID bookId, @PathVariable UUID userId) {
        service.removeMember(bookId, userId);
    }
}
