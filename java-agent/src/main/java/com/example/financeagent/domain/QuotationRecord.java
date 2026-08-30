package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record QuotationRecord(
        String supplierName,
        String materialName,
        String specification,
        BigDecimal unitPrice,
        LocalDate quotationDate,
        SourceRef source
) {
    public QuotationRecord {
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
