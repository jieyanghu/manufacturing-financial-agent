package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public record SourceRef(
        String fileName,
        Path absolutePath,
        Integer page,
        String sheet,
        Map<String, String> rawFields,
        BigDecimal confidence
) {
    public SourceRef {
        fileName = Objects.requireNonNull(fileName, "fileName");
        absolutePath = Objects.requireNonNull(absolutePath, "absolutePath").toAbsolutePath().normalize();
        rawFields = Map.copyOf(Objects.requireNonNull(rawFields, "rawFields"));
        confidence = Objects.requireNonNull(confidence, "confidence");
    }
}
