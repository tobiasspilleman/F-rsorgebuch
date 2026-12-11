package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.shared.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class AuthController {

    private final AccountService accounts;
    private final SecurityContextRepository contextRepository;
    private final RateLimiter loginLimiter;

    AuthController(AccountService accounts, SecurityContextRepository contextRepository, RateLimiter loginLimiter) {
        this.accounts = accounts;
        this.contextRepository = contextRepository;
        this.loginLimiter = loginLimiter;
    }

    record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 100) String displayName,
            @NotBlank @Size(min = 12, max = 200) String password) {
    }

    record LoginRequest(@NotBlank String email, @NotBlank String password, String totpCode) {
    }

    record TotpEnableRequest(@NotBlank @Pattern(regexp = "\\d{6}") String code) {
    }

    @GetMapping("/auth/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> register(@Valid @RequestBody RegisterRequest req, HttpServletRequest http) {
        loginLimiter.acquire("register:" + http.getRemoteAddr());
        return Map.of("id", accounts.register(req.email(), req.displayName(), req.password()));
    }

    @PostMapping("/auth/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@Valid @RequestBody LoginRequest req, HttpServletRequest http, HttpServletResponse res) {
        loginLimiter.acquire("login:" + http.getRemoteAddr());
        loginLimiter.acquire("login-email:" + req.email().toLowerCase());
        UUID userId = accounts.authenticate(req.email(), req.password(), req.totpCode());

        // Neue Sitzungs-ID gegen Session Fixation
        if (http.getSession(false) != null) {
            http.changeSessionId();
        }
        var auth = UsernamePasswordAuthenticationToken.authenticated(
                userId.toString(), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(auth);
        SecurityContextHolder.setContext(ctx);
        contextRepository.saveContext(ctx, http, res);
    }

    @GetMapping("/me")
    AccountService.Me me() {
        return accounts.me();
    }

    @PostMapping("/me/totp/setup")
    AccountService.TotpSetup totpSetup() {
        return accounts.startTotp();
    }

    @PostMapping("/me/totp/enable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void totpEnable(@Valid @RequestBody TotpEnableRequest req) {
        accounts.enableTotp(req.code());
    }
}
