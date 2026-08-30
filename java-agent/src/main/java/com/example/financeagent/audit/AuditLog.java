package com.example.financeagent.audit;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class AuditLog {
    private final List<AuditEvent> events = new ArrayList<>();
    private final Path outputFile;

    public AuditLog() {
        this.outputFile = null;
    }

    public AuditLog(Path outputFile) {
        this.outputFile = outputFile.toAbsolutePath().normalize();
    }

    public synchronized AuditEvent append(String type, Map<String, String> details) {
        AuditEvent event = new AuditEvent(events.size() + 1L, Instant.now(), type, details);
        if (outputFile != null) {
            persist(event);
        }
        events.add(event);
        return event;
    }

    public synchronized List<AuditEvent> events() {
        return List.copyOf(events);
    }

    private void persist(AuditEvent event) {
        try {
            Path parent = outputFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(
                    outputFile,
                    toJson(event) + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (java.io.IOException error) {
            throw new UncheckedIOException("写入审计日志失败：" + outputFile, error);
        }
    }

    private static String toJson(AuditEvent event) {
        StringBuilder detailsJson = new StringBuilder("{");
        boolean first = true;
        for (var entry : new TreeMap<>(event.details()).entrySet()) {
            if (!first) {
                detailsJson.append(',');
            }
            first = false;
            detailsJson.append('"').append(escape(entry.getKey())).append("\":\"")
                    .append(escape(entry.getValue())).append('"');
        }
        detailsJson.append('}');
        return "{\"sequence\":" + event.sequence()
                + ",\"occurredAt\":\"" + event.occurredAt() + "\""
                + ",\"type\":\"" + escape(event.type()) + "\""
                + ",\"details\":" + detailsJson + "}";
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }
}
