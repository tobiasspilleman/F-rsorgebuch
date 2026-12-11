package de.fuersorgebuch.shared;

import org.springframework.http.HttpStatus;

/**
 * Fachliche Fehler mit festem Code. Meldungen enthalten nie personenbezogene Daten.
 */
public abstract sealed class ApiException extends RuntimeException {

    private final String code;

    protected ApiException(String code) {
        super(code);
        this.code = code;
    }

    public String code() {
        return code;
    }

    public abstract HttpStatus status();

    public static final class NotFound extends ApiException {
        public NotFound(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.NOT_FOUND; }
    }

    public static final class Forbidden extends ApiException {
        public Forbidden(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.FORBIDDEN; }
    }

    public static final class Unauthorized extends ApiException {
        public Unauthorized(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.UNAUTHORIZED; }
    }

    public static final class Conflict extends ApiException {
        public Conflict(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.CONFLICT; }
    }

    public static final class BadRequest extends ApiException {
        public BadRequest(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.BAD_REQUEST; }
    }

    public static final class TooManyRequests extends ApiException {
        public TooManyRequests(String code) { super(code); }
        @Override public HttpStatus status() { return HttpStatus.TOO_MANY_REQUESTS; }
    }
}
