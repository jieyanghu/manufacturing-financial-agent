package com.example.financeagent.application;

import com.example.financeagent.domain.PriceComparison;

import java.nio.file.Path;
import java.util.List;

public record TaskSummary(
        Path reconciliationDirectory,
        Path quotationDirectory,
        Path outputDirectory,
        int filesProcessed,
        List<PriceComparison> comparisons
) {
    public TaskSummary {
        comparisons = List.copyOf(comparisons);
    }
}
