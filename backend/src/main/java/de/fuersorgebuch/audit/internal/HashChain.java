package de.fuersorgebuch.audit.internal;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonRawValue;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/**
 * Kanonische Darstellung und Hash eines Protokolleintrags.
 * hash = SHA-256(prevHash + kanonisches JSON), Schlüssel alphabetisch sortiert, ohne Leerzeichen.
 */
final class HashChain {

    static final String GENESIS = "0".repeat(64);

    private static final ObjectMapper CANONICAL = JsonMapper.builder()
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
            .build();

    private HashChain() {
    }

    @JsonPropertyOrder(alphabetic = true)
    record CanonicalEvent(
            String action,
            String actorId,
            String bookId,
            String createdAt,
            String entity,
            String entityId,
            @JsonRawValue String payload,
            long seq) {
    }

    static String canonicalPayload(Map<String, ?> payload) {
        try {
            return CANONICAL.writeValueAsString(payload == null ? Map.of() : payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Payload nicht serialisierbar", e);
        }
    }

    static String canonicalEvent(long seq, UUID bookId, UUID actorId, String action, String entity,
            String entityId, String payloadJson, Instant createdAt) {
        var event = new CanonicalEvent(action, str(actorId), str(bookId),
                DateTimeFormatter.ISO_INSTANT.format(createdAt), entity, entityId, payloadJson, seq);
        try {
            return CANONICAL.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    static String hash(String prevHash, String canonicalEvent) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(prevHash.getBytes(StandardCharsets.UTF_8));
            sha.update(canonicalEvent.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String hashOf(AuditRow r) {
        return hash(r.prevHash(), canonicalEvent(r.seq(), r.bookId(), r.actorId(), r.action(), r.entity(),
                r.entityId(), r.payloadJson(), r.createdAt()));
    }

    private static String str(UUID id) {
        return id == null ? null : id.toString();
    }
}
