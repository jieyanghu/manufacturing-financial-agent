package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record PriceComparison(
        ReconciliationStatus status,
        QuotationRecord selectedQuotation,
        BigDecimal difference,
        String reason
) {
    public PriceComparison {
        status = Objects.requireNonNull(status, "status");
        reason = Objects.requireNonNull(reason, "reason");
    }
}
