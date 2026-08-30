package com.example.financeagent.application;

import com.example.financeagent.audit.AuditEvent;
import com.example.financeagent.domain.PriceComparison;

import java.nio.file.Path;
import java.util.List;

public record TaskSummary(
        Path reconciliationDirectory,
        Path quotationDirectory,
        Path outputDirectory,
        int filesProcessed,
        List<PriceComparison> comparisons,
        List<AuditEvent> auditEvents
) {
    public TaskSummary {
        comparisons = List.copyOf(comparisons);
        auditEvents = List.copyOf(auditEvents);
    }

    public TaskSummary(
            Path reconciliationDirectory,
            Path quotationDirectory,
            Path outputDirectory,
            int filesProcessed,
            List<PriceComparison> comparisons
    ) {
        this(reconciliationDirectory, quotationDirectory, outputDirectory,
                filesProcessed, comparisons, List.of());
    }
}
