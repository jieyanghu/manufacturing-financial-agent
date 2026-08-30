package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record PriceComparison(
        ReconciliationRecord reconciliationRecord,
        ReconciliationStatus status,
        QuotationRecord selectedQuotation,
        BigDecimal difference,
        String reason
) {
    public PriceComparison {
        reconciliationRecord = Objects.requireNonNull(reconciliationRecord, "reconciliationRecord");
        status = Objects.requireNonNull(status, "status");
        reason = Objects.requireNonNull(reason, "reason");
    }
}
