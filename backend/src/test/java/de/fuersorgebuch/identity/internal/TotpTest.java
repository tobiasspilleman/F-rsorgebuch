package de.fuersorgebuch.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TotpTest {

    // RFC 6238, Anhang B: Schlüssel "12345678901234567890", SHA1
    private static final byte[] RFC_KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesRfc6238TestVectors() {
        // 8-stellige Referenzwerte 94287082, 07081804, 14050471; die letzten 6 Stellen
        assertThat(Totp.generate(RFC_KEY, 59 / 30)).isEqualTo("287082");
        assertThat(Totp.generate(RFC_KEY, 1111111109L / 30)).isEqualTo("081804");
        assertThat(Totp.generate(RFC_KEY, 1111111111L / 30)).isEqualTo("050471");
    }

    @Test
    void base32RoundTrip() {
        String b32 = Totp.base32(RFC_KEY);
        assertThat(b32).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.base32Decode(b32)).isEqualTo(RFC_KEY);
    }

    @Test
    void acceptsAdjacentStepAndRejectsReplay() {
        String secret = Totp.base32(RFC_KEY);
        Clock clock = Clock.fixed(Instant.ofEpochSecond(1111111111L), ZoneOffset.UTC);
        long step = 1111111111L / 30;

        var ok = Totp.verify(secret, Totp.generate(RFC_KEY, step), clock, null);
        assertThat(ok).hasValue(step);
        assertThat(Totp.verify(secret, Totp.generate(RFC_KEY, step - 1), clock, null)).hasValue(step - 1);
        assertThat(Totp.verify(secret, Totp.generate(RFC_KEY, step - 2), clock, null)).isEmpty();
        // Bereits genutzter Schritt wird abgelehnt
        assertThat(Totp.verify(secret, Totp.generate(RFC_KEY, step), clock, step)).isEmpty();
    }

    @Test
    void rejectsMalformedCodes() {
        Clock clock = Clock.systemUTC();
        String secret = Totp.newSecret();
        assertThat(Totp.verify(secret, null, clock, null)).isEmpty();
        assertThat(Totp.verify(secret, "12345", clock, null)).isEmpty();
        assertThat(Totp.verify(secret, "abcdef", clock, null)).isEmpty();
    }
}
