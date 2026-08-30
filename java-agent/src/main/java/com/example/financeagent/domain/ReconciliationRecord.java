package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record ReconciliationRecord(
        String supplierName,
        String materialName,
        String specification,
        BigDecimal unitPrice,
        LocalDate reconciliationDate,
        SourceRef source
) {
    public ReconciliationRecord {
        supplierName = Objects.requireNonNull(supplierName, "supplierName");
        materialName = Objects.requireNonNull(materialName, "materialName");
        specification = Objects.requireNonNull(specification, "specification");
        unitPrice = Objects.requireNonNull(unitPrice, "unitPrice");
        source = Objects.requireNonNull(source, "source");
    }

    public RecordKey key() {
        return RecordKey.of(supplierName, materialName, specification);
    }
}
