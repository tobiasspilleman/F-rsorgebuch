package de.fuersorgebuch.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SecretBoxTest {

    private final SecretBox box = new SecretBox(new byte[32]);

    @Test
    void roundTrip() {
        String enc = box.encrypt("geheim", "ctx");
        assertThat(enc).doesNotContain("geheim");
        assertThat(box.decrypt(enc, "ctx")).isEqualTo("geheim");
    }

    @Test
    void sameInputGivesDifferentCiphertext() {
        assertThat(box.encrypt("x", "ctx")).isNotEqualTo(box.encrypt("x", "ctx"));
    }

    @Test
    void wrongContextFails() {
        String enc = box.encrypt("geheim", "totp:a");
        assertThatThrownBy(() -> box.decrypt(enc, "totp:b")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsShortKey() {
        assertThatThrownBy(() -> new SecretBox(new byte[16])).isInstanceOf(IllegalArgumentException.class);
    }
}
