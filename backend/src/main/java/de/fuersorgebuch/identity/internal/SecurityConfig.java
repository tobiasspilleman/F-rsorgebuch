package de.fuersorgebuch.identity.internal;

import de.fuersorgebuch.audit.AuditLog;
import de.fuersorgebuch.shared.DbSession;
import de.fuersorgebuch.shared.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.webauthn.management.JdbcPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.JdbcUserCredentialRepository;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
@EnableWebSecurity
class SecurityConfig {

    @ConfigurationProperties("fsb.webauthn")
    record WebAuthnProperties(String rpId, Set<String> allowedOrigins) {
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, WebAuthnProperties webauthn,
            SecurityContextRepository contextRepository, AuditLog audit, DbSession dbSession,
            TransactionTemplate tx) throws Exception {
        http
                .addFilterBefore(new PasskeyLoginAuditFilter(audit, dbSession, tx), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
                        .requestMatchers("/webauthn/authenticate/options", "/login/webauthn").permitAll()
                        .requestMatchers("/actuator/health", "/v3/api-docs", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .securityContext(c -> c.securityContextRepository(contextRepository))
                .csrf(c -> c
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler()))
                .webAuthn(w -> w
                        .rpId(webauthn.rpId())
                        .rpName("Fürsorgebuch")
                        .allowedOrigins(webauthn.allowedOrigins())
                        .disableDefaultRegistrationPage(true))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .logout(l -> l
                        .logoutUrl("/api/v1/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .sessionManagement(s -> s.sessionFixation(f -> f.changeSessionId()))
                .headers(h -> h
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000)));
        return http.build();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Lädt Nutzer anhand ihrer ID (Konvention: Benutzername = Nutzer-ID). Wird von der Passkey-Anmeldung genutzt. */
    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return username -> {
            UUID id;
            try {
                id = UUID.fromString(username);
            } catch (IllegalArgumentException e) {
                throw new UsernameNotFoundException("unknown");
            }
            return users.findById(id)
                    .map(u -> User.withUsername(u.id().toString())
                            .password("{noop}")
                            .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                            .build())
                    .orElseThrow(() -> new UsernameNotFoundException("unknown"));
        };
    }

    @Bean
    PublicKeyCredentialUserEntityRepository publicKeyCredentialUserEntityRepository(JdbcTemplate jdbc) {
        return new JdbcPublicKeyCredentialUserEntityRepository(jdbc);
    }

    @Bean
    UserCredentialRepository userCredentialRepository(JdbcTemplate jdbc, AuditLog audit, TransactionTemplate tx) {
        return new AuditingUserCredentialRepository(new JdbcUserCredentialRepository(jdbc), audit, tx);
    }

    @ConfigurationProperties("fsb.rate-limit")
    record RateLimitProperties(int loginMaxAttempts, Duration loginWindow) {
    }

    @Bean
    RateLimiter loginLimiter(RateLimitProperties props, Clock clock) {
        return new RateLimiter(props.loginMaxAttempts(), props.loginWindow(), clock);
    }
}
