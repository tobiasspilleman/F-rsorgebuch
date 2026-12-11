package de.fuersorgebuch.audit.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HashChainTest {

    private final UUID book = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID actor = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private final Instant t = Instant.parse("2026-12-11T10:15:30.123456Z");

    @Test
    void payloadIsCanonicalRegardlessOfInsertionOrder() {
        var a = new java.util.LinkedHashMap<String, Object>();
        a.put("z", 1);
        a.put("a", true);
        var b = new java.util.LinkedHashMap<String, Object>();
        b.put("a", true);
        b.put("z", 1);
        assertThat(HashChain.canonicalPayload(a)).isEqualTo("{\"a\":true,\"z\":1}")
                .isEqualTo(HashChain.canonicalPayload(b));
    }

    @Test
    void canonicalEventHasSortedKeysAndRawPayload() {
        String json = HashChain.canonicalEvent(7, book, actor, "BOOK_CREATED", "book", "x", "{\"a\":1}", t);
        assertThat(json).isEqualTo("{\"action\":\"BOOK_CREATED\",\"actorId\":\"" + actor + "\",\"bookId\":\"" + book
                + "\",\"createdAt\":\"2026-12-11T10:15:30.123456Z\",\"entity\":\"book\",\"entityId\":\"x\","
                + "\"payload\":{\"a\":1},\"seq\":7}");
    }

    @Test
    void hashIsSha256OfPrevHashPlusCanonicalJson() {
        // echo -n "0000…{}" | sha256sum
        assertThat(HashChain.hash(HashChain.GENESIS, "{}"))
                .isEqualTo(sha256Hex(HashChain.GENESIS + "{}"));
    }

    @Test
    void verifierAcceptsIntactChainAndFindsFirstManipulation() {
        AuditRow r1 = row(1, HashChain.GENESIS, "{\"n\":1}");
        AuditRow r2 = row(2, r1.hash(), "{\"n\":2}");
        AuditRow r3 = row(3, r2.hash(), "{\"n\":3}");

        ChainVerifier ok = new ChainVerifier();
        ok.accept(r1);
        ok.accept(r2);
        ok.accept(r3);
        assertThat(ok.result().valid()).isTrue();
        assertThat(ok.result().checked()).isEqualTo(3);

        AuditRow tampered = new AuditRow(2, book, actor, "X", "book", "x", "{\"n\":999}", r2.prevHash(), r2.hash(), t);
        ChainVerifier bad = new ChainVerifier();
        bad.accept(r1);
        bad.accept(tampered);
        bad.accept(r3);
        assertThat(bad.result().valid()).isFalse();
        assertThat(bad.result().firstBrokenSeq()).isEqualTo(2);
    }

    @Test
    void deletedEventBreaksChain() {
        AuditRow r1 = row(1, HashChain.GENESIS, "{}");
        AuditRow r2 = row(2, r1.hash(), "{}");
        AuditRow r3 = row(3, r2.hash(), "{}");
        ChainVerifier v = new ChainVerifier();
        v.accept(r1);
        v.accept(r3);
        assertThat(v.result().firstBrokenSeq()).isEqualTo(3);
    }

    @Test
    void chainsOfDifferentBooksAreIndependent() {
        UUID other = UUID.randomUUID();
        AuditRow a1 = row(1, HashChain.GENESIS, "{}");
        AuditRow b1 = rowFor(other, 2, HashChain.GENESIS, "{}");
        AuditRow a2 = row(3, a1.hash(), "{}");
        ChainVerifier v = new ChainVerifier();
        v.accept(a1);
        v.accept(b1);
        v.accept(a2);
        assertThat(v.result().valid()).isTrue();
    }

    private AuditRow row(long seq, String prev, String payload) {
        return rowFor(book, seq, prev, payload);
    }

    private AuditRow rowFor(UUID b, long seq, String prev, String payload) {
        String hash = HashChain.hash(prev, HashChain.canonicalEvent(seq, b, actor, "X", "book", "x", payload, t));
        return new AuditRow(seq, b, actor, "X", "book", "x", payload, prev, hash, t);
    }

    private static String sha256Hex(String s) {
        try {
            var d = java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(d);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unused")
    private static Map<String, Object> m() {
        return Map.of();
    }
}
