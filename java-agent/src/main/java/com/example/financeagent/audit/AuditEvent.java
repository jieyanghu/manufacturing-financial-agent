package com.example.financeagent.audit;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record AuditEvent(
        long sequence,
        Instant occurredAt,
        String type,
        Map<String, String> details
) {
    public AuditEvent {
        occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
        type = Objects.requireNonNull(type, "type");
        details = Map.copyOf(Objects.requireNonNull(details, "details"));
    }
}
