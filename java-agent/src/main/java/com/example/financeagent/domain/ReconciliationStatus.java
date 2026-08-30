package com.example.financeagent.domain;

public enum ReconciliationStatus {
    MATCHED,
    PRICE_MISMATCH,
    QUOTATION_NOT_FOUND,
    NEED_RECONCILIATION_DATE,
    DUPLICATE_QUOTATION_VERSION,
    KEY_NOT_MATCHED
}
